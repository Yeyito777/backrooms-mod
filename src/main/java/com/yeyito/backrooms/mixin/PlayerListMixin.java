package com.yeyito.backrooms.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** No respawning in here: after a death you come back where you fell (as a spectator, see NoRespawn), not at spawn. */
@Mixin(PlayerList.class)
public abstract class PlayerListMixin {
	@WrapOperation(method = "respawn", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/level/ServerPlayer;findRespawnPositionAndUseSpawnBlock(ZLnet/minecraft/world/level/portal/TeleportTransition$PostTeleportTransition;)Lnet/minecraft/world/level/portal/TeleportTransition;"))
	private TeleportTransition backrooms$whereYouFell(ServerPlayer player, boolean consumeSpawnBlock, TeleportTransition.PostTeleportTransition post,
			Operation<TeleportTransition> original, ServerPlayer dead, boolean keepAllPlayerData) {
		if (keepAllPlayerData) return original.call(player, consumeSpawnBlock, post);
		return new TeleportTransition(player.level(), player.position(), Vec3.ZERO, player.getYRot(), player.getXRot(), post);
	}
}
