package com.yeyito.backrooms.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.player.Run;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * What Level 1's landmarks do (world/Level1Landmarks): the sectors whose master panel has been thrown (saved with the
 * level), and the two ways out that are places rather than machines: going down a sump's water to Level 2, and
 * climbing into the dispatch bay's trailer, which ends the run like the reception's front doors ({@link Run#escape}).
 */
public final class Level1Places extends SavedData {
	private static final Codec<Level1Places> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.LONG.listOf().fieldOf("thrown").forGetter(p -> new ArrayList<>(p.thrown))).apply(i, Level1Places::new));
	public static final SavedDataType<Level1Places> TYPE = new SavedDataType<>(
			Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "level_1_places"), Level1Places::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

	/** Sumps taken and trailers climbed into (QA). */
	public static int sumpDescents, dispatchEscapes;

	private final Set<Long> thrown = new HashSet<>();

	private Level1Places() {}

	private Level1Places(List<Long> thrown) {
		this.thrown.addAll(thrown);
	}

	public static Level1Places get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(TYPE);
	}

	private static long sector(int x, int z) {
		return Level1Layout.key(Math.floorDiv(Level1Layout.district(x), Level1Layout.SECTOR), Math.floorDiv(Level1Layout.district(z), Level1Layout.SECTOR));
	}

	/** Whether the master panel of the sector holding column (x, z) has been thrown. */
	public boolean thrown(int x, int z) {
		return thrown.contains(sector(x, z));
	}

	/** The master panel at {@code panel} was thrown: every district of its sector gets power, in a sweep out from it. */
	public static void throwPanel(ServerLevel level, BlockPos panel) {
		Level1Places places = get(level);
		places.thrown.add(sector(panel.getX(), panel.getZ()));
		places.setDirty();
		int sx = Math.floorDiv(Level1Layout.district(panel.getX()), Level1Layout.SECTOR) * Level1Layout.SECTOR;
		int sz = Math.floorDiv(Level1Layout.district(panel.getZ()), Level1Layout.SECTOR) * Level1Layout.SECTOR;
		Level1Power power = Level1Power.get(level);
		for (int i = 0; i < Level1Layout.SECTOR; i++)
			for (int j = 0; j < Level1Layout.SECTOR; j++)
				power.set(level, sx + i, sz + j, true, panel);
		Backrooms.LOGGER.info("[level1] master panel at {} thrown: sector {},{} lit", panel.toShortString(), sx / Level1Layout.SECTOR, sz / Level1Layout.SECTOR);
	}

	/** Players standing in a sump's water go down; players deep in the dispatch bay's trailer get out. */
	private static void check(ServerLevel level) {
		Level1Landmarks marks = Level1.props(level.getSeed()).landmarks();
		Level1Layout l = marks.layout();
		for (ServerPlayer p : List.copyOf(level.players())) {
			if (!p.isAlive() || p.isSpectator()) continue;
			int x = Mth.floor(p.getX()), z = Mth.floor(p.getZ());
			Level1Landmarks.Site s = marks.at(x, z);
			if (s == null) continue;
			if (s.kind() == Level1Landmarks.Kind.SUMP && inSumpWater(l, s, x, p.getY(), z)) {
				if (Levels.descend(p)) {
					sumpDescents++;
					Backrooms.LOGGER.info("[level1] {} went down the sump at {} {}", p.getName().getString(), x, z);
				}
			} else if (s.kind() == Level1Landmarks.Kind.DISPATCH_BAY && inTrailer(l, s, x, p.getY(), z) && !Run.escaped(p)) {
				dispatchEscapes++;
				Backrooms.LOGGER.info("[level1] {} climbed into the dispatch bay's truck at {} {}", p.getName().getString(), x, z);
				Run.escape(level, p.blockPosition());
			}
		}
	}

	/** Inside a sump's shaft and down at its water. */
	public static boolean inSumpWater(Level1Layout l, Level1Landmarks.Site s, int x, double y, int z) {
		int[] c = Level1Landmarks.sumpCentre(s);
		if (Math.abs(x - c[0]) > 1 || Math.abs(z - c[1]) > 1) return false;
		return y < l.floorY(c[0], c[1]) - Level1Landmarks.SUMP_AIR + 0.5;
	}

	/** Deep inside the dispatch bay's trailer. */
	public static boolean inTrailer(Level1Layout l, Level1Landmarks.Site s, int x, double y, int z) {
		int[] uv = s.uv(x, z);
		int floor = l.floorY(x, z);
		return uv[0] >= Level1Landmarks.TRUCK_U0 && uv[0] <= Level1Landmarks.TRUCK_U0 + 3 && uv[1] >= Level1Landmarks.TRUCK_GONE_V
				&& uv[1] <= Level1Landmarks.TRUCK_V1 && y >= floor + 0.5 && y < floor + 4;
	}

	public static void init() {
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (level.dimension() != Level1.LEVEL || level.getGameTime() % 4 != 0) return;
			check(level);
		});
	}
}
