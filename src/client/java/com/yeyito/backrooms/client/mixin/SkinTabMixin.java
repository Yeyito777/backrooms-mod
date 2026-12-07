package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.menu.WidgetSkin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.TabButton;
import net.minecraft.client.gui.components.tabs.MenuTabBar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** WidgetSkin: tab buttons (menu tab bars, the friends overlay) as text, lit and underlined while selected. */
@Mixin(value = MenuTabBar.MenuTabButton.class, targets = "net.minecraft.client.gui.screens.friends.FriendsOverlayTabButton")
public abstract class SkinTabMixin {
	@Inject(method = "extractWidgetRenderState", at = @At("HEAD"), cancellable = true)
	private void backrooms$draw(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
		if (!WidgetSkin.on()) return;
		ci.cancel();
		TabButton self = (TabButton) (Object) this;
		WidgetSkin.tab(g, Minecraft.getInstance().font, self.getX(), self.getY(), self.getWidth(), self.getHeight(), self.getMessage(),
				self.isSelected(), self.active, self.isHoveredOrFocused());
	}
}
