package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.menu.BackroomsTitleScreen;
import com.yeyito.backrooms.client.menu.ColumnMenu;
import com.yeyito.backrooms.client.menu.MenuColumn;
import com.yeyito.backrooms.client.menu.MenuItem;
import it.unimi.dsi.fastutil.booleans.BooleanConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.OptimizeWorldScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.worldupdate.WorldUpgrader;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static com.yeyito.backrooms.client.menu.MenuStyle.*;

/**
 * Optimizing a world, in the title screen's style like the disconnect screen: the dimmed room, the world's name as the
 * heading, the current stage, a thin progress line with the percentage, and Cancel as a text item.
 */
@Mixin(OptimizeWorldScreen.class)
public abstract class OptimizeWorldScreenMixin extends Screen {
	@Shadow @Final private WorldUpgrader upgrader;
	@Shadow @Final private BooleanConsumer callback;

	@Unique private @Nullable ColumnMenu backrooms$menu;

	protected OptimizeWorldScreenMixin(Component title) {
		super(title);
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void backrooms$init(CallbackInfo ci) {
		if (backrooms$menu == null) {
			backrooms$menu = new ColumnMenu(new MenuColumn().add(MenuItem.action(CommonComponents.GUI_CANCEL, () -> {
				upgrader.cancel();
				callback.accept(false);
			})));
		}
		backrooms$menu.layout(Math.round(width * 40 / 640f), Math.round(height * 150 / 360f) + 50, height - 22);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		BackroomsTitleScreen.room(g, width, height, 0.55f);
	}

	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void backrooms$draw(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
		ci.cancel();
		int x = Math.round(width * 40 / 640f), y = Math.round(height * 150 / 360f);
		g.text(font, title, x, y, LIT, true);
		g.text(font, upgrader.getStatus(), x, y + 18, GRAY, true);
		int w = Math.min(200, width - x - 40);
		float p = upgrader.getTotalChunks() > 0 ? Math.max(0, Math.min(1, upgrader.getTotalProgress())) : 0;
		g.fill(x, y + 33, x + w, y + 34, DIM);
		g.fill(x, y + 33, x + Math.round(w * p), y + 34, GRAY);
		String pct = Math.round(p * 100) + "%";
		g.text(font, pct, x + w + 8, y + 29, GRAY, true);
		if (backrooms$menu != null) backrooms$menu.extract(g, font);
	}

	@Override
	public void mouseMoved(double x, double y) {
		if (backrooms$menu != null) backrooms$menu.mouseMoved(font, x, y);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		return backrooms$menu != null && backrooms$menu.mouseClicked(font, event, doubleClick);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		return backrooms$menu != null && backrooms$menu.keyPressed(event);
	}
}
