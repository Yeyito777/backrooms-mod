package com.yeyito.backrooms.player;

import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.world.level.GameType;

/** There is no respawning in here: leaving the death screen ("Spectate") brings you back as a spectator where you fell (PlayerListMixin picks the place). */
public final class NoRespawn {
	private NoRespawn() {}

	public static void init() {
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			if (alive || com.yeyito.backrooms.health.Corpses.reviving(newPlayer.getUUID())) return;
			newPlayer.setGameMode(GameType.SPECTATOR);
		});
	}
}
