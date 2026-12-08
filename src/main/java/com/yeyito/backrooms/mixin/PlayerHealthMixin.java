package com.yeyito.backrooms.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.yeyito.backrooms.health.Body;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Damage;
import com.yeyito.backrooms.health.Health;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Health system hooks on the player: a hit's armour step uses only the pieces over the part it lands on, and instead
 * of taking health the hit becomes a wound (hearts then mirror blood). Crawling and passing out use the swim pose.
 */
@Mixin(Player.class)
public abstract class PlayerHealthMixin {
	@Unique private boolean backrooms$routed;
	@Unique private DamageSource backrooms$source;
	@Unique private BodyPart backrooms$part;

	@WrapOperation(method = "actuallyHurt", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/player/Player;getDamageAfterArmorAbsorb(Lnet/minecraft/world/damagesource/DamageSource;F)F"))
	private float backrooms$armour(Player self, DamageSource source, float dmg, Operation<Float> op) {
		backrooms$routed = false;
		if (self instanceof ServerPlayer sp && Health.active(sp) && !Health.passThrough(source, dmg)) {
			backrooms$routed = true;
			backrooms$source = source;
			backrooms$part = Damage.pick(sp, source);
			return Damage.armour(sp, source, dmg, backrooms$part);
		}
		return op.call(self, source, dmg);
	}

	@WrapOperation(method = "actuallyHurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;setHealth(F)V"))
	private void backrooms$wound(Player self, float value, Operation<Void> op) {
		if (backrooms$routed && self instanceof ServerPlayer sp) {
			backrooms$routed = false;
			Damage.apply(sp, backrooms$source, self.getHealth() - value, backrooms$part);
			Body b = Health.body(sp);
			op.call(self, b.blood <= Body.BLOOD_LETHAL ? 0f : Math.max(0.01f, self.getMaxHealth() * b.volume()));
			return;
		}
		op.call(self, value);
	}

	/** Landing on a broken, dislocated or splinted leg hurts it, even from a hop. */
	@Inject(method = "causeFallDamage", at = @At("HEAD"))
	private void backrooms$landing(double fallDistance, float multiplier, DamageSource source, CallbackInfoReturnable<Boolean> cir) {
		if (!((Object) this instanceof ServerPlayer sp) || !Health.active(sp) || fallDistance < 1.1) return;
		Body b = Health.body(sp);
		for (BodyPart leg : new BodyPart[]{BodyPart.RIGHT_LEG, BodyPart.LEFT_LEG}) {
			var t = b.part(leg);
			if (!t.lost() && t.bone != com.yeyito.backrooms.health.Part.OK) t.acute = Math.min(100, t.acute + 8 + (float) fallDistance * 6);
		}
	}

	@Inject(method = "getDesiredPose", at = @At("HEAD"), cancellable = true)
	private void backrooms$pose(CallbackInfoReturnable<Pose> cir) {
		Player self = (Player) (Object) this;
		if (self.isSleeping() || !Health.active(self)) return;
		Body b = self.getAttached(Health.BODY);
		if (b != null && (b.unconscious || Health.crawling(b)) || com.yeyito.backrooms.sleep.Sleep.asleep(self)) cir.setReturnValue(Pose.SWIMMING);
	}

	@Inject(method = "isImmobile", at = @At("HEAD"), cancellable = true)
	private void backrooms$immobile(CallbackInfoReturnable<Boolean> cir) {
		Player self = (Player) (Object) this;
		Body b = self.getAttached(Health.BODY);
		if (b != null && b.unconscious && Health.active(self) || com.yeyito.backrooms.sleep.Sleep.asleep(self)) cir.setReturnValue(true);
	}
}
