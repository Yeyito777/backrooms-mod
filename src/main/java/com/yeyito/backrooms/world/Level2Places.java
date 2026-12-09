package com.yeyito.backrooms.world;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.block.level2.Level2Blocks;
import com.yeyito.backrooms.block.level2.LineColour;
import com.yeyito.backrooms.block.level2.places.Level2PlaceBlocks;
import com.yeyito.backrooms.block.level2.places.LineGaugeBlock;
import com.yeyito.backrooms.block.level2.places.MasterValveBlock;
import com.yeyito.backrooms.player.Run;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What Level 2's landmarks do (world/Level2Landmarks): the overseer's master valve, which sets every line of its sector
 * live through {@link Level2Pressure} (so the boiler room's door lifts and its cage opens as if the plumbing were done),
 * the gauge hall's live dials, and the two ways out that are places: through the storm drain's bars into the daylight,
 * and up the surface hatch's ladder. Both end the run like the boiler room's exit door ({@link Run#escape}).
 */
public final class Level2Places {
	/** Outfalls and hatches climbed out of, master valves turned (QA). */
	public static int outfallEscapes, hatchEscapes, masterTurns;

	private Level2Places() {}

	/** A hand on the master valve: shut, it opens and every line of the sector goes live; open, it won't go back. */
	public static void turnMaster(ServerLevel level, BlockPos pos, BlockState state) {
		if (state.getValue(MasterValveBlock.OPEN)) {
			level.playSound(null, pos, Level2Blocks.VALVE_STUCK, SoundSource.BLOCKS, 0.9F, 0.7F);
			return;
		}
		Level2Layout l = Level2Pressure.layout(level);
		if (l == null) return;
		Level2Layout.Sector s = l.sectorAt(pos.getX(), pos.getZ());
		Level2Pressure p = Level2Pressure.get(level);
		for (int i = 0; i < 3; i++) p.set(s, i, true, p.pressure(s, i));
		level.setBlock(pos, state.setValue(MasterValveBlock.OPEN, true), Block.UPDATE_CLIENTS);
		level.playSound(null, pos, Level2PlaceBlocks.MASTER_TURN, SoundSource.BLOCKS, 1.4F, 1.0F);
		level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 1.4, pos.getZ() + 0.5, 16, 0.5, 0.3, 0.5, 0.03);
		masterTurns++;
		Backrooms.LOGGER.info("[level2] master valve at {} turned: sector {},{} live", pos.toShortString(), s.sx, s.sz);
	}

	/** Deep in the culvert, past the bars: out. */
	public static boolean pastBars(Level2Landmarks.Site s, int x, double y, int z) {
		if (s.kind() != Level2Landmarks.Kind.OUTFALL) return false;
		int[] r = Level2LandmarkBlocks.run(s, x, z);
		return r[0] > Level2LandmarkBlocks.BARS_A && r[0] < Level2LandmarkBlocks.DAYLIGHT_A && Math.abs(r[1]) <= 2 && y < 0;
	}

	/** Near the top of the hatch's shaft: out. */
	public static boolean upTheShaft(Level2Landmarks.Site s, double y) {
		return s.kind() == Level2Landmarks.Kind.SURFACE_HATCH && y >= Level2LandmarkBlocks.SHAFT_TOP - 3;
	}

	private static void check(ServerLevel level) {
		Level2Layout l = Level2Pressure.layout(level);
		if (l == null) return;
		Level2Landmarks marks = Level2Landmarks.of(l);
		for (ServerPlayer p : List.copyOf(level.players())) {
			if (!p.isAlive() || p.isSpectator() || Run.escaped(p)) continue;
			int x = Mth.floor(p.getX()), z = Mth.floor(p.getZ());
			Level2Landmarks.Site s = marks.at(x, z);
			if (s == null) continue;
			if (pastBars(s, x, p.getY(), z)) {
				outfallEscapes++;
				Backrooms.LOGGER.info("[level2] {} got out through the storm drain at {} {}", p.getName().getString(), x, z);
				Run.escape(level, p.blockPosition());
			} else if (upTheShaft(s, p.getY())) {
				hatchEscapes++;
				Backrooms.LOGGER.info("[level2] {} climbed out of the surface hatch at {} {}", p.getName().getString(), x, z);
				Run.escape(level, p.blockPosition());
			}
		}
	}

	/** The gauge halls near players: their live dials follow their lines' pressure. */
	private static void gauges(ServerLevel level) {
		Level2Layout l = Level2Pressure.layout(level);
		if (l == null) return;
		Level2Landmarks marks = Level2Landmarks.of(l);
		Level2Pressure p = Level2Pressure.get(level);
		for (ServerPlayer pl : level.players()) {
			int sx = Math.floorDiv(pl.getBlockX(), Level2Layout.SECTOR), sz = Math.floorDiv(pl.getBlockZ(), Level2Layout.SECTOR);
			for (Level2Landmarks.Site s : marks.sector(sx, sz)) {
				if (s.kind() != Level2Landmarks.Kind.GAUGE_HALL) continue;
				if (Math.abs(s.centreX() - pl.getBlockX()) > 48 || Math.abs(s.centreZ() - pl.getBlockZ()) > 48) continue;
				Level2Layout.Sector sec = l.sector(sx, sz);
				int[] live = Level2LandmarkBlocks.liveU(marks, s);
				for (int k = 0; k < 3; k++) {
					int[] xz = s.xz(live[k], s.breadth() - 2);
					BlockPos pos = new BlockPos(xz[0], Level2Layout.FLOOR_Y + 3, xz[1]);
					if (!level.isLoaded(pos)) continue;
					BlockState st = level.getBlockState(pos);
					if (!st.is(Level2PlaceBlocks.LINE_GAUGE) || st.getValue(LineColour.PROPERTY) == LineColour.GREY) continue;
					int want = p.pressure(sec, k);
					if (st.getValue(LineGaugeBlock.NEEDLE) != want) level.setBlock(pos, st.setValue(LineGaugeBlock.NEEDLE, want), Block.UPDATE_CLIENTS);
				}
			}
		}
	}

	/** Whether no player within 40 has pos in front of them (within ~65 degrees of where they look), and none is within 3. */
	static boolean unwatched(ServerLevel level, BlockPos pos) {
		net.minecraft.world.phys.Vec3 c = net.minecraft.world.phys.Vec3.atCenterOf(pos);
		for (ServerPlayer p : level.players()) {
			net.minecraft.world.phys.Vec3 to = c.subtract(p.getEyePosition());
			double d = to.length();
			if (d > 40) continue;
			if (d < 3 || to.scale(1 / d).dot(p.getLookAngle()) > 0.42) return false;
		}
		return true;
	}

	/**
	 * The things in a place that change while nobody's looking, never while anyone is: a locker in a locker room found
	 * open that was shut (or shut that was left open), a dead line's dial in a gauge hall reading something else.
	 */
	private static void unseen(ServerLevel level) {
		Level2Layout l = Level2Pressure.layout(level);
		if (l == null) return;
		Level2Landmarks marks = Level2Landmarks.of(l);
		net.minecraft.util.RandomSource r = level.getRandom();
		java.util.Set<Level2Landmarks.Site> near = new java.util.HashSet<>();
		for (ServerPlayer pl : level.players()) {
			int sx = Math.floorDiv(pl.getBlockX(), Level2Layout.SECTOR), sz = Math.floorDiv(pl.getBlockZ(), Level2Layout.SECTOR);
			for (int dx = -1; dx <= 1; dx++)
				for (int dz = -1; dz <= 1; dz++)
					for (Level2Landmarks.Site s : marks.sector(sx + dx, sz + dz))
						if (Math.abs(s.centreX() - pl.getBlockX()) <= 32 && Math.abs(s.centreZ() - pl.getBlockZ()) <= 32) near.add(s);
		}
		for (Level2Landmarks.Site s : near) {
			if (s.kind() == Level2Landmarks.Kind.LOCKER_ROOM && r.nextInt(30) == 0) {
				// one of its lockers, at random: a change every minute or two while someone's about
				int u = 2 + r.nextInt(s.length() - 4), v = r.nextBoolean() ? 1 : s.breadth() - 2;
				int[] xz = s.xz(u, v);
				BlockPos pos = new BlockPos(xz[0], Level2Layout.FLOOR_Y + 1, xz[1]);
				if (!level.isLoaded(pos)) continue;
				BlockState st = level.getBlockState(pos);
				if (!st.is(Level2PlaceBlocks.LOCKER) || !unwatched(level, pos)) continue;
				boolean open = st.getValue(com.yeyito.backrooms.block.level2.places.LockerBlock.OPEN);
				if (open || r.nextBoolean()) level.setBlock(pos, st.setValue(com.yeyito.backrooms.block.level2.places.LockerBlock.OPEN, !open), Block.UPDATE_CLIENTS);
			} else if (s.kind() == Level2Landmarks.Kind.GAUGE_HALL && r.nextInt(12) == 0) {
				int u = 2 + r.nextInt(s.length() - 4);
				int[] xz = s.xz(u, s.breadth() - 2);
				BlockPos pos = new BlockPos(xz[0], Level2Layout.FLOOR_Y + 2 + r.nextInt(3), xz[1]);
				if (!level.isLoaded(pos)) continue;
				BlockState st = level.getBlockState(pos);
				if (!st.is(Level2PlaceBlocks.LINE_GAUGE) || st.getValue(LineColour.PROPERTY) != LineColour.GREY || !unwatched(level, pos)) continue;
				int n = Mth.clamp(st.getValue(LineGaugeBlock.NEEDLE) + (r.nextBoolean() ? 1 : -1), 0, 4);
				level.setBlock(pos, st.setValue(LineGaugeBlock.NEEDLE, n), Block.UPDATE_CLIENTS);
			}
		}
	}

	public static void init() {
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (level.dimension() != Level2.LEVEL) return;
			long t = level.getGameTime();
			if (t % 4 == 0) check(level);
			if (t % 10 == 5) gauges(level);
			if (t % 20 == 11) unseen(level);
		});
	}
}
