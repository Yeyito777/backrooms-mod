package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.curio.TimeStopFx;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.List;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Stopped Clock on screen and in the ears (TimeStopFx): the frozen post effect and the deep silence. */
public final class TimeStopClientMixin {
	private TimeStopClientMixin() {}

	@Mixin(LocalPlayer.class)
	public abstract static class Post {
		@Inject(method = "getActivePostEffects", at = @At("RETURN"), cancellable = true)
		private void backrooms$frozenLook(CallbackInfoReturnable<List<Identifier>> cir) {
			if (TimeStopFx.post() != null) cir.setReturnValue(TimeStopFx.withPost(cir.getReturnValue()));
		}
	}

	@Mixin(SoundEngine.class)
	public abstract static class Silence {
		/** Playing sounds, each tick and when the silence comes or goes. */
		@Inject(method = "calculateVolume(Lnet/minecraft/client/resources/sounds/SoundInstance;)F", at = @At("RETURN"), cancellable = true)
		private void backrooms$silence(SoundInstance instance, CallbackInfoReturnable<Float> cir) {
			float g = TimeStopFx.gain(instance);
			if (g < 1f) cir.setReturnValue(cir.getReturnValueF() * g);
		}

		/** A sound starting while time is stopped. */
		@WrapOperation(method = "play", at = @At(value = "INVOKE",
				target = "Lnet/minecraft/client/sounds/SoundEngine;calculateVolume(FLnet/minecraft/sounds/SoundSource;)F"))
		private float backrooms$silenceNew(SoundEngine self, float volume, SoundSource source, Operation<Float> op, @Local(argsOnly = true) SoundInstance instance) {
			return op.call(self, volume, source) * TimeStopFx.gain(instance);
		}
	}
}
