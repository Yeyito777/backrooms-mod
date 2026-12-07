package com.yeyito.backrooms.client.menu;

import com.mojang.blaze3d.Blaze3D;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import static com.yeyito.backrooms.client.menu.MenuStyle.*;

/**
 * "Failed to connect" / kicked, in the title screen's style: black, the heading and the reason as plain text at the
 * menu's spot, then the way back as a one-item text list. Replaces vanilla's DisconnectedScreen.
 */
public class BackroomsDisconnectedScreen extends Screen {
	private final DisconnectionDetails details;
	private final ColumnMenu menu;
	private java.util.List<FormattedCharSequence> lines = java.util.List.of();

	public BackroomsDisconnectedScreen(Screen parent, Component title, DisconnectionDetails details, Component buttonText) {
		super(title);
		this.details = details;
		MenuColumn col = new MenuColumn().width(160);
		details.bugReportLink().ifPresent(link -> col.add(MenuItem.action(Component.translatable("gui.report_to_server"),
				() -> ConfirmLinkScreen.confirmLinkNow(this, link, false))));
		details.report().ifPresent(report -> col.add(MenuItem.action(Component.translatable("gui.open_report_dir"),
				() -> Blaze3D.openPath(report.getParent()))));
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		if (mc.allowsMultiplayer()) col.add(MenuItem.action(buttonText, () -> mc.gui.setScreen(parent)));
		else col.add(MenuItem.action(Component.translatable("gui.toTitle"), () -> mc.gui.setScreen(new TitleScreen())));
		menu = new ColumnMenu(col);
	}

	public ColumnMenu menu() {
		return menu;
	}

	public Component reason() {
		return details.reason();
	}

	@Override
	protected void init() {
		int x = Math.round(width * 40 / 640f);
		lines = font.split(details.reason(), Math.min(320, width - x - 20));
		int top = Math.round(height * 150 / 360f);
		menu.layout(x, top + 18 + lines.size() * 11 + 14, height - 22);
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
		int x = Math.round(width * 40 / 640f), y = Math.round(height * 150 / 360f);
		g.text(font, title, x, y, LIT, true);
		y += 18;
		for (FormattedCharSequence line : lines) {
			g.text(font, line, x, y, GRAY, true);
			y += 11;
		}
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
		return menu.keyPressed(event);
	}
}
