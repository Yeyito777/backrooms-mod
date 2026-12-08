package com.yeyito.backrooms.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.yeyito.backrooms.sleep.Sleep;
import java.util.function.Supplier;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.ServerTickRateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Sleeping runs the server as a tick sprint; its "Sprint completed" report stays out of chat. */
@Mixin(ServerTickRateManager.class)
abstract class SleepSprintMixin {
	@WrapOperation(method = "finishTickSprint", at = @At(value = "INVOKE", target = "Lnet/minecraft/commands/CommandSourceStack;sendSuccess(Ljava/util/function/Supplier;Z)V"))
	private void backrooms$quiet(CommandSourceStack source, Supplier<Component> message, boolean broadcast, Operation<Void> op) {
		if (!Sleep.sprinting) op.call(source, message, broadcast);
	}
}
