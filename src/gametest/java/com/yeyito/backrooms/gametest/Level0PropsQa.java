package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.block.BackroomsBlocks;
import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.block.level0.StorageBlockEntity;
import com.yeyito.backrooms.world.Level0Layout;
import com.yeyito.backrooms.world.Level0Loot;
import com.yeyito.backrooms.world.Level0Props;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Level 0's generated props: one view of each kind found near the spawn, and a generated crate opened. */
final class Level0PropsQa {
	private Level0PropsQa() {}

	private static final Level0Props.Kind[] SHOW = {
			Level0Props.Kind.DESK, Level0Props.Kind.CRATE, Level0Props.Kind.BOX, Level0Props.Kind.LOCKED_DOOR_LOWER,
			Level0Props.Kind.BARRICADE, Level0Props.Kind.CHAIN_FENCE, Level0Props.Kind.EXIT_SIGN, Level0Props.Kind.SAWHORSE,
			Level0Props.Kind.WET_SIGN, Level0Props.Kind.FALLEN_TILE, Level0Props.Kind.OUTLET, Level0Props.Kind.AIR_VENT,
			Level0Props.Kind.FRIDGE_LOWER, Level0Props.Kind.MINI_FRIDGE,
	};

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		long seed = world.getServer().computeOnServer(s -> s.overworld().getSeed());
		Level0Props props = new Level0Props(new Level0Layout(seed));
		int[] spawn = Level0.spawnColumn(seed);
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		List<String> missing = new ArrayList<>();
		int[] crate = null;
		for (Level0Props.Kind kind : SHOW) {
			int[] hit = find(props, spawn, kind);
			if (hit == null) {
				missing.add(kind.name());
				continue;
			}
			if (kind == Level0Props.Kind.CRATE) crate = hit;
			int[] eye = viewpoint(props, hit);
			if (eye == null) {
				missing.add(kind.name() + "(no view)");
				continue;
			}
			double dx = hit[0] - eye[0], dz = hit[1] - eye[1], dy = hit[2] + 0.5 - (Level0Qa.standY(world, eye[0] + 0.5, eye[1] + 0.5) + 1.62);
			float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
			float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
			Level0Qa.tp(ctx, world, eye[0] + 0.5, eye[1] + 0.5, yaw, pitch);
			Qa.shot(ctx, "props-" + kind.name().toLowerCase());
		}
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		int[] stocked = findLooted(props, spawn, Level0Props.Kind.CRATE, Level0Loot.Table.SUPPLIES);
		if (stocked != null) crate = stocked;
		if (crate != null) open(ctx, world, props, crate, "props-crate-opened");
		int[] fridge = findLooted(props, spawn, Level0Props.Kind.FRIDGE_LOWER, Level0Loot.Table.FRIDGE);
		if (fridge != null) open(ctx, world, props, fridge, "props-fridge-opened");
		else missing.add("stocked fridge");
		loot(world, props, spawn);
		levelTab(ctx, world);
		if (!missing.isEmpty()) System.out.println("[Level0PropsQa] not found near the spawn: " + missing);
	}

	/** Stands in front of a generated container, opens it as a player would, and shoots the open screen. */
	private static void open(ClientGameTestContext ctx, TestSingleplayerContext world, Level0Props props, int[] at, String shot) {
		BlockPos pos = new BlockPos(at[0], at[2], at[1]);
		int[] stand = viewpoint(props, at);
		if (stand != null) {
			double dx = at[0] - stand[0], dz = at[1] - stand[1];
			Level0Qa.tp(ctx, world, stand[0] + 0.5, stand[1] + 0.5, (float) Math.toDegrees(Math.atan2(-dx, dz)), 10);
		}
		String opened = world.getServer().computeOnServer(s -> {
			ServerLevel level = s.getLevel(Level0.LEVEL);
			ServerPlayer p = s.getPlayerList().getPlayers().get(0);
			BlockEntity be = level.getBlockEntity(pos);
			if (!(be instanceof Container) || !(be instanceof MenuProvider m)) return "no container at the generated " + shot + " " + pos;
			p.openMenu(m);
			return null;
		});
		if (opened != null) throw new AssertionError(opened);
		ctx.waitTicks(5);
		Qa.shot(ctx, shot);
		ctx.setScreen(() -> null);
		ctx.waitTicks(3);
	}

	private static final java.util.Set<Level0Props.Kind> CONTAINERS = java.util.EnumSet.of(Level0Props.Kind.CRATE, Level0Props.Kind.BOX,
			Level0Props.Kind.FILING_CABINET, Level0Props.Kind.FRIDGE_LOWER, Level0Props.Kind.MINI_FRIDGE);

	/**
	 * Every loot table loads, and the generated containers near the spawn unpack to what their table says: the ones
	 * picked empty stay empty, the rest are mostly stocked. Prints a census per table.
	 */
	private static void loot(TestSingleplayerContext world, Level0Props props, int[] spawn) {
		String result = world.getServer().computeOnServer(s -> {
			for (Level0Loot.Table t : Level0Loot.Table.values()) {
				if (s.reloadableRegistries().getLootTable(t.key) == net.minecraft.world.level.storage.loot.LootTable.EMPTY) return "loot table missing: " + t.key;
			}
			ServerLevel level = s.getLevel(Level0.LEVEL);
			java.util.Map<String, int[]> census = new java.util.TreeMap<>(); // table -> {containers, stocked, stacks}
			java.util.Map<String, Integer> items = new java.util.TreeMap<>();
			int r = 80;
			for (int x = spawn[0] - r; x <= spawn[0] + r; x++) {
				for (int z = spawn[1] - r; z <= spawn[1] + r; z++) {
					if (props.layout().wall(x, z)) continue;
					Level0Props.Prop[] col = props.column(x, z);
					for (int y = 1; y < col.length; y++) {
						if (col[y] == null || !CONTAINERS.contains(col[y].kind())) continue;
						Level0Loot.Table t = Level0Loot.table(props.layout(), col[y].kind(), x, y, z);
						BlockEntity be = level.getBlockEntity(new BlockPos(x, y, z));
						if (!(be instanceof StorageBlockEntity c)) {
							return "no container at generated " + col[y].kind() + " " + x + "," + y + "," + z;
						}
						c.unpackLootTable(null);
						int stacks = 0;
						for (int i = 0; i < c.getContainerSize(); i++) {
							net.minecraft.world.item.ItemStack st = c.getItem(i);
							if (st.isEmpty()) continue;
							stacks++;
							items.merge(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(st.getItem()).getPath(), st.getCount(), Integer::sum);
						}
						String name = col[y].kind() + ":" + (t == null ? "empty" : t.name().toLowerCase());
						if (t == null && stacks > 0) return name + " at " + x + "," + y + "," + z + " has items";
						int[] row = census.computeIfAbsent(name, k -> new int[3]);
						row[0]++;
						if (stacks > 0) row[1]++;
						row[2] += stacks;
					}
				}
			}
			StringBuilder out = new StringBuilder();
			census.forEach((k, v) -> out.append(String.format("%n  %-28s %3d containers, %3d stocked, %4d stacks", k, v[0], v[1], v[2])));
			System.out.println("[Level0PropsQa] loot census within " + r + " blocks:" + out + "\n  items: " + items);
			for (var e : census.entrySet()) {
				if (!e.getKey().endsWith(":empty") && e.getValue()[0] >= 3 && e.getValue()[1] == 0) return "nothing stocked in " + e.getKey();
			}
			return census.keySet().stream().anyMatch(k -> !k.endsWith(":empty")) ? null : "no stocked containers near the spawn";
		});
		if (result != null) throw new AssertionError(result);
	}

	/** Nearest container of this kind whose generated table is {@code table}: {x, z, y}. */
	private static int[] findLooted(Level0Props props, int[] from, Level0Props.Kind kind, Level0Loot.Table table) {
		for (int r = 2; r < 320; r++) {
			for (int i = -r; i <= r; i++) {
				int[][] cs = {{from[0] + i, from[1] - r}, {from[0] + i, from[1] + r}, {from[0] - r, from[1] + i}, {from[0] + r, from[1] + i}};
				for (int[] c : cs) {
					if (props.layout().wall(c[0], c[1])) continue;
					Level0Props.Prop[] col = props.column(c[0], c[1]);
					for (int y = 1; y < col.length; y++) {
						if (col[y] != null && col[y].kind() == kind && Level0Loot.table(props.layout(), kind, c[0], y, c[1]) == table && viewpoint(props, new int[] {c[0], c[1], y}) != null)
							return new int[] {c[0], c[1], y};
					}
				}
			}
		}
		return null;
	}

	/** The "Backrooms: Level 0" creative tab lists every Level 0 block. */
	private static void levelTab(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runCommand("gamemode creative @a");
		ctx.waitTicks(5);
		ctx.runOnClient(mc -> {
			try {
				java.lang.reflect.Field f = net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen.class.getDeclaredField("selectedTab");
				f.setAccessible(true);
				f.set(null, BackroomsBlocks.TAB);
			} catch (ReflectiveOperationException e) {
				throw new RuntimeException(e);
			}
		});
		ctx.setScreen(() -> new net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen(Qa.mc().player,
				Qa.mc().player.connection.enabledFeatures(), false));
		ctx.waitTicks(5);
		int shown = ctx.computeOnClient(mc -> (int) ((net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen) mc.gui.screen())
				.getMenu().items.stream().filter(st -> !st.isEmpty()).count());
		Qa.shot(ctx, "props-creative-level0-tab");
		ctx.setScreen(() -> null);
		world.getServer().runCommand("gamemode survival @a");
		if (shown != BackroomsBlocks.ITEMS.size()) throw new AssertionError("Level 0 tab shows " + shown + " of " + BackroomsBlocks.ITEMS.size());
	}

	/** Nearest column with a prop of this kind: {x, z, y}. */
	private static int[] find(Level0Props props, int[] from, Level0Props.Kind kind) {
		for (int r = 2; r < 320; r++) {
			for (int i = -r; i <= r; i++) {
				int[][] cs = {{from[0] + i, from[1] - r}, {from[0] + i, from[1] + r}, {from[0] - r, from[1] + i}, {from[0] + r, from[1] + i}};
				for (int[] c : cs) {
					if (props.layout().wall(c[0], c[1])) continue;
					Level0Props.Prop[] col = props.column(c[0], c[1]);
					for (int y = 1; y < col.length; y++) if (col[y] != null && col[y].kind() == kind) return new int[] {c[0], c[1], y};
				}
			}
		}
		return null;
	}

	/** An empty column 2-4 blocks away with open floor in between, preferring the side the prop faces. */
	private static int[] viewpoint(Level0Props props, int[] at) {
		Level0Props.Prop p = props.column(at[0], at[1])[at[2]];
		List<Level0Props.Dir> order = new ArrayList<>();
		if (p.facing() != Level0Props.Dir.UP && p.facing() != Level0Props.Dir.DOWN) order.add(p.facing());
		for (Level0Props.Dir d : new Level0Props.Dir[] {Level0Props.Dir.SOUTH, Level0Props.Dir.WEST, Level0Props.Dir.NORTH, Level0Props.Dir.EAST}) if (!order.contains(d)) order.add(d);
		for (int dist : new int[] {3, 4, 2}) {
			for (Level0Props.Dir d : order) {
				boolean ok = true;
				for (int k = 1; k <= dist && ok; k++) {
					int x = at[0] + d.dx * k, z = at[1] + d.dz * k;
					ok = !props.layout().wall(x, z) && (k < dist || props.clear(x, z));
					if (ok && k < dist) {
						Level0Props.Prop[] col = props.column(x, z);
						ok = col[2] == null; // low props (a chair) may stand in between: the eye looks over them
					}
				}
				if (ok) return new int[] {at[0] + d.dx * dist, at[1] + d.dz * dist};
			}
		}
		return null;
	}
}
