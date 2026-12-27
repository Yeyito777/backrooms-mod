package com.yeyito.backrooms;

import com.yeyito.backrooms.item.BackroomsComponents;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Backrooms implements ModInitializer {
	public static final String MOD_ID = "backrooms";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		BackroomsComponents.init();
		com.yeyito.backrooms.item.BackroomsItems.init();
		com.yeyito.backrooms.item.Makeshift.init();
		com.yeyito.backrooms.block.BackroomsBlocks.init();
		com.yeyito.backrooms.block.level0.Level0Storage.init();
		com.yeyito.backrooms.block.level0.Level0Fixtures.init();
		com.yeyito.backrooms.block.level0.Level0Barriers.init();
		com.yeyito.backrooms.block.level0.Level0Exits.init();
		com.yeyito.backrooms.block.level0.Landmarks.init();
		com.yeyito.backrooms.block.level0.Level0RegionBlocks.init();
		com.yeyito.backrooms.block.level0.Level0Shapes.init();
		com.yeyito.backrooms.block.level0.Level0Workshop.init();
		com.yeyito.backrooms.block.level1.Level1WorldBlocks.init();
		com.yeyito.backrooms.block.level1.Level1Blocks.init();
		com.yeyito.backrooms.block.level1.Level1PlaceBlocks.init();
		com.yeyito.backrooms.block.level1.Level1Things.init();
		com.yeyito.backrooms.item.Level1Items.init();
		com.yeyito.backrooms.entity.BackroomsEntities.init();
		com.yeyito.backrooms.world.Level0.init();
		com.yeyito.backrooms.world.Level1.init();
		com.yeyito.backrooms.world.Level1Places.init();
		com.yeyito.backrooms.block.level2.Level2WorldBlocks.init();
		com.yeyito.backrooms.block.level2.Level2Blocks.init();
		com.yeyito.backrooms.block.level2.places.Level2PlaceBlocks.init();
		com.yeyito.backrooms.block.level2.Level2Things.init();
		com.yeyito.backrooms.item.Level2Items.init();
		com.yeyito.backrooms.world.Level2Heat.init();
		com.yeyito.backrooms.world.Level2.init();
		com.yeyito.backrooms.world.Level2Places.init();
		com.yeyito.backrooms.player.Vitals.init();
		com.yeyito.backrooms.item.Provisions.init();
		com.yeyito.backrooms.item.Lights.init();
		com.yeyito.backrooms.effect.BackroomsEffects.init();
		com.yeyito.backrooms.player.NoRespawn.init();
		com.yeyito.backrooms.player.Run.init();
		com.yeyito.backrooms.inventory.PlayerStorage.init();
		com.yeyito.backrooms.player.RunLog.init();
		com.yeyito.backrooms.health.Health.init();
		com.yeyito.backrooms.health.PegLeg.init();
		com.yeyito.backrooms.sleep.Sleep.init();
		com.yeyito.backrooms.crafting.WorkbenchRecipes.init();
		com.yeyito.backrooms.codex.Codex.init();
		com.yeyito.backrooms.curio.Curios.init();
		LOGGER.info("Backrooms loaded");
	}
}
