package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.curio.TimeStopFx;
import com.yeyito.backrooms.client.hud.HealthFx;
import com.yeyito.backrooms.client.inventory.CodexTab;
import com.yeyito.backrooms.client.level.ExploredMap;
import com.yeyito.backrooms.client.level.KnownExits;
import com.yeyito.backrooms.client.level.WakingScreen;
import com.yeyito.backrooms.client.moodle.Moodles;
import com.yeyito.backrooms.world.Level1;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Release the previous level synchronously with vanilla's renderers. The networking disconnect event can fire on
 * Netty just before Minecraft.disconnect drops queued client tasks, losing even the map's final save.
 */
@Mixin(Minecraft.class)
public abstract class ClientLevelMixin {
	@Inject(method = "updateLevelInEngines(Lnet/minecraft/client/multiplayer/ClientLevel;Z)V", at = @At("HEAD"))
	private void backrooms$leaveLevel(@Nullable ClientLevel next, boolean stopSounds, CallbackInfo ci) {
		CodexTab.clearModels();
		TimeStopFx.clear();
		if (next != null) return;   // Keep the player's state across dimension changes.
		ExploredMap.close();
		KnownExits.clear();
		WakingScreen.releaseFrame((Minecraft) (Object) this);
		Level1.clearClientSeed();
		HealthFx.clear();
		Moodles.clear();
	}
}
