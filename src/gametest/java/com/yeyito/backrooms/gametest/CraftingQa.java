package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.client.inventory.PaperDollScreen;
import com.yeyito.backrooms.client.inventory.WorkbenchPanel;
import com.yeyito.backrooms.item.BackroomsItems;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/** Crafting C1 v2 (design/crafting/C1v2-a-hover.png, C1v2-b-search.png): lists, ghost, search, Craft. */
final class CraftingQa {
	private CraftingQa() {}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		WorkbenchPanel.levelOverride = 2;
		world.getServer().runOnServer(server -> {
			ServerPlayer p = server.getPlayerList().getPlayers().get(0);
			var inv = p.getInventory();
			inv.setItem(9, new ItemStack(Items.IRON_NUGGET, 16));
			inv.setItem(10, new ItemStack(Items.TORCH, 4));
			inv.setItem(11, new ItemStack(BackroomsItems.CLOTH_SCRAP, 5));
			inv.setItem(12, new ItemStack(BackroomsItems.DUCT_TAPE, 2));
			inv.setItem(13, new ItemStack(Items.STICK, 6));
			BlockPos pos = p.blockPosition().relative(p.getDirection().getClockWise(), 2);
			p.level().setBlockAndUpdate(pos, Blocks.CRAFTING_TABLE.defaultBlockState());
			p.openMenu(Blocks.CRAFTING_TABLE.defaultBlockState().getMenuProvider(p.level(), pos));
		});
		ctx.waitFor(mc -> mc.gui.screen() instanceof PaperDollScreen s && s.bench() != null, 100);
		List<String> shown = ctx.computeOnClient(mc -> bench(mc).shown());
		List<String> want = List.of("[General]", "Bandage", "Crafting Backpack", "First Aid Kit", "Peg Leg", "Splint", "[Level 2]", "Heat Suit", "Pipe Patch", "Pipe Patch",
				"Pipe Wrench", "Plumber's Tape", "Portable Valve Handle", "Pressure Gauge", "Rag", "Steam Mask", "Valve Key", "Wet Rag");
		if (!shown.equals(want)) throw new AssertionError("workbench list " + shown + ", wanted " + want);

		// hover state: Splint ghosted, the player has put the duct tape in themselves
		ctx.runOnClient(mc -> {
			if (!bench(mc).pin("Splint")) throw new AssertionError("no Splint recipe");
		});
		world.getServer().runOnServer(server -> {
			ServerPlayer p = server.getPlayerList().getPlayers().get(0);
			p.containerMenu.slots.get(5).set(new ItemStack(BackroomsItems.DUCT_TAPE));
			p.getInventory().getItem(12).shrink(1);
			p.containerMenu.broadcastChanges();
		});
		ctx.getInput().setCursorPos(1800, 1000);
		ctx.waitTicks(5);
		Qa.shot(ctx, "craft-1-ghost");

		// search by typing; E must not close the screen while the search bar has focus
		world.getServer().runOnServer(server -> {
			ServerPlayer p = server.getPlayerList().getPlayers().get(0);
			p.containerMenu.slots.get(5).set(ItemStack.EMPTY);
			p.getInventory().add(new ItemStack(BackroomsItems.DUCT_TAPE));
			p.containerMenu.broadcastChanges();
		});
		ctx.runOnClient(mc -> bench(mc).focus());
		// typed characters only reach the game while SDL text input is on (the test's typeChars skips SDL)
		if (!ctx.computeOnClient(mc -> org.lwjgl.sdl.SDLKeyboard.SDL_TextInputActive(mc.getWindow().handle())))
			throw new AssertionError("focusing the search bar didn't turn the game's text input on: real typing never arrives");
		ctx.getInput().typeChars("lan");
		ctx.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_E);
		ctx.waitTicks(3);
		if (!ctx.computeOnClient(mc -> mc.gui.screen() instanceof PaperDollScreen s && s.bench() != null)) throw new AssertionError("typing E closed the workbench");
		List<String> found = ctx.computeOnClient(mc -> bench(mc).shown());
		if (found.isEmpty() || !found.getFirst().equals("Lantern")) throw new AssertionError("search 'lan' found " + found);
		world.getServer().runOnServer(server -> {
			ServerPlayer p = server.getPlayerList().getPlayers().get(0);
			for (int i = 1; i <= 9; i++) p.containerMenu.slots.get(i).set(i == 5 ? new ItemStack(Items.TORCH) : new ItemStack(Items.IRON_NUGGET));
			p.containerMenu.slotsChanged(p.containerMenu.slots.get(1).container);
			p.containerMenu.broadcastChanges();
		});
		ctx.waitTicks(5);
		Qa.shot(ctx, "craft-2-search-ready");

		int before = ctx.computeOnClient(mc -> mc.player.getInventory().countItem(Items.LANTERN));
		ctx.runOnClient(mc -> mc.gameMode.handleInventoryButtonClick(mc.player.containerMenu.containerId, 0));
		ctx.waitTicks(5);
		boolean ok = world.getServer().computeOnServer(server -> {
			ServerPlayer p = server.getPlayerList().getPlayers().get(0);
			boolean gridEmpty = true;
			for (int i = 1; i <= 9; i++) gridEmpty &= !p.containerMenu.slots.get(i).hasItem();
			return gridEmpty && p.getInventory().countItem(Items.LANTERN) == before + 1;
		});
		if (!ok) throw new AssertionError("Craft did not turn the grid into a lantern in the inventory");
		Qa.shot(ctx, "craft-3-crafted");
		WorkbenchPanel.levelOverride = null;
		ctx.runOnClient(mc -> mc.player.closeContainer());
		ctx.waitTicks(2);
	}

	private static WorkbenchPanel bench(net.minecraft.client.Minecraft mc) {
		return ((PaperDollScreen) mc.gui.screen()).bench();
	}
}
