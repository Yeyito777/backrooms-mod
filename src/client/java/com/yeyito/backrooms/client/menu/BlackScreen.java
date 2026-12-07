package com.yeyito.backrooms.client.menu;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Stands in for vanilla's in-between screens (Reading world data, Saving world, the disconnect progress screen): plain
 * black, no words, like the black of entering a level. They only last a moment.
 */
public class BlackScreen extends Screen {
	public BlackScreen(Component title) {
		super(title);
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return false;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		g.fill(0, 0, width, height, 0xFF000000);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
	}
}
