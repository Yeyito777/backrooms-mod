package com.yeyito.backrooms.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.Musics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** No vanilla menu music: the menus have the fluorescent hum instead (client/sound/MenuAmbience). */
@Mixin(Minecraft.class)
public abstract class MinecraftMusicMixin {
	@Inject(method = "getSituationalMusic", at = @At("RETURN"), cancellable = true)
	private void backrooms$noMenuMusic(CallbackInfoReturnable<Music> cir) {
		if (cir.getReturnValue() == Musics.MENU) cir.setReturnValue(null);
	}
}
