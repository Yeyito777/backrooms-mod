package com.yeyito.backrooms.client.mixin;

import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** RecipeToast's private Entry record: the unlocked item, for the toast's second line. */
@Mixin(targets = "net.minecraft.client.gui.components.toasts.RecipeToast$Entry")
public interface RecipeToastEntryAccessor {
	@Accessor("unlockedItem")
	ItemStack backrooms$unlockedItem();
}
