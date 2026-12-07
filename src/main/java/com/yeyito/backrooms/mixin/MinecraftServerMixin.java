package com.yeyito.backrooms.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.yeyito.backrooms.world.Level0;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.progress.LevelLoadListener;
import net.minecraft.world.level.storage.ServerLevelData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A new world starts in Level 0: its spawn goes there instead of the overworld (skipping the overworld spawn search,
 * so the overworld generates nothing until someone goes to it). New players then join in Level 0.
 */
@Mixin(MinecraftServer.class)
public abstract class MinecraftServerMixin {
	@WrapOperation(method = "createLevels", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/MinecraftServer;setInitialSpawn(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/storage/ServerLevelData;ZZLnet/minecraft/server/level/progress/LevelLoadListener;)V"))
	private void backrooms$spawnInLevel0(ServerLevel overworld, ServerLevelData levelData, boolean bonusChest, boolean isDebug,
			LevelLoadListener listener, Operation<Void> original) {
		boolean hasLevel0 = ((MinecraftServer) (Object) this).registryAccess().lookupOrThrow(Registries.LEVEL_STEM).containsKey(Level0.STEM);
		if (isDebug || !hasLevel0) {
			original.call(overworld, levelData, bonusChest, isDebug, listener);
			return;
		}
		levelData.setSpawn(Level0.spawn(overworld.getSeed()));
	}
}
