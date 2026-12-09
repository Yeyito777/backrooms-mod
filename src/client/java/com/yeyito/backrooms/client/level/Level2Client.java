package com.yeyito.backrooms.client.level;

import com.yeyito.backrooms.block.level2.PressureDoorBlock;
import net.minecraft.client.Minecraft;

/** Level 2 on the client: the boiler room goes on the Level tab's exits once its door or key cage has been in view. */
public final class Level2Client {
	private Level2Client() {}

	public static void init() {
		Level2Haze.init();
		PressureDoorBlock.seenBoiler = pos -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.level == null || mc.player == null || mc.player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(pos)) > 24 * 24) return;
			KnownExits.found(mc.level.dimension().identifier(), "boiler_room", pos.getX(), pos.getZ());
		};
	}
}
