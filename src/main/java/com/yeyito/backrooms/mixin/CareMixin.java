package com.yeyito.backrooms.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.yeyito.backrooms.health.Carry;
import com.yeyito.backrooms.health.Corpses;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hooks for looking after each other (design/health/CARE.md): bodies, carrying someone on your shoulder. */
public final class CareMixin {
	private CareMixin() {}

	/** A body lying down is a flat box you can click; one on a shoulder a small one above the carrier's eyes. Nobody shoves a body about. */
	@Mixin(Mannequin.class)
	public abstract static class Body extends Avatar {
		protected Body(EntityType<? extends LivingEntity> type, Level level) {
			super(type, level);
		}

		@Override
		public boolean isPushable() {
			return getPose() != Pose.SLEEPING && super.isPushable();
		}

		// A player does not load its Passengers list on login. During autosave the chunk must
		// keep a carried body as a root entity, just as if the carrier had logged off.
		@Override
		public boolean shouldBeSaved() {
			return getVehicle() instanceof Player && Corpses.is(this) && !isRemoved() || super.shouldBeSaved();
		}

		@Override
		public boolean save(ValueOutput out) {
			if (!(getVehicle() instanceof Player carrier) || !Corpses.is(this)) return super.save(out);
			if (!super.saveAsPassenger(out)) return false;
			out.store("Pos", Vec3.CODEC, carrier.position());
			return true;
		}

		@Override
		public boolean saveAsPassenger(ValueOutput out) {
			if (getVehicle() instanceof Player && Corpses.is(this)) return false;
			return super.saveAsPassenger(out);
		}
	}

	@Mixin(LivingEntity.class)
	public abstract static class BodyBox {
		/** LivingEntity.getDimensions is final and gives anything lying down a 0.2 box. */
		@Inject(method = "getDimensions", at = @At("HEAD"), cancellable = true)
		private void backrooms$box(Pose pose, CallbackInfoReturnable<EntityDimensions> cir) {
			if (pose == Pose.SLEEPING && (Object) this instanceof Mannequin m) cir.setReturnValue(m.getVehicle() instanceof Player ? CARRIED : FLAT);
		}

		private static final EntityDimensions FLAT = EntityDimensions.fixed(1.1f, 0.35f).withEyeHeight(0.2f),
				CARRIED = EntityDimensions.fixed(0.3f, 0.3f).withEyeHeight(0.15f);
	}

	@Mixin(Entity.class)
	public abstract static class Riding {
		/** Vanilla never lets anything ride a player on the server; carrying someone does. */
		@WrapOperation(method = "startRiding(Lnet/minecraft/world/entity/Entity;ZZ)Z", at = @At(value = "INVOKE",
				target = "Lnet/minecraft/world/entity/EntityType;canSerialize()Z"))
		private boolean backrooms$carry(EntityType<?> type, Operation<Boolean> op) {
			return Carry.lifting || op.call(type);
		}

		/** A body's box depends on whether it is carried: work it out again on getting on and off (both sides). */
		@Inject(method = "startRiding(Lnet/minecraft/world/entity/Entity;ZZ)Z", at = @At("RETURN"))
		private void backrooms$mounted(Entity vehicle, boolean force, boolean events, CallbackInfoReturnable<Boolean> cir) {
			if ((Object) this instanceof Mannequin m && cir.getReturnValueZ()) {
				if (!m.level().isClientSide() && Corpses.is(m)) m.setPose(Pose.SLEEPING);
				m.refreshDimensions();
			}
		}

		@Inject(method = "removeVehicle", at = @At("TAIL"))
		private void backrooms$dismounted(CallbackInfo ci) {
			if ((Object) this instanceof Mannequin m) m.refreshDimensions();
		}
	}

	@Mixin(Player.class)
	public abstract static class Dying {
		/** A player who dies leaves a body holding everything they carried, instead of scattering it. */
		@Inject(method = "dropEquipment", at = @At("HEAD"), cancellable = true)
		private void backrooms$body(ServerLevel level, CallbackInfo ci) {
			if ((Object) this instanceof ServerPlayer p && Corpses.create(p) != null) ci.cancel();
		}

		/** Someone out cold on your shoulder can't get themselves down. */
		@Inject(method = "wantsToStopRiding", at = @At("HEAD"), cancellable = true)
		private void backrooms$holdOn(CallbackInfoReturnable<Boolean> cir) {
			if (Carry.holdOn((Player) (Object) this)) cir.setReturnValue(false);
		}

		/** A dead player (still on the death screen) stands unseen over their body: hands and swings go through to it. */
		@Inject(method = "isPickable", at = @At("HEAD"), cancellable = true)
		private void backrooms$ghost(CallbackInfoReturnable<Boolean> cir) {
			if (((Player) (Object) this).isDeadOrDying()) cir.setReturnValue(false);
		}
	}

	@Mixin(PlayerList.class)
	public abstract static class Leaving {
		/** Set down whoever is carried before vanilla removes a carried player's "mount" (the carrier!) with them. */
		@Inject(method = "remove", at = @At("HEAD"))
		private void backrooms$setDown(ServerPlayer p, CallbackInfo ci) {
			Carry.release(p);
		}
	}

	@Mixin(ServerPlayer.class)
	public abstract static class Saving {
		/** A network disconnect ejects passengers before PlayerList.remove gets a chance to lay them down. */
		@Inject(method = "disconnect", at = @At("HEAD"))
		private void backrooms$disconnect(CallbackInfo ci) {
			Carry.setDown((ServerPlayer) (Object) this);
		}

		/** A player is never saved as someone's vehicle. A restart sets the rider down at their feet. */
		@Inject(method = "saveParentVehicle", at = @At("HEAD"), cancellable = true)
		private void backrooms$noPlayerVehicle(ValueOutput out, CallbackInfo ci) {
			if (((ServerPlayer) (Object) this).getVehicle() instanceof Player carrier) {
				out.store("Pos", Vec3.CODEC, carrier.position());
				ci.cancel();
			}
		}

		/** Going to another level sets down whoever you carry (and lets go of you if you are carried). */
		@Inject(method = "teleport(Lnet/minecraft/world/level/portal/TeleportTransition;)Lnet/minecraft/server/level/ServerPlayer;", at = @At("HEAD"))
		private void backrooms$levelChange(TeleportTransition t, CallbackInfoReturnable<ServerPlayer> cir) {
			ServerPlayer p = (ServerPlayer) (Object) this;
			if (t.newLevel() != p.level()) Carry.release(p);
		}
	}
}
