package com.yeyito.backrooms.client.mixin;

import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(DisconnectedScreen.class)
public interface DisconnectedScreenAccessor {
	@Accessor("parent")
	Screen backrooms$parent();

	@Accessor("details")
	DisconnectionDetails backrooms$details();

	@Accessor("buttonText")
	Component backrooms$buttonText();
}
