package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.client.inventory.PaperDollScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.Direction;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A real dedicated server over the network (not the integrated one): {@code BACKROOMS_QA_SERVER=host:port scripts/qa
 * remote}. Start the server yourself with the built jar and fabric-api in mods/, and op whoever joins (the console's
 * {@code op @a}); the mode waits for that. Joins, wakes in Level 0, walks, opens a chest and a filing cabinet, the
 * Inventory/Health/Level/Codex tabs, then takes the nearest thin wall into Level 1. Not in ALL (needs the server).
 */
final class RemoteQa {
	private RemoteQa() {}

	static void run(ClientGameTestContext ctx) {
		String addr = System.getenv().getOrDefault("BACKROOMS_QA_SERVER", "127.0.0.1:25599");
		ctx.runOnClient(mc -> ConnectScreen.startConnecting(mc.gui.screen(), mc, ServerAddress.parseString(addr),
				new ServerData("Remote", addr, ServerData.Type.OTHER), false, null));
		ctx.waitFor(mc -> mc.player != null && mc.level != null && mc.gui.screen() == null, 1200);
		ctx.waitTicks(60);
		String dim = ctx.computeOnClient(mc -> mc.level.dimension().identifier().toString());
		ClickQa.check(dim.equals("backrooms:level_0"), "remote: wakes in Level 0 (" + dim + ")");
		Qa.shot(ctx, "remote-1-wake");

		ctx.waitFor(mc -> mc.player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER), 1200);

		// a short walk
		Vec3 start = ctx.computeOnClient(mc -> mc.player.position());
		ctx.getInput().holdKeyFor(o -> o.keyUp, 40);
		ctx.getInput().holdKeyFor(o -> o.keyLeft, 20);
		double moved = ctx.computeOnClient(mc -> mc.player.position().distanceTo(start));
		ClickQa.check(moved > 1, "remote: the player walks (" + String.format("%.1f", moved) + " blocks)");

		// containers: a chest and a filing cabinet with Level 0's office loot
		BlockPos at = ctx.computeOnClient(mc -> mc.player.blockPosition());
		cmd(ctx, "fill " + (at.getX() - 1) + " " + at.getY() + " " + (at.getZ() - 1) + " " + (at.getX() + 1) + " " + (at.getY() + 1) + " " + (at.getZ() + 1) + " air");
		BlockPos chest = at.east(), cabinet = at.west();
		cmd(ctx, "setblock " + xyz(chest) + " chest{LootTable:\"backrooms:chests/level_0/supplies\"}");
		cmd(ctx, "setblock " + xyz(cabinet) + " backrooms:filing_cabinet{LootTable:\"backrooms:chests/level_0/office\"}");
		ctx.waitFor(mc -> !mc.level.getBlockState(chest).isAir() && !mc.level.getBlockState(cabinet).isAir(), 100);
		for (BlockPos c : new BlockPos[]{chest, cabinet}) {
			ctx.runOnClient(mc -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(c), Direction.UP, c, false)));
			boolean open = poll(ctx, 100, mc -> mc.gui.screen() instanceof PaperDollScreen s && s.getMenu() != mc.player.inventoryMenu);
			ClickQa.check(open, "remote: " + (c == chest ? "chest" : "filing cabinet") + " opens");
			Qa.shot(ctx, "remote-2-" + (c == chest ? "chest" : "cabinet"));
			ctx.runOnClient(mc -> { if (mc.gui.screen() != null) mc.player.closeContainer(); });
			ctx.waitFor(mc -> mc.gui.screen() == null, 100);
		}

		// the doll's tabs
		ctx.getInput().pressKey(o -> o.keyInventory);
		ctx.waitFor(mc -> mc.gui.screen() instanceof PaperDollScreen, 100);
		for (PaperDollScreen.Tab tab : PaperDollScreen.Tab.values()) {
			ctx.runOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).setTab(tab));
			ctx.waitTicks(10);
			Qa.shot(ctx, "remote-3-" + tab.name().toLowerCase());
		}
		ClickQa.check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof PaperDollScreen), "remote: every doll tab opens");
		ctx.setScreen(() -> null);

		// a level change through the nearest thin wall (the compass knows it)
		cmd(ctx, "give @s backrooms:noclip_compass");
		boolean aimed = poll(ctx, 600, mc -> compass(mc) != null);
		ClickQa.check(aimed, "remote: the noclip compass finds an exit");
		if (aimed) {
			BlockPos wall = ctx.computeOnClient(RemoteQa::compass);
			cmd(ctx, "tp @s " + (wall.getX() + 0.5) + " " + wall.getY() + " " + (wall.getZ() + 0.5));
			ctx.waitTicks(20);
			String block = ctx.computeOnClient(mc -> net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(wall).getBlock()).toString());
			System.out.println("[remote] exit at " + wall.toShortString() + " is " + block);
			if (block.equals("backrooms:locked_door")) {
				// a keycard door: card in hand, use it on the door, step into the doorway
				cmd(ctx, "clear @s");
				cmd(ctx, "give @s backrooms:keycard");
				ctx.waitFor(mc -> mc.player.getMainHandItem().is(com.yeyito.backrooms.item.BackroomsItems.KEYCARD), 100);
				ctx.runOnClient(mc -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
						new BlockHitResult(Vec3.atCenterOf(wall), Direction.UP, wall, false)));
				ctx.waitTicks(10);
				cmd(ctx, "tp @s " + (wall.getX() + 0.5) + " " + wall.getY() + " " + (wall.getZ() + 0.5));
			}
			ctx.getInput().holdKeyFor(o -> o.keyUp, 10);
			boolean down = poll(ctx, 600, mc -> mc.level.dimension().identifier().toString().equals("backrooms:level_1"));
			ClickQa.check(down, "remote: the exit (" + block + ") at " + wall.toShortString() + " takes the player to Level 1");
			ctx.waitFor(mc -> mc.gui.screen() == null, 600);
			ctx.waitTicks(80);
			Qa.shot(ctx, "remote-4-level1");
		}
		ctx.runOnClient(mc -> mc.disconnectWithProgressScreen());
		ctx.waitFor(mc -> mc.level == null, 600);
		ctx.setScreen(com.yeyito.backrooms.client.menu.BackroomsTitleScreen::new);
		ctx.waitTicks(5);
	}

	private static BlockPos compass(Minecraft mc) {
		for (var hand : InteractionHand.values()) {
			var t = mc.player.getItemInHand(hand).get(DataComponents.LODESTONE_TRACKER);
			if (t != null && t.target().isPresent()) return t.target().get().pos();
		}
		var inv = mc.player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			var t = inv.getItem(i).get(DataComponents.LODESTONE_TRACKER);
			if (t != null && t.target().isPresent()) return t.target().get().pos();
		}
		return null;
	}

	private static void cmd(ClientGameTestContext ctx, String c) {
		ctx.runOnClient(mc -> mc.player.connection.sendCommand(c));
		ctx.waitTicks(5);
	}

	private static String xyz(BlockPos p) {
		return p.getX() + " " + p.getY() + " " + p.getZ();
	}

	private static boolean poll(ClientGameTestContext ctx, int ticks, java.util.function.Predicate<Minecraft> cond) {
		for (int i = 0; i < ticks; i++) {
			if (ctx.computeOnClient(cond::test)) return true;
			ctx.waitTick();
		}
		return false;
	}
}
