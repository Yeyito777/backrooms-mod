package com.yeyito.backrooms.client.level;

import com.yeyito.backrooms.world.Level1;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** Level 1 on the client: the server's seed, so client code can read Level1Layout ({@link Level1#layout(net.minecraft.world.level.Level)}). */
public final class Level1Client {
	private Level1Client() {}

	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(Level1.Seed.TYPE, (payload, ctx) -> Level1.clientSeed(payload.seed()));
	}
}
