package com.yeyito.backrooms.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.block.level1.IndustrialLampBlock;
import com.yeyito.backrooms.block.level1.Level1Blocks;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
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
	private static final Codec<Level1Power> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.LONG.listOf().fieldOf("on").forGetter(p -> new ArrayList<>(p.on)),
			Codec.LONG.listOf().fieldOf("off").forGetter(p -> new ArrayList<>(p.off))).apply(i, Level1Power::new));
	public static final SavedDataType<Level1Power> TYPE = new SavedDataType<>(
			Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "level_1_power"), Level1Power::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

	private final Set<Long> on = new HashSet<>(), off = new HashSet<>();
	private static final ConcurrentLinkedQueue<ChunkPos> LOADED = new ConcurrentLinkedQueue<>();

	private Level1Power() {}

	private Level1Power(List<Long> on, List<Long> off) {
		this.on.addAll(on);
		this.off.addAll(off);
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
		if (on.contains(k)) return true;
		if (off.contains(k)) return false;
		return l.litAtStart(dx, dz);
	}

	/** Switches a district on or off; its loaded lamps follow in a sweep out from {@code from}. */
	public void set(ServerLevel level, int dx, int dz, boolean power, BlockPos from) {
		Level1Layout l = Level1.layout(level);
		long k = Level1Layout.key(dx, dz);
		on.remove(k);
		off.remove(k);
		if (power != l.litAtStart(dx, dz)) (power ? on : off).add(k);
		setDirty();
		int x0 = dx * Level1Layout.DISTRICT, z0 = dz * Level1Layout.DISTRICT;
		for (int x = x0 + 3; x < x0 + Level1Layout.DISTRICT; x += 6) {
			for (int z = z0 + 3; z < z0 + Level1Layout.DISTRICT; z += 6) {
				if (!l.lamp(x, z)) continue;
				BlockPos p = new BlockPos(x, Level1Layout.LAMP_Y, z);
				if (!level.isLoaded(p)) continue;
				double d = Math.sqrt(p.distSqr(from));
				int delay = power ? 4 + (int) (d * 1.2) : 1 + (int) (d * 0.3);
				level.scheduleTick(p, Level1Blocks.INDUSTRIAL_LAMP, delay);
			}
		}
	}

	/** Lamps of one loaded chunk set to their district's power, at once. */
	private static void reconcile(ServerLevel level, ChunkPos chunk) {
		if (!level.hasChunk(chunk.x(), chunk.z())) return;
		Level1Layout l = Level1.layout(level);
		boolean power = get(level).powered(level, chunk.getMinBlockX(), chunk.getMinBlockZ());
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x++) {
			for (int z = chunk.getMinBlockZ(); z <= chunk.getMaxBlockZ(); z++) {
				if (!l.lamp(x, z)) continue;
				BlockState s = level.getBlockState(p.set(x, Level1Layout.LAMP_Y, z));
				if (s.is(Level1Blocks.INDUSTRIAL_LAMP) && s.getValue(IndustrialLampBlock.LIT) != power) {
					level.setBlock(p, s.setValue(IndustrialLampBlock.LIT, power), Block.UPDATE_CLIENTS);
				}
			}
		}
	}

	public static void init() {
		ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) -> {
			if (level.dimension() != Level1.LEVEL) return;
			ChunkPos c = chunk.getPos();
			Level1Layout l = Level1.layout(level);
			int dx = Level1Layout.district(c.getMinBlockX()), dz = Level1Layout.district(c.getMinBlockZ());
			if (get(level).powered(l, dx, dz) != l.litAtStart(dx, dz)) LOADED.add(c);
		});
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (level.dimension() != Level1.LEVEL) return;
			for (ChunkPos c; (c = LOADED.poll()) != null; ) reconcile(level, c);
		});
	}
}
