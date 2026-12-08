package com.yeyito.backrooms.gametest.server.mixin;

import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The headless test server's world is thrown away (scripts/test deletes it before every run), so when the tests are
 * done it exits without saving every generated chunk (that took ~20 s). Other servers stop as usual.
 */
@Mixin(MinecraftServer.class)
public abstract class TestServerStopMixin {
	@Inject(method = "stopServer", at = @At("HEAD"), cancellable = true)
	private void backrooms$skipSaving(CallbackInfo ci) {
		if ((Object) this instanceof GameTestServer) ci.cancel();
	}
}
