package com.yeyito.backrooms.client.mixin;

import net.minecraft.client.gui.screens.CreditsAndAttributionScreen;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Where Credits and Attribution returns to, for the restyled screen that replaces it. */
@Mixin(CreditsAndAttributionScreen.class)
public interface CreditsAndAttributionScreenAccessor {
	@Accessor("lastScreen")
	Screen backrooms$lastScreen();
}
