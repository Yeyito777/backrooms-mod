package com.yeyito.backrooms.gametest.server.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.WorldLoader;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.WorldDimensions;
import net.minecraft.world.level.levelgen.WorldOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The headless test server bakes its world from the flat preset with no datapack dimensions, so the Backrooms levels
 * would not exist. Bake it with the mod's dimensions (level_0, level_1, level_2) like a normal world does. Its seed is
 * 0 unless -Dbackrooms.test.seed=N (scripts/test --seed N) picks another.
 */
@Mixin(GameTestServer.class)
public abstract class GameTestServerMixin {
	@WrapOperation(method = "lambda$create$1", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/levelgen/WorldDimensions;bake(Lnet/minecraft/core/Registry;)Lnet/minecraft/world/level/levelgen/WorldDimensions$Complete;"))
	private static WorldDimensions.Complete backrooms$withModDimensions(WorldDimensions dims, Registry<LevelStem> none,
			Operation<WorldDimensions.Complete> original, @Local(argsOnly = true) WorldLoader.DataLoadContext context) {
		return original.call(dims, context.datapackDimensions().lookupOrThrow(Registries.LEVEL_STEM));
	}

	@WrapOperation(method = "lambda$create$1", at = @At(value = "FIELD",
			target = "Lnet/minecraft/gametest/framework/GameTestServer;WORLD_OPTIONS:Lnet/minecraft/world/level/levelgen/WorldOptions;"))
	private static WorldOptions backrooms$seed(Operation<WorldOptions> original) {
		String seed = System.getProperty("backrooms.test.seed");
		if (seed == null || seed.isBlank()) return original.call();
		System.out.println("[headless] seed " + seed);
		return new WorldOptions(Long.parseLong(seed.trim()), false, false);
	}
}
