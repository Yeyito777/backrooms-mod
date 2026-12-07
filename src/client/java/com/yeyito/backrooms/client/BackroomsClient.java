package com.yeyito.backrooms.client;

import com.yeyito.backrooms.client.rarity.RarityTooltips;
import net.fabricmc.api.ClientModInitializer;

public final class BackroomsClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		RarityTooltips.init();
		com.yeyito.backrooms.client.entity.BackroomsEntityRenderers.init();
		com.yeyito.backrooms.client.inventory.WorkbenchPanel.registerReceiver();
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			com.yeyito.backrooms.client.sound.MenuAmbience.tick(mc);
			com.yeyito.backrooms.client.sound.UiSounds.tick(mc);
		});
		com.yeyito.backrooms.client.menu.DialogStyle.register();
		com.yeyito.backrooms.client.text.TextScreens.init();
		com.yeyito.backrooms.client.hud.HealthFx.init();
	}
}
