package com.yeyito.backrooms.mixin;

import com.yeyito.backrooms.curio.Charms;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A Totem of Undying in the Charm slot saves you like one in hand; any totem that fires mends the body (Charms). */
@Mixin(LivingEntity.class)
public abstract class TotemCharmMixin {
	@Inject(method = "checkTotemDeathProtection", at = @At("RETURN"), cancellable = true)
	private void backrooms$charmTotem(DamageSource source, CallbackInfoReturnable<Boolean> cir) {
		if (!((Object) this instanceof Player p)) return;
		boolean saved = cir.getReturnValueZ() || Charms.totem(p, source);
		if (saved && p instanceof ServerPlayer sp) Charms.revive(sp);
		if (saved) cir.setReturnValue(true);
	}
}
