package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.overlay.OverlayStyle;
import net.minecraft.client.gui.components.toasts.AdvancementToast;
import net.minecraft.client.gui.components.toasts.RecipeToast;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.components.toasts.TutorialToast;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Toast text on the dark panel toasts (sprites from tools/gen_overlay_sprites.py): gold headings, warm light body text. */
public final class ToastStyleMixin {
	private ToastStyleMixin() {}

	@Mixin(AdvancementToast.class)
	public abstract static class Advancement {
		@ModifyConstant(method = "extractRenderState", constant = @Constant(intValue = -256))
		private int backrooms$heading(int c) { return OverlayStyle.GOLD; }

		@ModifyConstant(method = "extractRenderState", constant = @Constant(intValue = -30465))
		private int backrooms$challenge(int c) { return OverlayStyle.GOLD_BRIGHT; }

		@ModifyConstant(method = "extractRenderState", constant = @Constant(intValue = -1))
		private int backrooms$name(int c) { return OverlayStyle.VALUE; }

		@Redirect(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/ARGB;white(I)I"))
		private int backrooms$longName(int alpha) { return ARGB.color(alpha, OverlayStyle.VALUE); }
	}

	/** No recipe book in the Backrooms: the second line names the unlocked item instead of "Check your recipe book". */
	@Mixin(RecipeToast.class)
	public abstract static class Recipe {
		@Shadow @Final private List<?> recipeItems;
		@Shadow private int displayedRecipeIndex;

		@ModifyArg(method = "extractRenderState", at = @At(value = "INVOKE",
				target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V", ordinal = 1), index = 1)
		private Component backrooms$itemName(Component description) {
			if (this.recipeItems.isEmpty()) return description;
			Object entry = this.recipeItems.get(Math.clamp(this.displayedRecipeIndex, 0, this.recipeItems.size() - 1));
			ItemStack item = ((RecipeToastEntryAccessor) entry).backrooms$unlockedItem();
			return item.isEmpty() ? description : item.getHoverName();
		}

		@ModifyConstant(method = "extractRenderState", constant = @Constant(intValue = -11534256))
		private int backrooms$heading(int c) { return OverlayStyle.GOLD; }

		@ModifyConstant(method = "extractRenderState", constant = @Constant(intValue = -16777216))
		private int backrooms$body(int c) { return OverlayStyle.VALUE; }
	}

	@Mixin(SystemToast.class)
	public abstract static class System {
		@ModifyConstant(method = "extractRenderState", constant = @Constant(intValue = -256))
		private int backrooms$heading(int c) { return OverlayStyle.GOLD; }

		@ModifyConstant(method = "extractRenderState", constant = @Constant(intValue = -1))
		private int backrooms$body(int c) { return OverlayStyle.VALUE; }
	}

	@Mixin(TutorialToast.class)
	public abstract static class Tutorial {
		@ModifyConstant(method = "<init>(Lnet/minecraft/client/gui/Font;Lnet/minecraft/client/gui/components/toasts/TutorialToast$Icons;Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/Component;ZI)V",
				constant = @Constant(intValue = -11534256))
		private int backrooms$heading(int c) { return OverlayStyle.GOLD; }

		@ModifyConstant(method = "extractRenderState", constant = @Constant(intValue = -16777216))
		private int backrooms$body(int c) { return OverlayStyle.VALUE; }

		@ModifyConstant(method = "extractRenderState", constant = @Constant(intValue = -1))
		private int backrooms$track(int c) { return OverlayStyle.EDGE; }

		@ModifyConstant(method = "extractRenderState", constant = @Constant(intValue = -16755456))
		private int backrooms$progress(int c) { return OverlayStyle.GOLD; }

		@ModifyConstant(method = "extractRenderState", constant = @Constant(intValue = -11206656))
		private int backrooms$catchingUp(int c) { return OverlayStyle.GOLD_DARK; }
	}
}
