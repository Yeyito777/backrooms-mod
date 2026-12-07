package com.yeyito.backrooms.player;

import java.util.Set;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.world.level.GameType;

/** There is no respawning in here: leaving the death screen ("Spectate") brings you back as a spectator where you fell. */
public final class NoRespawn {
	private NoRespawn() {}

	public static void init() {
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			if (alive) return;
			newPlayer.setGameMode(GameType.SPECTATOR);
			newPlayer.teleportTo(oldPlayer.level(), oldPlayer.getX(), oldPlayer.getY(), oldPlayer.getZ(), Set.of(), oldPlayer.getYRot(), oldPlayer.getXRot(), true);
		});
	}
}
