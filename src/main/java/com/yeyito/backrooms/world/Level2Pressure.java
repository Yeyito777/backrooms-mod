package com.yeyito.backrooms.world;

import com.mojang.serialization.Codec;
import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.block.level2.CrackedJointBlock;
import com.yeyito.backrooms.block.level2.GaugePanelBlock;
import com.yeyito.backrooms.block.level2.KeyCageBlock;
import com.yeyito.backrooms.block.level2.Level2Blocks;
import com.yeyito.backrooms.block.level2.PressureDoorBlock;
import com.yeyito.backrooms.block.level2.ValveWheelBlock;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Damage;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Level 2's steam (design/levels/level2): which lines are live, and everything that follows from it near players.
 *
 * <p>A valve key on a line's wheel turns the line live or dead ({@link #turn}). A line's pressure (0-4) follows a step
 * every half second, so needles climb and doors grind open over a couple of seconds. With pressure up: the line's
 * cracked joints hiss for a second and then jet a curtain of steam across their tunnel for three, then rest two, over
 * and over (burns on the head, torso and arms, a hit every half second inside it); its stash door lifts. With all three
 * lines full, the boiler room's door lifts and the key cage's latch blows. A patched joint never jets again.
 *
 * <p>From anywhere in a sector the boiler's rumble comes from its direction, louder the closer you are.
 */
