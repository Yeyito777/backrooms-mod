package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.menu.MenuStyle;
import net.minecraft.client.gui.font.TextFieldHelper;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Sign and hanging sign editing (with WidgetSkin: the dim backdrop, Done as a text item): the heading in the menu
 * gray, and a click on one of the sign's lines puts the caret there (vanilla only moves between lines by keys).
 */
@Mixin(AbstractSignEditScreen.class)
public abstract class SignEditScreenMixin extends Screen {
	@Shadow private int line;
	@Shadow @Final private TextFieldHelper signField;
	@Shadow @Final protected SignBlockEntity sign;

	@Shadow protected abstract float getSignYOffset();

	@Shadow protected abstract Vector3fc getSignTextScale();

	protected SignEditScreenMixin(Component title) {
		super(title);
	}

	@ModifyArg(method = "extractRenderState", index = 4, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;centeredText(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V"))
	private int backrooms$titleColor(int color) {
		return MenuStyle.GRAY;
	}

	/** The line under (x, y), or -1: the sign's four text lines, centred on (width / 2, getSignYOffset()). */
	public int backrooms$lineAt(double x, double y) {
		Vector3fc scale = getSignTextScale();
		float lh = sign.getTextLineHeight() * scale.y();
		float top = getSignYOffset() - 2 * lh;
		float half = sign.getMaxTextLineWidth() * scale.x() / 2 + 6;
		if (x < width / 2f - half || x > width / 2f + half || y < top - 2 || y >= top + 4 * lh + 2) return -1;
		return Math.max(0, Math.min(3, (int) Math.floor((y - top) / lh)));
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) return true;
		int at = backrooms$lineAt(event.x(), event.y());
		if (at < 0) return false;
		line = at;
		signField.setCursorToEnd();
		return true;
	}
}
