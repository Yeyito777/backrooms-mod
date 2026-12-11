package com.yeyito.backrooms.client;

import com.yeyito.backrooms.client.rarity.RarityTooltips;
import net.fabricmc.api.ClientModInitializer;

public final class BackroomsClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		RarityTooltips.init();
		com.yeyito.backrooms.client.item.ItemDescriptions.init();
		com.yeyito.backrooms.client.item.ProvisionTooltips.init();
		com.yeyito.backrooms.client.item.BeamMotes.init();
		com.yeyito.backrooms.client.level.ExploredMap.init();
		com.yeyito.backrooms.client.level.KnownExits.init();
		com.yeyito.backrooms.client.menu.EscapedScreen.register();
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(com.yeyito.backrooms.entity.BackroomsEntities.SEAT,
				net.minecraft.client.renderer.entity.NoopRenderer::new);
		com.yeyito.backrooms.client.entity.BackroomsEntityRenderers.init();
		com.yeyito.backrooms.client.inventory.WorkbenchPanel.registerReceiver();
		com.yeyito.backrooms.client.inventory.CodexToast.init();
		com.yeyito.backrooms.client.inventory.InventoryKey.init();
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			com.yeyito.backrooms.client.sound.MenuAmbience.tick(mc);
			com.yeyito.backrooms.client.sound.UiSounds.tick(mc);
			com.yeyito.backrooms.client.sound.Level0Ambience.tick(mc);
			com.yeyito.backrooms.client.sound.Level1Ambience.tick(mc);
			com.yeyito.backrooms.client.sound.Level2Ambience.tick(mc);
		});
		com.yeyito.backrooms.client.menu.DialogStyle.register();
		com.yeyito.backrooms.client.text.TextScreens.init();
		com.yeyito.backrooms.client.hud.HealthFx.init();
		com.yeyito.backrooms.client.care.CareClient.init();
		com.yeyito.backrooms.client.level.Level2Client.init();
		com.yeyito.backrooms.client.level.Level1Client.init();
		com.yeyito.backrooms.client.curio.ClientCurios.init();
	}
}
