package com.yeyito.backrooms.client.mixin;

import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.multiplayer.LevelLoadTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LevelLoadingScreen.class)
public interface LevelLoadingScreenAccessor {
	@Accessor("loadTracker")
	LevelLoadTracker backrooms$tracker();

	@Accessor("reason")
	LevelLoadingScreen.Reason backrooms$reason();
}
