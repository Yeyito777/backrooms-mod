package com.yeyito.backrooms.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.block.level1.IndustrialLampBlock;
import com.yeyito.backrooms.block.level1.Level1Blocks;
import com.yeyito.backrooms.block.level1.PortableGeneratorBlock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Which Level 1 districts have power. The layout says which start lit ({@link Level1Layout#litAtStart}); this keeps
 * what players changed since (breakers thrown on and off), saved with the level.
 *
 * <p>Lamps follow it: a thrown breaker schedules a tick on every loaded lamp of the district, staggered by distance
 * from the box so the lights sweep across, and each lamp's tick matches the power (IndustrialLampBlock). Chunks
 * generate with the start state, so a chunk loaded in a district whose power changed gets its lamps set right on the
 * next tick after it loads.
 */
public final class Level1Power extends SavedData {
	private record Generator(BlockPos pos, int ticks, boolean running) {
		static final Codec<Generator> CODEC = RecordCodecBuilder.create(i -> i.group(
				BlockPos.CODEC.fieldOf("pos").forGetter(Generator::pos),
				Codec.INT.fieldOf("ticks").forGetter(Generator::ticks),
				Codec.BOOL.fieldOf("running").forGetter(Generator::running)).apply(i, Generator::new));
	}

	private static final Codec<Level1Power> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.LONG.listOf().fieldOf("on").forGetter(p -> new ArrayList<>(p.on)),
			Codec.LONG.listOf().fieldOf("off").forGetter(p -> new ArrayList<>(p.off)),
			Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("jumped", java.util.Map.of())
					.forGetter(p -> { java.util.Map<String, Long> m = new java.util.HashMap<>(); p.jumped.forEach((k, v) -> m.put(Long.toString(k), v)); return m; }),
			Codec.LONG.listOf().optionalFieldOf("fed", List.of()).forGetter(p -> new ArrayList<>(p.fed)),
			Generator.CODEC.listOf().optionalFieldOf("generators", List.of()).forGetter(p -> new ArrayList<>(p.generators.values()))).apply(i, Level1Power::new));
	public static final SavedDataType<Level1Power> TYPE = new SavedDataType<>(
			Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "level_1_power"), Level1Power::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

	private final Set<Long> on = new HashSet<>(), off = new HashSet<>();
	/** Jumper cables: dark district -> the lit neighbour it draws from (BreakerBoxBlock). */
	private final java.util.Map<Long, Long> jumped = new java.util.HashMap<>();
	/** Districts a running portable generator feeds (PortableGeneratorBlock). */
	private final Set<Long> fed = new HashSet<>();
	/** The time already used from each generator's current unit of fuel, including stopped engines. */
	private final Map<BlockPos, Generator> generators = new HashMap<>();
	private final ConcurrentLinkedQueue<ChunkPos> loaded = new ConcurrentLinkedQueue<>();

	private Level1Power() {}

	private Level1Power(List<Long> on, List<Long> off, java.util.Map<String, Long> jumped, List<Long> fed, List<Generator> generators) {
		this.on.addAll(on);
		this.off.addAll(off);
		jumped.forEach((k, v) -> this.jumped.put(Long.parseLong(k), v));
		this.fed.addAll(fed);
		for (Generator g : generators) this.generators.put(g.pos(), g);
	}

	public static Level1Power get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(TYPE);
	}

	/** Power over column (x, z) of Level 1. */
	public boolean powered(ServerLevel level, int x, int z) {
		return powered(Level1.layout(level), Level1Layout.district(x), Level1Layout.district(z));
	}

	public boolean powered(Level1Layout l, int dx, int dz) {
		long k = Level1Layout.key(dx, dz);
		if (own(l, k) || fed.contains(k)) return true;
		Long src = jumped.get(k);
		return src != null && (own(l, src) || fed.contains(src));
	}

	/** Power from the district's own breaker (thrown on, or lit from the start and never thrown off). */
	private boolean own(Level1Layout l, long k) {
		if (on.contains(k)) return true;
		if (off.contains(k)) return false;
		return l.litAtStart(Level1Layout.keyX(k), Level1Layout.keyZ(k));
	}

	/** Whether the district's own breaker is on (not counting cables or a generator). */
	public boolean ownPower(Level1Layout l, int dx, int dz) {
		return own(l, Level1Layout.key(dx, dz));
	}

	/** The district a jumped district draws from, or null. */
	public @org.jspecify.annotations.Nullable Long jumpedFrom(int dx, int dz) {
		return jumped.get(Level1Layout.key(dx, dz));
	}

	/** Clips (source != null) or unclips jumper cables on district (dx, dz); its lamps follow. */
	public void jump(ServerLevel level, int dx, int dz, @org.jspecify.annotations.Nullable Long source, BlockPos from) {
		long k = Level1Layout.key(dx, dz);
		if (source == null) jumped.remove(k);
		else jumped.put(k, source);
		setDirty();
		refresh(level, dx, dz, from);
	}

	/** A generator starting (true) or stopping on district (dx, dz); its lamps and anything cabled to it follow. */
	public void feed(ServerLevel level, int dx, int dz, boolean running, BlockPos from) {
		long k = Level1Layout.key(dx, dz);
		Generator old = generators.get(from);
		int ticks = old == null ? 0 : old.ticks();
		if (running || ticks > 0 && level.getBlockState(from).getBlock() instanceof PortableGeneratorBlock)
			generators.put(from.immutable(), new Generator(from.immutable(), ticks, running));
		else generators.remove(from);
		setDirty();
		if (!running) {
			for (Generator g : generators.values()) {
				if (g.running() && Level1Layout.district(g.pos().getX()) == dx && Level1Layout.district(g.pos().getZ()) == dz) return;
			}
		}
		if (running ? !fed.add(k) : !fed.remove(k)) return;
		refresh(level, dx, dz, from);
		refreshJumpedFrom(level, k, from);
	}

	/** Only running chugs count. Older saves knew the district, but not the individual engines. */
	public boolean burn(ServerLevel level, BlockPos pos, int ticks) {
		Generator g = generators.get(pos);
		if (g == null) feed(level, Level1Layout.district(pos.getX()), Level1Layout.district(pos.getZ()), true, pos);
		int elapsed = ticks + (g == null ? 0 : g.ticks());
		generators.put(pos.immutable(), new Generator(pos.immutable(), elapsed % PortableGeneratorBlock.MINUTE, true));
		setDirty();
		return elapsed >= PortableGeneratorBlock.MINUTE;
	}

	private void refreshJumpedFrom(ServerLevel level, long source, BlockPos from) {
		for (var e : List.copyOf(jumped.entrySet())) {
			if (e.getValue() == source) refresh(level, Level1Layout.keyX(e.getKey()), Level1Layout.keyZ(e.getKey()), from);
		}
	}

	/** Switches a district on or off; its loaded lamps follow in a sweep out from {@code from}. */
	public void set(ServerLevel level, int dx, int dz, boolean power, BlockPos from) {
		Level1Layout l = Level1.layout(level);
		long k = Level1Layout.key(dx, dz);
		on.remove(k);
		off.remove(k);
		if (power != l.litAtStart(dx, dz)) (power ? on : off).add(k);
		setDirty();
		refresh(level, dx, dz, from);
		refreshJumpedFrom(level, k, from);
	}

	/**
	 * Something that follows its district's power besides the lamps (a vending machine, a conveyor): when the power
	 * changes it gets a scheduled tick, in which it reads {@link #powered} and matches it; chunks loading in a district
	 * whose power changed set it at once.
	 */
	public interface Follower {
		void follow(ServerLevel level, BlockPos pos, BlockState state, boolean power);
	}

	/** Lamps sweep to the district's power from {@code from}; its loaded followers get a tick. */
	private void refresh(ServerLevel level, int dx, int dz, BlockPos from) {
		Level1Layout l = Level1.layout(level);
		boolean power = powered(l, dx, dz);
		int x0 = dx * Level1Layout.DISTRICT, z0 = dz * Level1Layout.DISTRICT;
		for (int x = x0 + 3; x < x0 + Level1Layout.DISTRICT; x += 6) {
			for (int z = z0 + 3; z < z0 + Level1Layout.DISTRICT; z += 6) {
				if (!l.lamp(x, z)) continue;
				BlockPos p = new BlockPos(x, l.lampY(x, z), z);
				// A chunk ticket alone doesn't mean its tick containers are registered yet.
				if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) continue;
				double d = Math.sqrt(p.distSqr(from));
				int delay = power ? 4 + (int) (d * 1.2) : 1 + (int) (d * 0.3);
				level.scheduleTick(p, Level1Blocks.INDUSTRIAL_LAMP, delay);
			}
		}
		BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
		for (int cx = x0; cx < x0 + Level1Layout.DISTRICT; cx += 16) {
			for (int cz = z0; cz < z0 + Level1Layout.DISTRICT; cz += 16) {
				if (level.getChunkSource().getChunkNow(cx >> 4, cz >> 4) == null) continue;
				for (int x = cx; x < cx + 16; x++) for (int z = cz; z < cz + 16; z++) for (int y = l.floorY(x, z) + 1; y < l.ceilingY(x, z); y++) {
					BlockState s = level.getBlockState(q.set(x, y, z));
					if (s.getBlock() instanceof Follower) level.scheduleTick(q.immutable(), s.getBlock(), 2 + (int) (Math.sqrt(q.distSqr(from)) * 1.2));
				}
			}
		}
	}

	/** Lamps of one loaded chunk set to their district's power, at once. */
	private void reconcile(ServerLevel level, ChunkPos chunk) {
		var current = level.getChunkSource().getChunkNow(chunk.x(), chunk.z());
		if (current == null) return;
		Level1Layout l = Level1.layout(level);
		boolean power = powered(level, chunk.getMinBlockX(), chunk.getMinBlockZ());
		for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x++) {
			for (int z = chunk.getMinBlockZ(); z <= chunk.getMaxBlockZ(); z++) {
				if (!l.lamp(x, z)) continue;
				BlockPos p = new BlockPos(x, l.lampY(x, z), z);
				BlockState s = current.getBlockState(p);
				if (s.is(Level1Blocks.INDUSTRIAL_LAMP) && s.getValue(IndustrialLampBlock.LIT) != power)
					level.setBlock(p, s.setValue(IndustrialLampBlock.LIT, power), Block.UPDATE_CLIENTS);
			}
		}
		// Most saved chunks have no machines. Skip those sections via the palette.
		current.findBlocks(s -> s.getBlock() instanceof Follower,
				(p, s) -> ((Follower) s.getBlock()).follow(level, p.immutable(), s, power));
	}

	public static void init() {
		ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) -> {
			if (level.dimension() != Level1.LEVEL) return;
			ChunkPos c = chunk.getPos();
			Level1Layout l = Level1.layout(level);
			int dx = Level1Layout.district(c.getMinBlockX()), dz = Level1Layout.district(c.getMinBlockZ());
			// A saved chunk may still be lit by a generator that stopped while it was unloaded.
			Level1Power power = get(level);
			if (!generated || power.powered(l, dx, dz) != l.litAtStart(dx, dz)) power.loaded.add(c);
		});
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (level.dimension() != Level1.LEVEL) return;
			Level1Power power = get(level);
			for (ChunkPos c; (c = power.loaded.poll()) != null; ) power.reconcile(level, c);
		});
	}
}
