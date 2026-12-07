package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.menu.MenuStyle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Statistics rows in the menu's text colours: lit / mid alternating instead of white / light gray. */
@Mixin(targets = {"net.minecraft.client.gui.screens.achievement.StatsScreen$GeneralStatisticsList$Entry",
		"net.minecraft.client.gui.screens.achievement.StatsScreen$ItemStatisticsList$ItemRow",
		"net.minecraft.client.gui.screens.achievement.StatsScreen$MobsStatisticsList$MobRow"})
public abstract class StatsRowsMixin {
	@ModifyArg(method = {"extractContent", "extractStat"}, require = 1, index = 4, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text"))
	private int backrooms$color(int color) {
		return switch (color) {
			case -1 -> MenuStyle.LIT;
			case -4539718 -> MenuStyle.MID;
			case -8355712 -> MenuStyle.GRAY;
			default -> color;
		};
	}
}
