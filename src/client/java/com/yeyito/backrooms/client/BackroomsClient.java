package com.yeyito.backrooms.client;

import com.yeyito.backrooms.client.rarity.RarityTooltips;
import net.fabricmc.api.ClientModInitializer;

public final class BackroomsClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		RarityTooltips.init();
		com.yeyito.backrooms.client.inventory.WorkbenchPanel.registerReceiver();
	}
}
