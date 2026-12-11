package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.inventory.InventoryKey;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The inventory opens on the key press itself, not at the next client tick (InventoryKey). */
@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerMixin {
	@Inject(method = "keyPress", at = @At("RETURN"))
	private void backrooms$inventoryNow(long handle, int action, KeyEvent event, CallbackInfo ci) {
		if (action != 0) InventoryKey.pressed();
	}
}
