package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.level.WakingScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Entering a level: a living dimension change (not a respawn) plays the waking transition. */
@Mixin(ClientPacketListener.class)
public abstract class LevelEntryMixin {
	@Inject(method = "determineLevelLoadingReason", at = @At("HEAD"))
	private void backrooms$enterLevel(boolean playerDied, ResourceKey<Level> dimension, ResourceKey<Level> oldDimension,
			CallbackInfoReturnable<LevelLoadingScreen.Reason> cir) {
		if (!playerDied && dimension != oldDimension) WakingScreen.begin();
	}
}
