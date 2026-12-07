package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.overlay.OverlayStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.renderer.Rect2i;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Chat in the panel style: near-black lines with a dark-gold left rule, gold scrollbar, panel input strip and suggestions. */
public final class ChatStyleMixin {
	private ChatStyleMixin() {}

	@Mixin(targets = "net.minecraft.client.gui.components.ChatComponent$DrawingBackgroundGraphicsAccess")
	public abstract static class Hud {
		@Shadow @Final private GuiGraphicsExtractor graphics;

		@Inject(method = "fill", at = @At("HEAD"), cancellable = true)
		private void backrooms$line(int x0, int y0, int x1, int y1, int color, CallbackInfo ci) {
			if (!OverlayStyle.chatLineBacking(x0, color)) return;
			OverlayStyle.chatLine(this.graphics, x0, y0, x1, y1, color);
			ci.cancel();
		}

		@ModifyArg(method = "handleTag", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"), index = 4)
		private int backrooms$tag(int color) { return OverlayStyle.chatTag(color); }
	}

	@Mixin(targets = "net.minecraft.client.gui.components.ChatComponent$DrawingFocusedGraphicsAccess")
	public abstract static class Focused {
		@Shadow @Final private GuiGraphicsExtractor graphics;

		@Inject(method = "fill", at = @At("HEAD"), cancellable = true)
		private void backrooms$line(int x0, int y0, int x1, int y1, int color, CallbackInfo ci) {
			if (!OverlayStyle.chatLineBacking(x0, color)) return;
			OverlayStyle.chatLine(this.graphics, x0, y0, x1, y1, color);
			ci.cancel();
		}

		@ModifyArg(method = "handleTag", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"), index = 4)
		private int backrooms$tag(int color) { return OverlayStyle.chatTag(color); }
	}

	/** Scrollbar: gold thumb (bright gold while new messages wait below), dark-gold edge. */
	@Mixin(ChatComponent.class)
	public abstract static class Scrollbar {
		@ModifyConstant(method = "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V",
				constant = @Constant(intValue = 3355562))
		private int backrooms$thumb(int c) { return OverlayStyle.GOLD & 0xFFFFFF; }

		@ModifyConstant(method = "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V",
				constant = @Constant(intValue = 13382451))
		private int backrooms$newBelow(int c) { return OverlayStyle.GOLD_BRIGHT & 0xFFFFFF; }

		@ModifyConstant(method = "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V",
				constant = @Constant(intValue = 13421772))
		private int backrooms$thumbEdge(int c) { return OverlayStyle.GOLD_DARK & 0xFFFFFF; }
	}

	@Mixin(ChatScreen.class)
	public abstract static class Input {
		@Redirect(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V", ordinal = 0))
		private void backrooms$strip(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int color) {
			OverlayStyle.chatInput(g, x0, y0, x1, y1);
		}

		/** The chat screen draws above the HUD, so hotbar items and counts don't show through the input strip. */
		@Inject(method = "extractRenderState", at = @At("HEAD"))
		private void backrooms$aboveHud(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
			g.nextStratum();
		}

		/** Suggestions in their own stratum, so the chat text under them doesn't show through. */
		@Inject(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/CommandSuggestions;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;II)V"))
		private void backrooms$suggestionsOnTop(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
			g.nextStratum();
		}

		@ModifyArg(method = "init", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/CommandSuggestions;<init>(Lnet/minecraft/client/Minecraft;Lnet/minecraft/client/gui/screens/Screen;Lnet/minecraft/client/gui/components/EditBox;Lnet/minecraft/client/gui/Font;ZZIIZI)V"), index = 9)
		private int backrooms$suggestionFill(int color) { return OverlayStyle.PANEL | 0xFF000000; }
	}

	/** Suggestion list: dark-gold ring, the picked suggestion in gold, the rest tan, dark-gold "more" dots. */
	@Mixin(CommandSuggestions.SuggestionsList.class)
	public abstract static class Suggestions {
		@Shadow @Final private Rect2i rect;

		@ModifyConstant(method = "extractRenderState", constant = @Constant(intValue = -1))
		private int backrooms$moreDots(int c) { return OverlayStyle.GOLD_DARK; }

		@Inject(method = "extractRenderState", at = @At("TAIL"))
		private void backrooms$ring(GuiGraphicsExtractor g, int mouseX, int mouseY, CallbackInfo ci) {
			OverlayStyle.suggestionRing(g, this.rect.getX(), this.rect.getY(), this.rect.getWidth(), this.rect.getHeight());
		}

		@ModifyConstant(method = "extractRenderState", constant = @Constant(intValue = -256))
		private int backrooms$picked(int c) { return OverlayStyle.GOLD; }

		@ModifyConstant(method = "extractRenderState", constant = @Constant(intValue = -5592406))
		private int backrooms$other(int c) { return OverlayStyle.TAN; }
	}
}
