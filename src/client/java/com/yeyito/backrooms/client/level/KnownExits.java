package com.yeyito.backrooms.client.level;

import com.yeyito.backrooms.block.level0.Level0Fixtures;
import com.yeyito.backrooms.block.level0.LockedDoorBlock;
import com.yeyito.backrooms.block.level0.StairwellLampBlock;
import com.yeyito.backrooms.block.level0.ThinWallBlock;
import com.yeyito.backrooms.client.inventory.LevelInfo;
import com.yeyito.backrooms.player.Vitals;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Exits this client has found, per world (like ExploredMap) and level: what the Level tab lists under the map. A level
 * reports one with {@link #found}; the tab shows the nearest of each kind with its distance and direction and puts a
 * marker on the map. Kept in game dir backrooms/exits/WORLD.txt as lines "dimension kind x z".
 *
 * <p>Level 0's: a thin wall once one bleeds where you can see it, an exit door once you've tried one's handle, and a
 * stairwell once you've seen the light at its top.
 * Level 1's: a freight lift once one of its amber beacons is near enough to flicker; a sump, the express lift and the
 * dispatch bay once their grate, call button or dock bumpers are in plain sight close by.
 */
public final class KnownExits {
	private static final Logger LOG = LoggerFactory.getLogger("backrooms/exits");
	/** Sanity under which thin walls show themselves. */
	public static final float REVEAL = 0.5f;
	private static final int FOUND = 0xFF6FBF5A;

	private static String worldKey;
	/** dimension -> kind -> columns {x, z}, in the order found. */
	private static final Map<Identifier, Map<String, List<int[]>>> exits = new LinkedHashMap<>();

	private KnownExits() {}

	public static void init() {
		ThinWallBlock.revealed = () -> {
			Player p = Minecraft.getInstance().player;
			return p != null && !p.isCreative() && !p.isSpectator() && Vitals.sanity(p) < REVEAL;
		};
		ThinWallBlock.seen = pos -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.level != null) found(mc.level.dimension().identifier(), "thin_wall", pos.getX(), pos.getZ());
		};
		StairwellLampBlock.seen = pos -> {
			// The light at the top of a stairwell that only goes down, in plain sight close by.
			Minecraft mc = Minecraft.getInstance();
			if (mc.level == null || mc.player == null) return;
			net.minecraft.world.phys.Vec3 eye = mc.player.getEyePosition(), lamp = net.minecraft.world.phys.Vec3.atCenterOf(pos);
			if (eye.distanceToSqr(lamp) > 14 * 14) return;
			var hit = mc.level.clip(new net.minecraft.world.level.ClipContext(eye, lamp, net.minecraft.world.level.ClipContext.Block.OUTLINE,
					net.minecraft.world.level.ClipContext.Fluid.NONE, mc.player));
			if (hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS || hit.getBlockPos().equals(pos))
				found(mc.level.dimension().identifier(), "stairwell", pos.getX(), pos.getZ());
		};
		com.yeyito.backrooms.block.level1.WarningBeaconBlock.seen = pos -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.level != null) found(mc.level.dimension().identifier(), "freight_lift", pos.getX(), pos.getZ());
		};
		// Level 1's rarer ways out, once seen close by and in plain sight: a sump's grate, the express lift's button, the
		// dispatch bay's dock bumpers (the truck's mouth is what goes on the map).
		com.yeyito.backrooms.block.level1.SumpGrateBlock.seen = pos -> sighted(pos, 10, "sump", pos.getX(), pos.getZ());
		com.yeyito.backrooms.block.level1.ExpressCallBlock.seen = pos -> sighted(pos, 12, "express_lift", pos.getX(), pos.getZ());
		com.yeyito.backrooms.block.level1.DockBumperBlock.seen = pos -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.level == null) return;
			com.yeyito.backrooms.world.Level1Layout l = com.yeyito.backrooms.world.Level1.layout(mc.level);
			if (l == null) return;
			var s = com.yeyito.backrooms.world.Level1.props(l.seed()).landmarks().at(pos.getX(), pos.getZ());
			if (s == null || s.kind() != com.yeyito.backrooms.world.Level1Landmarks.Kind.DISPATCH_BAY) return;
			int[] t = com.yeyito.backrooms.world.Level1Landmarks.truck(s);
			sighted(pos, 16, "dispatch_bay", t[0], t[1]);
		};
		// Level 2's: the storm drain once its culvert lining is in sight where the tunnel goes down into the water (the
		// dead end goes on the map), the master valve once in plain sight close by, the surface hatch once its ladder is.
		com.yeyito.backrooms.block.level2.places.SeenBlock.culvertSeen = pos -> {
			if (pos.getY() >= com.yeyito.backrooms.world.Level2Layout.FLOOR_Y)
				sighted(pos, 10, "outfall", Math.floorDiv(pos.getX(), 8) * 8 + 4, Math.floorDiv(pos.getZ(), 8) * 8 + 4);
		};
		com.yeyito.backrooms.block.level2.places.MasterValveBlock.seen = pos -> sighted(pos, 12, "master_valve", pos.getX(), pos.getZ());
		com.yeyito.backrooms.block.level2.places.HatchLadderBlock.seen = pos -> sighted(pos, 14, "surface_hatch",
				Math.floorDiv(pos.getX(), 8) * 8 + 4, Math.floorDiv(pos.getZ(), 8) * 8 + 4);
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level.isClientSide()) {
				BlockState s = level.getBlockState(hit.getBlockPos());
				if (s.is(Level0Fixtures.LOCKED_DOOR)) {
					BlockPos lower = s.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER ? hit.getBlockPos() : hit.getBlockPos().below();
					if (LockedDoorBlock.signedExit(level, lower)) found(level.dimension().identifier(), "exit_door", lower.getX(), lower.getZ());
				}
			}
			return InteractionResult.PASS;
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> mc.execute(() -> {
			worldKey = null;
			exits.clear();
		}));
		LevelInfo.exitSource = KnownExits::rows;
	}

	/** Found when the block at {@code pos} is within {@code range} blocks and in plain sight; marks column (x, z). */
	private static void sighted(BlockPos pos, double range, String kind, int x, int z) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) return;
		net.minecraft.world.phys.Vec3 eye = mc.player.getEyePosition(), at = net.minecraft.world.phys.Vec3.atCenterOf(pos);
		if (eye.distanceToSqr(at) > range * range) return;
		var hit = mc.level.clip(new net.minecraft.world.level.ClipContext(eye, at, net.minecraft.world.level.ClipContext.Block.OUTLINE,
				net.minecraft.world.level.ClipContext.Fluid.NONE, mc.player));
		if (hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS || hit.getBlockPos().equals(pos)) found(mc.level.dimension().identifier(), kind, x, z);
	}

	/** The player found an exit of this kind at column (x, z) in dimension {@code dim}. */
	public static void found(Identifier dim, String kind, int x, int z) {
		if (!loaded()) return;
		List<int[]> list = exits.computeIfAbsent(dim, d -> new LinkedHashMap<>()).computeIfAbsent(kind, k -> new ArrayList<>());
		for (int[] c : list) if (Math.abs(c[0] - x) <= 2 && Math.abs(c[1] - z) <= 2) return;
		list.add(new int[] {x, z});
		try {
			Path f = file();
			Files.createDirectories(f.getParent());
			Files.writeString(f, dim + " " + kind + " " + x + " " + z + "\n", java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
		} catch (IOException e) {
			LOG.warn("Couldn't save exit", e);
		}
	}

	/** The Level tab's rows for {@code dim}: per kind, the nearest one found. */
	public static List<LevelInfo.Exit> rows(Identifier dim) {
		Minecraft mc = Minecraft.getInstance();
		if (!loaded() || mc.player == null) return List.of();
		List<LevelInfo.Exit> out = new ArrayList<>();
		int px = mc.player.getBlockX(), pz = mc.player.getBlockZ();
		for (Map.Entry<String, List<int[]>> e : exits.getOrDefault(dim, Map.of()).entrySet()) {
			int[] best = null;
			long bestD = Long.MAX_VALUE;
			for (int[] c : e.getValue()) {
				long d = (long) (c[0] - px) * (c[0] - px) + (long) (c[1] - pz) * (c[1] - pz);
				if (d < bestD) {
					bestD = d;
					best = c;
				}
			}
			if (best == null) continue;
			String name = Component.translatableWithFallback("exit.backrooms." + e.getKey(), e.getKey()).getString();
			out.add(new LevelInfo.Exit(name, where(best[0] - px, best[1] - pz), FOUND, best));
		}
		return out;
	}

	/** "340 m NE"; "here" within a couple of blocks. */
	static String where(int dx, int dz) {
		int d = (int) Math.round(Math.sqrt((double) dx * dx + (double) dz * dz));
		if (d <= 2) return "here";
		String[] names = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
		double yaw = Math.toDegrees(Math.atan2(-dx, dz)); // Minecraft yaw: 0 = south (+z), 90 = west (-x)
		return d + " m " + names[(int) Math.floorMod(Math.round(yaw / 45), 8)];
	}

	private static boolean loaded() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return false;
		String key = ExploredMap.worldKey(mc);
		if (key.equals(worldKey)) return true;
		worldKey = key;
		exits.clear();
		try {
			Path f = file();
			if (Files.exists(f)) {
				for (String line : Files.readAllLines(f)) {
					String[] w = line.trim().split(" ");
					if (w.length != 4) continue;
					Identifier dim = Identifier.tryParse(w[0]);
					if (dim == null) continue;
					exits.computeIfAbsent(dim, d -> new LinkedHashMap<>()).computeIfAbsent(w[1], k -> new ArrayList<>())
							.add(new int[] {Integer.parseInt(w[2]), Integer.parseInt(w[3])});
				}
			}
		} catch (IOException | NumberFormatException e) {
			LOG.warn("Couldn't read exits", e);
		}
		return true;
	}

	private static Path file() {
		return Minecraft.getInstance().gameDirectory.toPath().resolve("backrooms").resolve("exits").resolve(worldKey + ".txt");
	}
}
