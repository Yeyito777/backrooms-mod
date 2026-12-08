package com.yeyito.backrooms.mixin;

import com.yeyito.backrooms.curio.TimeStop;
import net.minecraft.world.TickRateManager;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The Stopped Clock's freeze: a frozen entity is skipped like under /tick freeze, on both sides (TimeStop). */
public final class TimeStopMixin {
	private TimeStopMixin() {}

	@Mixin(Entity.class)
	public abstract static class Frozen implements TimeStop.Frozen {
		@Unique private long backrooms$frozenUntil;

		@Override
		public long backrooms$frozenUntil() {
			return backrooms$frozenUntil;
		}

		@Override
		public void backrooms$setFrozenUntil(long until) {
			backrooms$frozenUntil = until;
		}
	}

	@Mixin(TickRateManager.class)
	public abstract static class Ticks {
		@Inject(method = "isEntityFrozen", at = @At("HEAD"), cancellable = true)
		private void backrooms$stopped(Entity entity, CallbackInfoReturnable<Boolean> cir) {
			if (TimeStop.frozen(entity)) cir.setReturnValue(true);
		}
	}
}