public final class Level2Pressure extends SavedData {
	public static final Codec<Level2Pressure> CODEC = Codec.unboundedMap(Codec.STRING, Codec.INT)
			.xmap(Level2Pressure::new, p -> p.lines);
	public static final SavedDataType<Level2Pressure> TYPE = new SavedDataType<>(
			Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "level_2_pressure"), Level2Pressure::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
	public static final ResourceKey<DamageType> SCALDED = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "scalded"));

	/** Leak cycle in ticks: hiss until JET, jet until REST, rest until CYCLE. */
	public static final int CYCLE = 120, JET = 20, REST = 80;
	/** Pressure at which a line's joints leak. */
	public static final int LEAK_PRESSURE = 2, FULL = 4;
	private static final int STEP_TICKS = 10;
	private static final double RUMBLE_RANGE = 150;

	/** "sx,sz,line" -> live bit | pressure << 1. Lines not in here are as the layout starts them (pressure full if live). */
	private final Map<String, Integer> lines;

	public Level2Pressure() {
		this(new HashMap<>());
	}

	private Level2Pressure(Map<String, Integer> lines) {
		this.lines = new HashMap<>(lines);
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(Level2Pressure::tick);
	}

	public static Level2Pressure get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(TYPE);
	}

	public static @Nullable Level2Layout layout(ServerLevel level) {
		return level.getChunkSource().getGenerator() instanceof Level2ChunkGenerator g ? g.layout(level.getSeed()) : null;
	}

	private static String key(Level2Layout.Sector s, int line) {
		return s.sx + "," + s.sz + "," + line;
	}

	private int raw(Level2Layout.Sector s, int line) {
		Integer v = lines.get(key(s, line));
		if (v != null) return v;
		return s.lines[line].startsLive ? 1 | FULL << 1 : 0;
	}

	public boolean live(Level2Layout.Sector s, int line) {
		return (raw(s, line) & 1) != 0;
	}

	public int pressure(Level2Layout.Sector s, int line) {
		return raw(s, line) >> 1;
	}

	public void set(Level2Layout.Sector s, int line, boolean live, int pressure) {
		lines.put(key(s, line), (live ? 1 : 0) | pressure << 1);
		setDirty();
	}

	public boolean full(Level2Layout.Sector s) {
		for (int l = 0; l < 3; l++) if (pressure(s, l) < FULL) return false;
		return true;
	}

	/** A valve key on the wheel at {@code pos}: its line goes live or dead. */
	public static void turn(ServerLevel level, BlockPos pos, BlockState state) {
		if (state.is(Level2Blocks.VALVE_WHEEL) && state.getValue(ValveWheelBlock.CHAINED)) {
			ValveWheelBlock.rattle(level, pos);
			return;
		}
		Level2Layout layout = layout(level);
		Level2Layout.Line line = layout == null ? null : layout.valve(pos.getX(), pos.getZ());
		boolean open = !state.getValue(ValveWheelBlock.OPEN);
		if (line != null) {
			Level2Layout.Sector s = layout.sectorAt(pos.getX(), pos.getZ());
			int l = java.util.Arrays.asList(s.lines).indexOf(line);
			open = turnLine(level, s, l);
		}
		level.setBlock(pos, state.setValue(ValveWheelBlock.OPEN, open), Block.UPDATE_CLIENTS);
		level.playSound(null, pos, Level2Blocks.VALVE_TURN, SoundSource.BLOCKS, 1.0F, open ? 0.9F : 0.75F);
	}

	/**
	 * Turns line {@code line} of sector {@code s} live or dead from anywhere along it (the Plumber's Wrench on its
	 * pipe): the same as a valve key on its wheel; the wheel follows on the next step. Returns whether it is now live.
	 */
	public static boolean turnLine(ServerLevel level, Level2Layout.Sector s, int line) {
		Level2Pressure p = get(level);
		boolean open = !p.live(s, line);
		p.set(s, line, open, p.pressure(s, line));
		return open;
	}

	/** Wraps the cracked joint at {@code pos} for good (a patch, or the Plumber's hands); false if it is no open joint. */
	public static boolean patch(ServerLevel level, BlockPos pos) {
		BlockState st = level.getBlockState(pos);
		if (!st.is(Level2Blocks.CRACKED_JOINT) || st.getValue(CrackedJointBlock.PATCHED)) return false;
		level.setBlock(pos, st.setValue(CrackedJointBlock.PATCHED, true).setValue(CrackedJointBlock.TAPED, false).setValue(CrackedJointBlock.LIVE, false), Block.UPDATE_CLIENTS);
		level.playSound(null, pos, Level2Blocks.PATCH_SOUND, SoundSource.BLOCKS, 1.0F, 0.9F + level.getRandom().nextFloat() * 0.2F);
		return true;
	}

	/** The wheel of line {@code line} (at y PIPE_Y - 1). */
	public static BlockPos wheel(Level2Layout.Sector s, int line) {
		return new BlockPos(s.lines[line].valveX, Level2Layout.PIPE_Y - 1, s.lines[line].valveZ);
	}

	/** Whether a valve chain is locked round the line's wheel: nothing may turn it then. An unloaded wheel is not chained. */
	public static boolean chained(ServerLevel level, Level2Layout.Sector s, int line) {
		BlockPos pos = wheel(s, line);
		if (!level.isLoaded(pos)) return false;
		BlockState st = level.getBlockState(pos);
		return st.is(Level2Blocks.VALVE_WHEEL) && st.getValue(ValveWheelBlock.CHAINED);
	}

	/** Puts a line live or dead from code (the Stoker's hands on the wheel); its wheel turns to match on the next step. */
	public static void setLive(ServerLevel level, Level2Layout.Sector s, int line, boolean live) {
		Level2Pressure p = get(level);
		if (p.live(s, line) == live) return;
		p.set(s, line, live, p.pressure(s, line));
		BlockPos pos = wheel(s, line);
		if (level.isLoaded(pos)) {
			BlockState st = level.getBlockState(pos);
			if (st.is(Level2Blocks.VALVE_WHEEL)) level.setBlock(pos, st.setValue(ValveWheelBlock.OPEN, live), Block.UPDATE_CLIENTS);
		}
	}

	/** The line of sector-at-(x, z) painted {@code colour} (Level2Layout.RED/YELLOW/BLUE), or -1. */
	public static int lineOfColour(Level2Layout.Sector s, int colour) {
		for (int l = 0; l < 3; l++) if (s.lines[l].colour == colour) return l;
		return -1;
	}

	// ---------- relief valves and propped doors (things lane) ----------

	/** Lines venting through a relief valve: "sx,sz,line" -> game time the vent closes. Not saved: a vent lasts seconds. */
	private final Map<String, Long> vents = new HashMap<>();
	/** Pressure doors cranked open by hand (master valve key): door centre -> game time it drops again. Not saved. */
	private final Map<Long, Long> propped = new HashMap<>();

	/** A relief valve opened on line {@code line}: its pressure falls to nothing at once and stays down for {@code ticks}. */
	public static void vent(ServerLevel level, Level2Layout.Sector s, int line, int ticks) {
		Level2Pressure p = get(level);
		p.vents.put(key(s, line), level.getGameTime() + ticks);
		p.set(s, line, p.live(s, line), 0);
		step(level, p, s);
	}

	public static boolean venting(ServerLevel level, Level2Layout.Sector s, int line) {
		Long until = get(level).vents.get(key(s, line));
		return until != null && until > level.getGameTime();
	}

	/** Holds the pressure door whose centre is {@code door} open for {@code ticks} whatever its line does. */
	public static void prop(ServerLevel level, Level2Layout.Door door, int ticks) {
		Level2Pressure p = get(level);
		p.propped.put(BlockPos.asLong(door.x(), 0, door.z()), level.getGameTime() + ticks);
		Level2Layout layout = layout(level);
		if (layout != null) step(level, p, layout.sectorAt(door.x(), door.z()));
	}

	private boolean propped(ServerLevel level, Level2Layout.Door door) {
		Long until = propped.get(BlockPos.asLong(door.x(), 0, door.z()));
		return until != null && until > level.getGameTime();
	}

	/**
	 * Steam on a player (a jet, a vent, a creature's breath): lands as a burn on the head, torso or an arm. A steam mask
	 * keeps it off the head and halves the rest; a heat suit takes four fifths off the torso and arms. Both wear a little.
	 */
	public static void scald(ServerLevel level, ServerPlayer p, DamageSource source, float dmg) {
		BodyPart[] parts = {BodyPart.HEAD, BodyPart.TORSO, BodyPart.LEFT_ARM, BodyPart.RIGHT_ARM};
		BodyPart part = parts[p.getRandom().nextInt(parts.length)];
		var head = p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD);
		var chest = p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST);
		boolean mask = head.is(com.yeyito.backrooms.item.Level2Items.STEAM_MASK), suit = chest.is(com.yeyito.backrooms.item.Level2Items.HEAT_SUIT);
		float d = dmg;
		if (mask) d *= part == BodyPart.HEAD ? 0 : 0.5F;
		if (suit && part != BodyPart.HEAD) d *= 0.2F;
		if (mask) head.hurtAndBreak(1, p, net.minecraft.world.entity.EquipmentSlot.HEAD);
		if (suit) chest.hurtAndBreak(1, p, net.minecraft.world.entity.EquipmentSlot.CHEST);
		if (d <= 0.05F) return;
		float hit = d;
		Damage.aimed(() -> p.hurtServer(level, source, hit), Damage.Kind.BURN, part);
	}

	public static DamageSource steam(ServerLevel level) {
		return new DamageSource(level.damageSources().damageTypes.getOrThrow(SCALDED));
	}

	// ---------- ticking ----------

	private static void tick(MinecraftServer server) {
		ServerLevel level = server.getLevel(Level2.LEVEL);
		if (level == null || level.players().isEmpty()) return;
		Level2Layout layout = layout(level);
		if (layout == null) return;
		Level2Pressure p = get(level);
		long time = level.getGameTime();
		Set<Level2Layout.Sector> near = new HashSet<>();
		for (ServerPlayer pl : level.players()) {
			int x = pl.getBlockX(), z = pl.getBlockZ();
			for (int dx = -48; dx <= 48; dx += 48) for (int dz = -48; dz <= 48; dz += 48) near.add(layout.sectorAt(x + dx, z + dz));
			if (time % 60 == pl.getId() % 60) rumble(layout, pl);
		}
		for (Level2Layout.Sector s : near) {
			if (time % STEP_TICKS == 0) step(level, p, s);
			for (Level2Layout.Leak leak : s.leaks) jet(level, leak, time);
		}
	}

	/** Pressures one step toward their valves, then everything they drive. */
	private static void step(ServerLevel level, Level2Pressure p, Level2Layout.Sector s) {
		for (int l = 0; l < 3; l++) {
			int now = p.pressure(s, l), target = p.live(s, l) && !venting(level, s, l) ? FULL : 0;
			if (now != target) p.set(s, l, p.live(s, l), now + Integer.signum(target - now));
		}
		for (int[] g : s.gauges) {
			BlockPos pos = new BlockPos(g[0], Level2Layout.FLOOR_Y + 2, g[1]);
			if (!level.isLoaded(pos)) continue;
			BlockState st = level.getBlockState(pos);
			if (!st.is(Level2Blocks.GAUGE_PANEL)) continue;
			BlockState want = st;
			for (int l = 0; l < 3; l++) want = want.setValue(GaugePanelBlock.NEEDLES[s.lines[l].colour], p.pressure(s, l));
			if (want != st) level.setBlock(pos, want, Block.UPDATE_CLIENTS);
		}
		for (Level2Layout.Leak leak : s.leaks) {
			BlockPos pos = new BlockPos(leak.x(), Level2Layout.PIPE_Y, leak.z());
			if (!level.isLoaded(pos)) continue;
			BlockState st = level.getBlockState(pos);
			if (!st.is(Level2Blocks.CRACKED_JOINT)) continue;
			boolean live = !CrackedJointBlock.sealed(st) && p.pressure(s, leak.line()) >= LEAK_PRESSURE;
			if (st.getValue(CrackedJointBlock.LIVE) != live) level.setBlock(pos, st.setValue(CrackedJointBlock.LIVE, live), Block.UPDATE_CLIENTS);
		}
		for (int l = 0; l < 3; l++) {
			Level2Layout.Line line = s.lines[l];
			BlockPos pos = new BlockPos(line.valveX, Level2Layout.PIPE_Y - 1, line.valveZ);
			if (!level.isLoaded(pos)) continue;
			BlockState st = level.getBlockState(pos);
			if (st.is(Level2Blocks.VALVE_WHEEL) && st.getValue(ValveWheelBlock.OPEN) != p.live(s, l)) level.setBlock(pos, st.setValue(ValveWheelBlock.OPEN, p.live(s, l)), Block.UPDATE_CLIENTS);
		}
		boolean full = p.full(s);
		for (Level2Layout.Door door : s.doors) {
			boolean open = p.propped(level, door) || (door.line() < 0 ? full : p.pressure(s, door.line()) >= FULL);
			moveDoor(level, door, open ? 3 : 0);
		}
		int[] cage = s.cage();
		BlockPos cagePos = new BlockPos(cage[0], Level2Layout.FLOOR_Y + 1, cage[1]);
		if (full && level.isLoaded(cagePos)) {
			BlockState st = level.getBlockState(cagePos);
			if (st.is(Level2Blocks.KEY_CAGE) && st.getValue(KeyCageBlock.STATE) == KeyCageBlock.State.LOCKED) {
				level.setBlock(cagePos, st.setValue(KeyCageBlock.STATE, KeyCageBlock.State.OPEN), Block.UPDATE_CLIENTS);
				level.playSound(null, cagePos, Level2Blocks.BOILER_ROAR, SoundSource.BLOCKS, 2.0F, 1.0F);
				level.sendParticles(ParticleTypes.CLOUD, cage[0] + 0.5, cagePos.getY() + 0.8, cage[1] + 0.5, 30, 0.4, 0.3, 0.4, 0.08);
			}
		}
	}

	/** One lift step of a pressure door toward {@code target} (0 shut .. 3 open). */
	private static void moveDoor(ServerLevel level, Level2Layout.Door door, int target) {
		BlockPos centre = new BlockPos(door.x(), Level2Layout.FLOOR_Y + 1, door.z());
		if (!level.isLoaded(centre)) return;
		BlockState st = level.getBlockState(centre);
		if (!st.is(Level2Blocks.PRESSURE_DOOR)) return;
		int lift = st.getValue(PressureDoorBlock.LIFT);
		if (lift == target) return;
		int next = lift + Integer.signum(target - lift);
		for (int c = -1; c <= 1; c++) {
			for (int r = 0; r < 3; r++) {
				BlockPos pos = door.alongX() ? new BlockPos(door.x(), Level2Layout.FLOOR_Y + 1 + r, door.z() + c)
						: new BlockPos(door.x() + c, Level2Layout.FLOOR_Y + 1 + r, door.z());
				BlockState cell = level.getBlockState(pos);
				if (cell.is(Level2Blocks.PRESSURE_DOOR)) level.setBlock(pos, cell.setValue(PressureDoorBlock.LIFT, next), Block.UPDATE_CLIENTS);
			}
		}
		level.playSound(null, centre.above(), next == 0 || next == 3 ? Level2Blocks.DOOR_THUD : Level2Blocks.DOOR_MOVE, SoundSource.BLOCKS, 1.2F,
				0.9F + level.getRandom().nextFloat() * 0.1F);
		if (next == 3) level.sendParticles(ParticleTypes.CLOUD, door.x() + 0.5, Level2Layout.CEILING_Y - 0.3, door.z() + 0.5, 12, 0.8, 0.1, 0.8, 0.02);
	}

	/** The jet cycle of one joint, if it is live and loaded. */
	private static void jet(ServerLevel level, Level2Layout.Leak leak, long time) {
		BlockPos pos = new BlockPos(leak.x(), Level2Layout.PIPE_Y, leak.z());
		if (!level.isLoaded(pos)) return;
		int phase = (int) ((time + leak.phase()) % CYCLE);
		if (phase >= REST) return;
		BlockState st = level.getBlockState(pos);
		if (!st.is(Level2Blocks.CRACKED_JOINT) || !st.getValue(CrackedJointBlock.LIVE)) return;
		double x = leak.x() + 0.5, z = leak.z() + 0.5, y = Level2Layout.PIPE_Y + 0.3;
		if (phase == 0) level.playSound(null, pos, Level2Blocks.LEAK_HISS, SoundSource.BLOCKS, 1.0F, 0.95F + level.getRandom().nextFloat() * 0.1F);
		if (phase < JET) {
			if (phase % 2 == 0) level.sendParticles(ParticleTypes.WHITE_SMOKE, x, y, z, 3 + phase / 5, 0.2, 0.05, 0.2, 0.015);
			return;
		}
		if (phase == JET) level.playSound(null, pos, Level2Blocks.LEAK_JET, SoundSource.BLOCKS, 1.4F, 0.95F + level.getRandom().nextFloat() * 0.1F);
		// the curtain: across the tunnel (3 wide), from the pipe to the floor
		var r = level.getRandom();
		for (int i = 0; i < 9; i++) {
			double across = (r.nextDouble() - 0.5) * 2.8, along = (r.nextDouble() - 0.5) * 0.6;
			double px = leak.alongX() ? x + along : x + across, pz = leak.alongX() ? z + across : z + along;
			level.sendParticles(i % 3 == 0 ? ParticleTypes.WHITE_SMOKE : ParticleTypes.CLOUD, px, y, pz, 0, 0, -1, 0, 0.3 + r.nextDouble() * 0.15);
		}
		if (phase % 4 == 0) level.sendParticles(ParticleTypes.POOF, x, Level2Layout.FLOOR_Y + 1.1, z, 3, leak.alongX() ? 0.2 : 1.2, 0.05, leak.alongX() ? 1.2 : 0.2, 0.02);
		if ((phase - JET) % 10 != 0) return;
		AABB box = leak.alongX() ? new AABB(leak.x() - 0.1, Level2Layout.FLOOR_Y + 1, leak.z() - 1, leak.x() + 1.1, Level2Layout.CEILING_Y, leak.z() + 2)
				: new AABB(leak.x() - 1, Level2Layout.FLOOR_Y + 1, leak.z() - 0.1, leak.x() + 2, Level2Layout.CEILING_Y, leak.z() + 1.1);
		DamageSource source = steam(level);
		List<ServerPlayer> hit = level.getPlayers(p -> p.isAlive() && !p.isSpectator() && p.getBoundingBox().intersects(box));
		for (ServerPlayer p : hit) scald(level, p, source, 2.0F);
	}

	/** The boiler's rumble from its direction, louder as the player nears it (a signpost you can hear from anywhere in the sector). */
	private static void rumble(Level2Layout layout, ServerPlayer p) {
		int[] c = layout.sectorAt(p.getBlockX(), p.getBlockZ()).boilerCentre();
		Vec3 to = new Vec3(c[0] + 0.5 - p.getX(), 0, c[1] + 0.5 - p.getZ());
		double d = to.length();
		if (d > RUMBLE_RANGE) return;
		Vec3 at = d < 6 ? p.position() : p.position().add(to.normalize().scale(Math.min(d, 8)));
		float volume = (float) (0.15 + 0.85 * Math.pow(1 - d / RUMBLE_RANGE, 1.6));
		p.connection.send(new ClientboundSoundPacket(level(p).registryAccess().lookupOrThrow(Registries.SOUND_EVENT).wrapAsHolder(Level2Blocks.BOILER_RUMBLE),
				SoundSource.AMBIENT, at.x, p.getEyeY(), at.z, volume, 1.0F, p.getRandom().nextLong()));
	}

	private static ServerLevel level(ServerPlayer p) {
		return p.level();
	}
}
