package com.yeyito.backrooms.client.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import com.yeyito.backrooms.client.menu.ColumnMenu;
import com.yeyito.backrooms.client.menu.MenuColumn;
import com.yeyito.backrooms.client.menu.MenuItem;
import com.yeyito.backrooms.client.menu.MenuStyle;
import com.yeyito.backrooms.client.menu.StyledConnect;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Connecting to a server, in the mod's style. The screen has to stay vanilla's (the connection runs on it), so it is
 * restyled in place: black, and only if connecting takes longer than a second the status and Cancel fade in at the
 * menu's spot, as plain text. Vanilla's Cancel button is kept hidden and pressed by our Cancel.
 */
@Mixin(ConnectScreen.class)
public abstract class ConnectScreenMixin extends Screen implements StyledConnect {
	@Unique private static final long QUIET_MS = 1000, FADE_MS = 400;

	@Shadow private Component status;

	@Unique private @Nullable Button backrooms$cancel;
	@Unique private @Nullable ColumnMenu backrooms$menu;
	@Unique private long backrooms$opened = -1;

	protected ConnectScreenMixin(Component title) {
		super(title);
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void backrooms$init(CallbackInfo ci) {
		for (var child : children()) {
			if (child instanceof Button b) {
				b.visible = false;
				backrooms$cancel = b;
			}
		}
		if (backrooms$opened < 0) backrooms$opened = Util.getMillis();
		backrooms$menu = new ColumnMenu(new MenuColumn().add(MenuItem.action(CommonComponents.GUI_CANCEL, this::backrooms$doCancel)));
		backrooms$menu.layout(Math.round(width * 40 / 640f), Math.round(height * 150 / 360f) + 18, height - 22);
	}

	@Override
	public @Nullable ColumnMenu backrooms$connectMenu() {
		return backrooms$menu;
	}

	@Unique
	private void backrooms$doCancel() {
		if (backrooms$cancel != null) backrooms$cancel.onPress(new KeyEvent(InputConstants.KEY_RETURN, 0, 0));
	}

	@Unique
	private float backrooms$shown() {
		if (backrooms$opened < 0) return 0;
		return Math.max(0, Math.min(1, (Util.getMillis() - backrooms$opened - QUIET_MS) / (float) FADE_MS));
	}

	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void backrooms$draw(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
		ci.cancel();
		g.fill(0, 0, width, height, 0xFF000000);
		float shown = backrooms$shown();
		if (shown <= 0 || backrooms$menu == null) return;
		int alpha = Math.round(shown * 255) << 24;
		g.text(font, status, Math.round(width * 40 / 640f), Math.round(height * 150 / 360f), alpha | MenuStyle.GRAY & 0xFFFFFF, true);
		backrooms$menu.alpha = shown;
		backrooms$menu.extract(g, font);
	}

	@Override
	public void mouseMoved(double x, double y) {
		if (backrooms$menu != null && backrooms$shown() > 0) backrooms$menu.mouseMoved(font, x, y);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		return backrooms$menu != null && backrooms$shown() > 0 && backrooms$menu.mouseClicked(font, event, doubleClick);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.isEscape()) {
			backrooms$doCancel();
			return true;
		}
		return backrooms$menu != null && backrooms$shown() > 0 && backrooms$menu.keyPressed(event);
	}
}
