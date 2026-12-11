package com.yeyito.backrooms.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.yeyito.backrooms.client.hud.DarkHud;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.LevelData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** HUD B "Dark hotbar" (design/hud/B-dark-hotbar.png): vanilla layout with the inventory panel's look. */
@Mixin(Hud.class)
public abstract class HudMixin {
	@Unique private boolean backrooms$thirstShown;

	/** The hotbar and offhand panels and the selection box take the doll panel's style; slots show rarity tint. */
	@WrapOperation(method = "extractItemHotbar", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"))
	private void backrooms$darkHotbar(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h,
			Operation<Void> original) {
		if (!DarkHud.hotbarSprite(g, sprite, x, y, w, h)) original.call(g, pipeline, sprite, x, y, w, h);
	}

	/** One life: hearts always use the hardcore sprites. */
	@WrapOperation(method = "extractHearts", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/storage/LevelData;isHardcore()Z"))
	private boolean backrooms$hardcoreHearts(LevelData data, Operation<Boolean> original) {
		return true;
	}

	/** No XP level number: sanity takes the XP bar's place. */
	@WrapOperation(method = "extractHotbarAndDecorations", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/contextualbar/ContextualBar;extractExperienceLevel(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;I)V"))
	private void backrooms$noXpLevel(GuiGraphicsExtractor g, Font font, int level, Operation<Void> original) {
	}

	/** No player locator bar: with other players about, vanilla swaps the XP bar's place (sanity here) for it. */
	@WrapOperation(method = "nextContextualInfoState", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/waypoints/ClientWaypointManager;hasWaypoints()Z"))
	private boolean backrooms$noLocatorBar(net.minecraft.client.waypoints.ClientWaypointManager waypoints, Operation<Boolean> original) {
		return false;
	}

	/** Thirst row right above hunger, where air bubbles used to go. */
	@Inject(method = "extractPlayerHealth", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
			target = "Lnet/minecraft/client/gui/Hud;extractFood(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/world/entity/player/Player;II)V"))
	private void backrooms$thirst(GuiGraphicsExtractor g, CallbackInfo ci) {
		Player player = Minecraft.getInstance().player;
		if (player == null) return;
		DarkHud.thirst(g, player, g.guiWidth() / 2 + 91, g.guiHeight() - 39 - 10);
		backrooms$thirstShown = true;
	}

	/** Air bubbles sit one row higher, above thirst. */
	@ModifyArg(method = "extractPlayerHealth", index = 3, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/Hud;extractAirBubbles(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/world/entity/player/Player;III)V"))
	private int backrooms$airAboveThirst(int yLineAir) {
		boolean shown = backrooms$thirstShown;
		backrooms$thirstShown = false;
		return shown ? yLineAir - 10 : yLineAir;
	}
}
