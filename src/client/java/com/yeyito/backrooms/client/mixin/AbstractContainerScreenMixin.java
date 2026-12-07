package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.rarity.RarityRender;
import com.yeyito.backrooms.item.LootRarity;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin {
	@Shadow protected @Nullable Slot hoveredSlot;

	@Inject(method = "extractSlot", at = @At("HEAD"))
	private void backrooms$rarityTint(GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
		if (slot.hasItem()) RarityRender.slotTint(graphics, slot.x, slot.y, LootRarity.of(slot.getItem()));
	}

	@ModifyArg(method = "extractTooltip", index = 5, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;setTooltipForNextFrame(Lnet/minecraft/client/gui/Font;Ljava/util/List;Ljava/util/Optional;IILnet/minecraft/resources/Identifier;Z)V"))
	private @Nullable Identifier backrooms$rarityTooltipStyle(@Nullable Identifier style) {
		if (style != null || this.hoveredSlot == null) return style;
		LootRarity r = LootRarity.of(this.hoveredSlot.getItem());
		return r == LootRarity.COMMON ? null : RarityRender.tooltipStyle(r);
	}
}
