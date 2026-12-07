package com.yeyito.backrooms.client.menu;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.CreditsAndAttributionScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.WinScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.CommonLinks;

/**
 * Credits and Attribution in the title screen's style: the dimmed room, and Credits / Attribution / Licenses / Back as
 * the text list at the menu's spot. Extends vanilla's so code looking for it still finds it; none of its buttons are built.
 */
public class BackroomsCreditsScreen extends CreditsAndAttributionScreen {
	private final Screen parent;
	private final ColumnMenu menu;

	public BackroomsCreditsScreen(Screen parent) {
		super(parent);
		this.parent = parent;
		menu = new ColumnMenu(new MenuColumn().width(110)
				.add(MenuItem.action(Component.translatable("credits_and_attribution.button.credits"),
						() -> minecraft.gui.setScreen(new WinScreen(false, () -> minecraft.gui.setScreen(this)))))
				.add(MenuItem.action(Component.translatable("credits_and_attribution.button.attribution"), () -> ConfirmLinkScreen.confirmLinkNow(this, CommonLinks.ATTRIBUTION)))
				.add(MenuItem.action(Component.translatable("credits_and_attribution.button.licenses"), () -> ConfirmLinkScreen.confirmLinkNow(this, CommonLinks.LICENSES)))
				.add(MenuItem.action(CommonComponents.GUI_BACK, this::onClose).gap(7)));
	}

	public ColumnMenu menu() {
		return menu;
	}

	@Override
	protected void init() {
		menu.layout(Math.round(width * 40 / 640f), Math.round(height * 150 / 360f), height - 22);
	}

	@Override
	protected void repositionElements() {
		init();
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		BackroomsTitleScreen.room(g, width, height, 0.55f);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		menu.extract(g, font);
	}

	@Override
	public void mouseMoved(double x, double y) {
		menu.mouseMoved(font, x, y);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		return menu.mouseClicked(font, event, doubleClick);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (menu.keyPressed(event)) return true;
		if (event.isEscape()) {
			onClose();
			return true;
		}
		return false;
	}
}
