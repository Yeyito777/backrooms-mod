package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.client.menu.BackroomsDeathScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Death screen (design/death/death.png): key frames 5, 9, 10, 13 and the end, then Spectate. */
final class DeathQa {
	private DeathQa() {}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		// The server's position: a test just before may have teleported the player, and the client hears of it a tick later.
		Vec3 at = world.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().get(0).position());
		world.getServer().runCommand("damage @p 1000 backrooms:bleed");
		ctx.waitFor(mc -> mc.gui.screen() instanceof BackroomsDeathScreen, 100);
		String cause = ctx.computeOnClient(mc -> ((BackroomsDeathScreen) mc.gui.screen()).cause());
		if (!cause.equals("You bled out.")) throw new AssertionError("cause of death: " + cause);
		ctx.getInput().setCursorPos(1800, 900);
		for (int frame : new int[]{5, 9, 10, 13, 40}) {
			ctx.runOnClient(mc -> ((BackroomsDeathScreen) mc.gui.screen()).skipTo(frame));
			ctx.waitTicks(1);
			ctx.takeScreenshot("death-" + frame);
		}
		// Joining with zero health closes the loading screen without another death packet.
		ctx.runOnClient(mc -> mc.gui.setScreen(null));
		if (!ctx.computeOnClient(mc -> mc.gui.screen() instanceof BackroomsDeathScreen))
			throw new AssertionError("returning while dead should offer Spectate");
		ctx.runOnClient(mc -> ((BackroomsDeathScreen) mc.gui.screen()).skipTo(40));
		ClickQa.spectate(ctx, mc -> ((BackroomsDeathScreen) mc.gui.screen()).menu());
		ctx.waitFor(mc -> mc.gui.screen() == null && mc.player != null && mc.player.isAlive(), 100);
		ctx.waitTicks(10);
		GameType mode = ctx.computeOnClient(mc -> mc.gameMode.getPlayerMode());
		double moved = ctx.computeOnClient(mc -> mc.player.position().distanceTo(at));
		if (mode != GameType.SPECTATOR) throw new AssertionError("after Spectate the game mode is " + mode);
		if (moved > 1.5) throw new AssertionError("spectator moved " + moved + " blocks from where they fell");
		Qa.shot(ctx, "death-spectating");
	}
}
