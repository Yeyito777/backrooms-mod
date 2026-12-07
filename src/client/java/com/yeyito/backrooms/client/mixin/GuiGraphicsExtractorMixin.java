package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.rarity.RarityRender;
import com.yeyito.backrooms.item.LootRarity;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiGraphicsExtractor.class)
public abstract class GuiGraphicsExtractorMixin {
	/** Rarity tooltips get a thin tier-coloured rule under the "<Tier> Item" line. */
	@Inject(method = "setTooltipForNextFrameInternal(Lnet/minecraft/client/gui/Font;Ljava/util/List;IILnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;Lnet/minecraft/resources/Identifier;ZZ)V",
			at = @At("HEAD"))
	private void backrooms$rarityRule(Font font, List<ClientTooltipComponent> lines, int xo, int yo, ClientTooltipPositioner positioner,
			@Nullable Identifier style, boolean replaceExisting, boolean extraSpaceAfterFirstLine, CallbackInfo ci) {
		LootRarity r = RarityRender.fromStyle(style);
		if (r == null || lines.size() < 2) return;
		try {
			lines.add(2, new RarityRender.Rule(r.rgb()));
		} catch (UnsupportedOperationException ignored) {
		}
	}
}
