package com.yeyito.backrooms.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import com.yeyito.backrooms.block.level0.Level0Storage;
import com.yeyito.backrooms.block.level0.Level0Workshop;
import com.yeyito.backrooms.block.level0.StorageBlockEntity;
import com.yeyito.backrooms.client.inventory.PaperDollScreen;
import com.yeyito.backrooms.client.inventory.WorkbenchPanel;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level0Layout;
import com.yeyito.backrooms.world.Level0Props;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * BACKROOMS_QA=crafting0: Level 0 crafting in the running game. The starter workbench stands where Level0Props says,
 * 40-80 blocks from the spawn; right-clicking it opens the workbench screen with the Level 0 list, which stays open;
 * its toolbox holds workshop loot; it breaks by hand (slowly; a crowbar is faster), drops itself, places again and
 * opens again; every Level 0 recipe crafts through the Craft button.
 */
final class Level0CraftingQa {
	private Level0CraftingQa() {}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		TestServerContext server = world.getServer();
		long seed = server.computeOnServer(s -> s.overworld().getSeed());
		Level0Props props = new Level0Props(new Level0Layout(seed));
		int[] spawn = Level0.spawnColumn(seed);
		server.runCommand("gamerule spawn_mobs false");
		server.runCommand("gamemode survival @a");
		try {
			section("starter", () -> starter(ctx, world, props, spawn));
			section("recipes", () -> recipes(ctx, world));
			items(ctx, world, props, spawn);
		} finally {
			WorkbenchPanel.levelOverride = null;
		}
	}

	private static void section(String name, Runnable body) {
		try {
			body.run();
		} catch (Throwable t) {
			ClickQa.check(false, "crafting0: " + name + " threw " + t);
			t.printStackTrace();
		}
	}

	static ServerPlayer player(MinecraftServer s) {
		return s.getPlayerList().getPlayers().get(0);
	}

	private static Function<Minecraft, WorkbenchPanel> bench() {
		return mc -> mc.gui.screen() instanceof PaperDollScreen s ? s.bench() : null;
	}

	private static void click(ClientGameTestContext ctx, int[] gui) {
		double s = ctx.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
		ctx.getInput().setCursorPos(gui[0] * s, gui[1] * s);
		ctx.waitTicks(2);
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(3);
	}

	private static void starter(ClientGameTestContext ctx, TestSingleplayerContext world, Level0Props props, int[] spawn) {
		TestServerContext server = world.getServer();
		int[] st = props.starter();
		ClickQa.check(st != null, "crafting0: the layout has a starter workbench");
		double dist = Math.hypot(st[0] - spawn[0], st[1] - spawn[1]);
		ClickQa.check(dist >= 40 && dist <= 80, "crafting0: the starter workbench is " + Math.round(dist) + " blocks from the spawn (40-80)");
		Level0Props.Dir f = Level0Props.Dir.values()[st[2]];   // HORIZONTAL is the first four
		// stand two blocks in front of it, looking at it
		float yaw = switch (f) { case SOUTH -> 180; case WEST -> 270; case NORTH -> 0; default -> 90; };
		Level0Qa.tp(ctx, world, st[0] + 0.5 + f.dx * 2, st[1] + 0.5 + f.dz * 2, yaw, 35);
		int fy = props.layout().floorY(st[0], st[1]);
		BlockPos pos = new BlockPos(st[0], fy + 1, st[1]);
		boolean[] gen = server.computeOnServer(s -> {
			var level = player(s).level();
			BlockEntity box = level.getBlockEntity(pos.above());
			return new boolean[] {level.getBlockState(pos).is(Level0Workshop.WORKBENCH), level.getBlockState(pos.above()).is(Level0Workshop.TOOLBOX),
					box instanceof StorageBlockEntity sb && sb.getLootTable() != null};
		});
		ClickQa.check(gen[0], "crafting0: a workbench stands in the world at the starter spot " + pos.toShortString());
		ClickQa.check(gen[1] && gen[2], "crafting0: a toolbox with workshop loot stands on it");
		ctx.waitTicks(20);
		Qa.shot(ctx, "crafting0-1-starter");

		// open it like a player: right click
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		ctx.waitFor(mc -> bench().apply(mc) != null, 100);
		ctx.waitTicks(25);   // vanilla's stillValid would have closed it by now
		WorkbenchPanel.levelOverride = null;
		List<String> shown = ctx.computeOnClient(mc -> bench().apply(mc) == null ? List.<String>of() : bench().apply(mc).shown());
		ClickQa.check(!shown.isEmpty(), "crafting0: right-clicking the generated workbench opens the workbench screen, still open after 25 ticks");
		ClickQa.check(shown.contains("[Level 0]") && shown.contains("Workbench"), "crafting0: the list shows Level 0's recipes " + shown);
		ctx.runOnClient(mc -> { if (!bench().apply(mc).pin("Workbench")) throw new AssertionError("no Workbench recipe"); });
		ctx.getInput().setCursorPos(1800, 1000);
		ctx.waitTicks(5);
		Qa.shot(ctx, "crafting0-2-screen");
		ctx.runOnClient(mc -> mc.player.closeContainer());
		ctx.waitTicks(3);

		// the toolbox opens and holds something
		int items = server.computeOnServer(s -> {
			ServerPlayer p = player(s);
			if (!(p.level().getBlockEntity(pos.above()) instanceof StorageBlockEntity sb)) return -1;
			sb.unpackLootTable(p);
			int n = 0;
			for (int i = 0; i < sb.getContainerSize(); i++) n += sb.getItem(i).isEmpty() ? 0 : 1;
			return n;
		});
		ClickQa.check(items > 0, "crafting0: the toolbox holds " + items + " stacks");

		// break by hand, slow; a crowbar is faster
		float[] speed = server.computeOnServer(s -> {
			ServerPlayer p = player(s);
			var level = p.level();
			p.getInventory().setSelectedSlot(0);
			p.getInventory().setItem(0, ItemStack.EMPTY);
			float hand = level.getBlockState(pos).getDestroyProgress(p, level, pos);
			p.getInventory().setItem(0, new ItemStack(BackroomsItems.CROWBAR));
			float bar = level.getBlockState(pos).getDestroyProgress(p, level, pos);
			p.getInventory().setItem(0, ItemStack.EMPTY);
			level.removeBlock(pos.above(), false);   // the toolbox off the top first
			return new float[] {hand, bar};
		});
		float handS = 1 / speed[0] / 20, barS = 1 / speed[1] / 20;
		ClickQa.check(handS > 2 && handS < 8, "crafting0: by hand the workbench takes " + String.format("%.1f", handS) + " s to break (2-8)");
		ClickQa.check(barS < handS / 3, "crafting0: a crowbar breaks it in " + String.format("%.1f", barS) + " s");
		ctx.waitTicks(5);
		ctx.getInput().holdMouseFor(InputConstants.MOUSE_BUTTON_LEFT, (int) (handS * 20) + 30);
		ctx.waitTicks(10);
		boolean broke = server.computeOnServer(s -> player(s).level().getBlockState(pos).isAir());
		ClickQa.check(broke, "crafting0: holding attack breaks the workbench by hand");
		// walk over the drop, then back to where we stood
		Level0Qa.tp(ctx, world, st[0] + 0.5, st[1] + 0.5, yaw, 35);
		ctx.waitTicks(20);
		Level0Qa.tp(ctx, world, st[0] + 0.5 + f.dx * 2, st[1] + 0.5 + f.dz * 2, yaw, 35);
		boolean got = server.computeOnServer(s -> player(s).getInventory().countItem(Level0Workshop.WORKBENCH.asItem()) == 1);
		ClickQa.check(got, "crafting0: it drops itself and the player picks it up");
		if (!got) return;

		// place it again (on the floor in front of the player) and open it
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			int slot = p.getInventory().findSlotMatchingItem(new ItemStack(Level0Workshop.WORKBENCH));
			ItemStack bench = p.getInventory().getItem(slot).copy();
			p.getInventory().setItem(slot, ItemStack.EMPTY);
			p.getInventory().setItem(0, bench);
			p.getInventory().setSelectedSlot(0);
		});
		ctx.waitTicks(5);
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		ctx.waitTicks(10);
		boolean placed = server.computeOnServer(s -> player(s).level().getBlockState(pos).is(Level0Workshop.WORKBENCH));
		ClickQa.check(placed, "crafting0: the carried workbench places again");
		Qa.shot(ctx, "crafting0-3-placed");
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		ctx.waitFor(mc -> bench().apply(mc) != null, 60);
		ctx.waitTicks(25);
		ClickQa.check(ctx.computeOnClient(mc -> bench().apply(mc) != null), "crafting0: the placed workbench opens the workbench screen");
		ctx.runOnClient(mc -> mc.player.closeContainer());
		ctx.waitTicks(3);
	}

	/** Every backrooms:level_0/ recipe: its ingredients into the grid, the Craft button, the result in the inventory. */
	private static void recipes(ClientGameTestContext ctx, TestSingleplayerContext world) {
		TestServerContext server = world.getServer();
		List<String> ids = server.computeOnServer(s -> {
			List<String> out = new ArrayList<>();
			for (RecipeHolder<?> h : s.getRecipeManager().getRecipes()) {
				Identifier id = h.id().identifier();
				if (id.getNamespace().equals("backrooms") && id.getPath().startsWith("level_0/")) out.add(id.getPath());
			}
			out.sort(null);
			return out;
		});
		ClickQa.check(ids.size() >= 9, "crafting0: Level 0 has " + ids.size() + " recipes");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			BlockPos at = p.blockPosition().relative(p.getDirection(), 1);
			if (!p.level().getBlockState(at).is(Level0Workshop.WORKBENCH)) p.level().setBlockAndUpdate(at, Level0Workshop.WORKBENCH.defaultBlockState());
			p.openMenu(Level0Workshop.WORKBENCH.defaultBlockState().getMenuProvider(p.level(), at));
		});
		ctx.waitFor(mc -> bench().apply(mc) != null, 100);
		for (String id : ids) {
			String result = server.computeOnServer(s -> fill(s, id));
			if (result == null) {
				ClickQa.check(false, "crafting0: recipe " + id + " could not be laid out");
				continue;
			}
			ctx.waitTicks(4);
			int before = server.computeOnServer(s -> count(player(s), result));
			click(ctx, ctx.computeOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).toScreen(bench().apply(mc).craftCenter())));
			ctx.waitTicks(3);
			int after = server.computeOnServer(s -> count(player(s), result));
			ClickQa.check(after > before, "crafting0: Craft makes " + result + " from " + id + " (" + before + " -> " + after + ")");
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				for (int i = 1; i <= 9; i++) p.containerMenu.slots.get(i).set(ItemStack.EMPTY);
				p.containerMenu.broadcastChanges();
			});
		}
		ctx.runOnClient(mc -> mc.player.closeContainer());
		ctx.waitTicks(3);
	}

	private static int count(ServerPlayer p, String item) {
		Item it = BuiltInRegistries.ITEM.getValue(Identifier.parse(item));
		return p.getInventory().countItem(it);
	}

	/** Lays the recipe's first choice of each ingredient into the open workbench grid; returns the result's item id. */
	private static String fill(MinecraftServer s, String path) {
		ServerPlayer p = player(s);
		var holder = s.getRecipeManager().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE,
				Identifier.fromNamespaceAndPath("backrooms", path)));
		if (holder.isEmpty()) return null;
		Object r = holder.get().value();
		Ingredient[] grid = new Ingredient[9];
		ItemStack out;
		if (r instanceof ShapedRecipe sr) {
			int w = sr.getWidth(), h = sr.getHeight();
			List<Optional<Ingredient>> ings = sr.getIngredients();
			for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) grid[y * 3 + x] = ings.get(y * w + x).orElse(null);
		} else if (r instanceof ShapelessRecipe sl) {
			List<Ingredient> ings = sl.placementInfo().ingredients();
			for (int i = 0; i < ings.size(); i++) grid[i] = ings.get(i);
		} else return null;
		for (int i = 0; i < 9; i++) {
			ItemStack st = grid[i] == null ? ItemStack.EMPTY : new ItemStack(grid[i].items().findFirst().orElseThrow());
			p.containerMenu.slots.get(i + 1).set(st);
		}
		p.containerMenu.slotsChanged(p.containerMenu.slots.get(1).container);
		p.containerMenu.broadcastChanges();
		ItemStack res = p.containerMenu.slots.get(0).getItem();
		return res.isEmpty() ? null : BuiltInRegistries.ITEM.getKey(res.getItem()).toString();
	}
	// ---- the things made at the bench ----

	static void items(ClientGameTestContext ctx, TestSingleplayerContext world, Level0Props props, int[] spawn) {
		section("weapons", () -> weapons(ctx, world, spawn));
		section("filter", () -> filter(ctx, world));
		section("chalk", () -> chalk(ctx, world, props, spawn));
		section("alarm", () -> alarm(ctx, world, spawn));
		section("bedroll", () -> bedroll(ctx, world, spawn));
		section("vest", () -> vest(ctx, world));
		world.getServer().runCommand("difficulty peaceful");
		world.getServer().runOnServer(s -> { if (com.yeyito.backrooms.sleep.Sleep.asleep(player(s))) com.yeyito.backrooms.sleep.Sleep.wake(player(s), false); });
	}

	private static void weapons(ClientGameTestContext ctx, TestSingleplayerContext world, int[] spawn) {
		TestServerContext server = world.getServer();
		Level0Qa.tp(ctx, world, spawn[0] + 0.5, spawn[1] + 0.5, 0, 0);
		server.runCommand("difficulty normal");
		int id = server.computeOnServer(s -> {
			ServerPlayer p = player(s);
			// a plain zombie: the Tenant can't be pushed while it is watched, which would hide the knockback
			var t = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(p.level(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			t.setNoAi(true);
			t.setPos(p.getX(), p.getY(), p.getZ() + 1.5);
			p.level().addFreshEntity(t);
			return t.getId();
		});
		java.util.Map<String, float[]> got = new java.util.LinkedHashMap<>();
		for (Item weapon : new Item[] {BackroomsItems.CROWBAR, com.yeyito.backrooms.item.Makeshift.PIPE_CLUB, com.yeyito.backrooms.item.Makeshift.SHIV}) {
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				p.getInventory().setItem(p.getInventory().getSelectedSlot(), new ItemStack(weapon));
			});
			ctx.waitTicks(40);   // a full swing
			float[] r = server.computeOnServer(s -> {
				ServerPlayer p = player(s);
				var t = (net.minecraft.world.entity.LivingEntity) p.level().getEntity(id);
				t.setHealth(t.getMaxHealth());
				t.setDeltaMovement(0, 0, 0);
				t.setInvulnerableTime(0);
				float before = t.getHealth();
				p.attack(t);
				return new float[] {before - t.getHealth(), (float) p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED),
						(float) t.getDeltaMovement().horizontalDistance()};
			});
			got.put(BuiltInRegistries.ITEM.getKey(weapon).getPath(), r);
		}
		float[] bar = got.get("crowbar"), club = got.get("pipe_club"), shiv = got.get("shiv");
		ClickQa.check(club[0] > bar[0] + 2, "crafting0: a pipe club hits a zombie for " + club[0] + " (crowbar " + bar[0] + ")");
		ClickQa.check(club[2] > bar[2], "crafting0: the pipe club knocks it back further (" + club[2] + " vs " + bar[2] + ")");
		ClickQa.check(shiv[0] * shiv[1] > bar[0] * bar[1] * 1.3f, "crafting0: a shiv out-damages the crowbar over time (" + shiv[0] + " x " + shiv[1] + "/s vs "
				+ bar[0] + " x " + bar[1] + "/s)");
		String kind = server.computeOnServer(s -> {
			ServerPlayer p = player(s);
			try {
				var m = com.yeyito.backrooms.health.Damage.class.getDeclaredMethod("kind", ServerPlayer.class, net.minecraft.world.damagesource.DamageSource.class);
				m.setAccessible(true);
				return String.valueOf(m.invoke(null, p, p.level().damageSources().playerAttack(p)));
			} catch (ReflectiveOperationException e) {
				return e.toString();
			}
		});
		ClickQa.check("PIERCE".equals(kind), "crafting0: a shiv's stab on a person is a piercing wound (" + kind + ")");
		server.runOnServer(s -> {
			player(s).level().getEntity(id).discard();
			player(s).getInventory().setItem(player(s).getInventory().getSelectedSlot(), ItemStack.EMPTY);
		});
	}

	/** Opens a workbench placed in front of the player and waits for the screen; returns where it stands. */
	private static BlockPos openBench(ClientGameTestContext ctx, TestServerContext server) {
		BlockPos at = server.computeOnServer(s -> {
			ServerPlayer p = player(s);
			BlockPos pos = p.blockPosition().relative(p.getDirection(), 1);
			if (!p.level().getBlockState(pos).is(Level0Workshop.WORKBENCH)) p.level().setBlockAndUpdate(pos, Level0Workshop.WORKBENCH.defaultBlockState());
			p.openMenu(Level0Workshop.WORKBENCH.defaultBlockState().getMenuProvider(p.level(), pos));
			return pos;
		});
		ctx.waitFor(mc -> bench().apply(mc) != null, 100);
		ctx.waitTicks(3);
		return at;
	}

	private static void craft(ClientGameTestContext ctx) {
		click(ctx, ctx.computeOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).toScreen(bench().apply(mc).craftCenter())));
		ctx.waitTicks(3);
	}

	private static void filter(ClientGameTestContext ctx, TestSingleplayerContext world) {
		TestServerContext server = world.getServer();
		BlockPos benchAt = openBench(ctx, server);
		Item filterItem = com.yeyito.backrooms.item.Makeshift.WATER_FILTER;
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.containerMenu.slots.get(1).set(new ItemStack(BackroomsItems.DIRTY_WATER));
			p.containerMenu.slots.get(2).set(new ItemStack(filterItem));
			p.containerMenu.slotsChanged(p.containerMenu.slots.get(1).container);
			p.containerMenu.broadcastChanges();
		});
		ctx.waitTicks(4);
		int clean0 = server.computeOnServer(s -> player(s).getInventory().countItem(BackroomsItems.BOTTLED_WATER));
		craft(ctx);
		int[] r = server.computeOnServer(s -> {
			ServerPlayer p = player(s);
			ItemStack f = p.containerMenu.slots.get(2).getItem();
			return new int[] {p.getInventory().countItem(BackroomsItems.BOTTLED_WATER), f.is(filterItem) ? f.getDamageValue() : -1};
		});
		ClickQa.check(r[0] == clean0 + 1, "crafting0: dirty water through the filter comes out as bottled water");
		ClickQa.check(r[1] == 1, "crafting0: the filter stays in the grid one use more worn (damage " + r[1] + ")");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ItemStack worn = new ItemStack(filterItem);
			worn.setDamageValue(worn.getMaxDamage() - 1);
			p.containerMenu.slots.get(1).set(new ItemStack(BackroomsItems.DIRTY_WATER));
			p.containerMenu.slots.get(2).set(worn);
			p.containerMenu.slotsChanged(p.containerMenu.slots.get(1).container);
			p.containerMenu.broadcastChanges();
		});
		ctx.waitTicks(4);
		craft(ctx);
		boolean bottle = server.computeOnServer(s -> player(s).containerMenu.slots.get(2).getItem().is(BackroomsItems.EMPTY_BOTTLE));
		ClickQa.check(bottle, "crafting0: its last use leaves the empty bottle");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			for (int i = 1; i <= 9; i++) p.containerMenu.slots.get(i).set(ItemStack.EMPTY);
		});
		ctx.runOnClient(mc -> mc.player.closeContainer());
		ctx.waitTicks(3);
		server.runOnServer(s -> player(s).level().removeBlock(benchAt, false));
	}

	/** A spot two blocks in front of a straight wall near the spawn: {x, z, facing index (towards the wall)}. */
	private static int[] wallSpot(Level0Props props, int[] spawn) {
		var l = props.layout();
		for (int r = 2; r < 40; r++) for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
			if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
			int x = spawn[0] + dx, z = spawn[1] + dz;
			if (l.wall(x, z) || l.floorY(x, z) != l.floorY(spawn[0], spawn[1]) || !props.clear(x, z)) continue;
			for (int i = 0; i < 4; i++) {
				Level0Props.Dir d = Level0Props.Dir.values()[i];
				int wx = x + 2 * d.dx, wz = z + 2 * d.dz;
				if (l.wall(wx, wz) && l.wall(wx + d.dz, wz + d.dx) && l.wall(wx - d.dz, wz - d.dx) && !l.wall(x + d.dx, z + d.dz)
						&& props.clear(x + d.dx, z + d.dz) && l.window(wx, wz) == null) return new int[] {x, z, i};
			}
		}
		return null;
	}

	private static void chalk(ClientGameTestContext ctx, TestSingleplayerContext world, Level0Props props, int[] spawn) {
		TestServerContext server = world.getServer();
		int[] spot = wallSpot(props, spawn);
		ClickQa.check(spot != null, "crafting0: found a wall to draw on");
		Level0Props.Dir d = Level0Props.Dir.values()[spot[2]];
		float yaw = switch (d) { case SOUTH -> 0; case WEST -> 90; case NORTH -> 180; default -> 270; };
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.getInventory().setItem(p.getInventory().getSelectedSlot(), new ItemStack(com.yeyito.backrooms.item.Makeshift.CHALK));
		});
		Level0Qa.tp(ctx, world, spot[0] + 0.5, spot[1] + 0.5, yaw, 10);
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		ctx.waitTicks(5);
		Level0Qa.tp(ctx, world, spot[0] + 0.5, spot[1] + 0.5, yaw + 50, 10);
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		ctx.waitTicks(5);
		Level0Qa.tp(ctx, world, spot[0] + 0.5, spot[1] + 0.5, yaw - 50, 10);
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		ctx.waitTicks(5);
		java.util.List<String> marks = server.computeOnServer(s -> {
			java.util.List<String> out = new ArrayList<>();
			var level = player(s).level();
			int y0 = props.layout().floorY(spot[0], spot[1]) + 1;
			for (int k = -4; k <= 4; k++) for (int y = y0; y < y0 + 3; y++) {
				BlockPos at = new BlockPos(spot[0] + d.dx + k * d.dz, y, spot[1] + d.dz + k * d.dx);
				var st = level.getBlockState(at);
				if (st.is(Level0Workshop.CHALK_MARK)) out.add(st.getValue(com.yeyito.backrooms.block.level0.ChalkMarkBlock.MARK).name());
			}
			return out;
		});
		ClickQa.check(marks.size() == 3 && marks.contains("UP") && marks.contains("LEFT") && marks.contains("RIGHT"),
				"crafting0: chalk draws an arrow up looking at the wall, left and right looking along it " + marks);
		int dmg = server.computeOnServer(s -> player(s).getMainHandItem().getDamageValue());
		ClickQa.check(dmg == 3, "crafting0: each mark uses the chalk once (" + dmg + ")");
		Level0Qa.tp(ctx, world, spot[0] + 0.5 - d.dx * 1.5, spot[1] + 0.5 - d.dz * 1.5, yaw, 10);
		ctx.waitTicks(10);
		Qa.shot(ctx, "crafting0-4-chalk");
		server.runOnServer(s -> player(s).getInventory().setItem(player(s).getInventory().getSelectedSlot(), ItemStack.EMPTY));
	}

	private static void alarm(ClientGameTestContext ctx, TestSingleplayerContext world, int[] spawn) {
		TestServerContext server = world.getServer();
		server.runCommand("difficulty normal");
		Level0Qa.tp(ctx, world, spawn[0] + 0.5, spawn[1] + 0.5, 0, 30);
		BlockPos at = server.computeOnServer(s -> {
			ServerPlayer p = player(s);
			BlockPos pos = p.blockPosition().south(2);
			p.level().setBlockAndUpdate(pos, Level0Workshop.CAN_ALARM.defaultBlockState()
					.setValue(com.yeyito.backrooms.block.level0.CanAlarmBlock.FACING, Direction.SOUTH));
			com.yeyito.backrooms.sleep.Sleep.start(p, null, true);
			return pos;
		});
		ctx.waitTicks(10);
		ClickQa.check(server.computeOnServer(s -> com.yeyito.backrooms.sleep.Sleep.asleep(player(s))), "crafting0: the player is asleep before the alarm");
		int id = server.computeOnServer(s -> {
			var sop = com.yeyito.backrooms.entity.BackroomsEntities.SOP.create(player(s).level(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			sop.setNoAi(true);
			sop.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
			player(s).level().addFreshEntity(sop);
			return sop.getId();
		});
		ctx.waitTicks(5);
		boolean[] r = server.computeOnServer(s -> {
			ServerPlayer p = player(s);
			var st = p.level().getBlockState(at);
			return new boolean[] {st.is(Level0Workshop.CAN_ALARM) && st.getValue(com.yeyito.backrooms.block.level0.CanAlarmBlock.RATTLING),
					!com.yeyito.backrooms.sleep.Sleep.asleep(p), com.yeyito.backrooms.sleep.Sleep.rest(p).jolted};
		});
		ClickQa.check(r[0], "crafting0: a creature walking into the can alarm sets it rattling");
		ClickQa.check(r[1] && r[2], "crafting0: the rattle jolts the sleeping player awake");
		Qa.shot(ctx, "crafting0-5-alarm");
		server.runOnServer(s -> player(s).level().getEntity(id).discard());   // it walks on; the cans go quiet
		ctx.waitTicks(40);
		ClickQa.check(server.computeOnServer(s -> !player(s).level().getBlockState(at).getValue(com.yeyito.backrooms.block.level0.CanAlarmBlock.RATTLING)),
				"crafting0: the cans settle after a moment");
		server.runOnServer(s -> {
			player(s).level().removeBlock(at, false);
			if (com.yeyito.backrooms.sleep.Sleep.asleep(player(s))) com.yeyito.backrooms.sleep.Sleep.wake(player(s), false);
		});
		ctx.waitTicks(5);
	}

	private static void bedroll(ClientGameTestContext ctx, TestSingleplayerContext world, int[] spawn) {
		TestServerContext server = world.getServer();
		Level0Qa.tp(ctx, world, spawn[0] + 0.5, spawn[1] + 0.5, 0, 40);
		BlockPos at = server.computeOnServer(s -> {
			ServerPlayer p = player(s);
			BlockPos pos = p.blockPosition().south(2);
			p.level().setBlockAndUpdate(pos, Level0Workshop.BEDROLL.defaultBlockState());
			com.yeyito.backrooms.sleep.Sleep.rest(p).fatigue = 0.5f;
			return pos;
		});
		ctx.waitTicks(5);
		float[] q = server.computeOnServer(s -> {
			ServerPlayer p = player(s);
			float carpet = com.yeyito.backrooms.sleep.SleepQuality.of(p, null).factors().get(0).value();
			com.yeyito.backrooms.sleep.Sleep.start(p, at, false);
			var rep = com.yeyito.backrooms.sleep.SleepQuality.of(p, null);
			return new float[] {carpet, rep.factors().get(0).value(), com.yeyito.backrooms.sleep.Sleep.asleep(p) ? 1 : 0,
					(float) p.position().distanceTo(net.minecraft.world.phys.Vec3.atBottomCenterOf(at))};
		});
		ClickQa.check(q[2] == 1 && q[3] < 0.5f, "crafting0: sleeping by the bedroll lies down on it (" + q[3] + " blocks off)");
		ClickQa.check(q[1] > q[0], "crafting0: the bedroll beats the carpet for sleep (" + q[1] + " vs " + q[0] + ")");
		server.runOnServer(s -> {
			com.yeyito.backrooms.sleep.Sleep.wake(player(s), false);
			player(s).level().removeBlock(at, false);
		});
		ctx.waitTicks(5);
	}

	private static void vest(ClientGameTestContext ctx, TestSingleplayerContext world) {
		TestServerContext server = world.getServer();
		server.runOnServer(s -> player(s).setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(com.yeyito.backrooms.item.Makeshift.PADDED_VEST)));
		ctx.waitTicks(3);
		int armour = server.computeOnServer(s -> player(s).getArmorValue());
		ClickQa.check(armour == 3, "crafting0: the padded vest worn gives armour 3 (" + armour + ")");
		ctx.setScreen(() -> new net.minecraft.client.gui.screens.inventory.InventoryScreen(Qa.mc().player));
		ctx.waitTicks(10);
		Qa.shot(ctx, "crafting0-6-vest");
		ctx.setScreen(() -> null);
		server.runOnServer(s -> player(s).setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, ItemStack.EMPTY));
	}
}
