package com.yeyito.backrooms.client.entity;

import com.yeyito.backrooms.client.entity.dangler.DanglerModel;
import com.yeyito.backrooms.client.entity.dangler.DanglerRenderer;
import com.yeyito.backrooms.client.entity.hummer.HummerModel;
import com.yeyito.backrooms.client.entity.knocker.KnockerModel;
import com.yeyito.backrooms.client.entity.knocker.KnockerRenderer;
import com.yeyito.backrooms.client.entity.hummer.HummerRenderer;
import com.yeyito.backrooms.client.entity.sop.SopModel;
import com.yeyito.backrooms.client.entity.sop.SopRenderer;
import com.yeyito.backrooms.client.entity.tenant.TenantModel;
import com.yeyito.backrooms.client.entity.tenant.TenantRenderer;
import com.yeyito.backrooms.entity.BackroomsEntities;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;

/** Model layers and renderers for the Level 0 creatures. */
public final class BackroomsEntityRenderers {
	private BackroomsEntityRenderers() {}

	public static void init() {
		ModelLayerRegistry.registerModelLayer(TenantModel.LAYER, TenantModel::createBodyLayer);
		ModelLayerRegistry.registerModelLayer(SopModel.LAYER, SopModel::createBodyLayer);
		ModelLayerRegistry.registerModelLayer(DanglerModel.LAYER, DanglerModel::createBodyLayer);
		ModelLayerRegistry.registerModelLayer(HummerModel.LAYER, HummerModel::createBodyLayer);
		ModelLayerRegistry.registerModelLayer(com.yeyito.backrooms.client.entity.burnout.BurnoutModel.LAYER,
				com.yeyito.backrooms.client.entity.burnout.BurnoutModel::createBodyLayer);
		ModelLayerRegistry.registerModelLayer(KnockerModel.LAYER, KnockerModel::createBodyLayer);
		ModelLayerRegistry.registerModelLayer(com.yeyito.backrooms.client.entity.stowaway.StowawayModel.LAYER,
				com.yeyito.backrooms.client.entity.stowaway.StowawayModel::createBodyLayer);
		ModelLayerRegistry.registerModelLayer(com.yeyito.backrooms.client.entity.shelf_crawler.ShelfCrawlerModel.LAYER,
				com.yeyito.backrooms.client.entity.shelf_crawler.ShelfCrawlerModel::createBodyLayer);
		ModelLayerRegistry.registerModelLayer(com.yeyito.backrooms.client.entity.custodian.CustodianModel.LAYER,
				com.yeyito.backrooms.client.entity.custodian.CustodianModel::createBodyLayer);
		ModelLayerRegistry.registerModelLayer(com.yeyito.backrooms.client.entity.vacancy.VacancyModel.LAYER,
				com.yeyito.backrooms.client.entity.vacancy.VacancyModel::createBodyLayer);
		ModelLayerRegistry.registerModelLayer(com.yeyito.backrooms.client.entity.lookalike.LookalikeModel.LAYER,
				com.yeyito.backrooms.client.entity.lookalike.LookalikeModel::createBodyLayer);
		ModelLayerRegistry.registerModelLayer(com.yeyito.backrooms.client.entity.night_watchman.NightWatchmanModel.LAYER,
				com.yeyito.backrooms.client.entity.night_watchman.NightWatchmanModel::createBodyLayer);
		ModelLayerRegistry.registerModelLayer(com.yeyito.backrooms.client.entity.shipment.ShipmentModel.LAYER,
				com.yeyito.backrooms.client.entity.shipment.ShipmentModel::createBodyLayer);
		EntityRendererRegistry.register(BackroomsEntities.TENANT, TenantRenderer::new);
		EntityRendererRegistry.register(BackroomsEntities.SOP, SopRenderer::new);
		EntityRendererRegistry.register(BackroomsEntities.DANGLER, DanglerRenderer::new);
		EntityRendererRegistry.register(BackroomsEntities.HUMMER, HummerRenderer::new);
		EntityRendererRegistry.register(BackroomsEntities.BURNOUT, com.yeyito.backrooms.client.entity.burnout.BurnoutRenderer::new);
		EntityRendererRegistry.register(BackroomsEntities.KNOCKER, KnockerRenderer::new);
		EntityRendererRegistry.register(BackroomsEntities.STOWAWAY, com.yeyito.backrooms.client.entity.stowaway.StowawayRenderer::new);
		EntityRendererRegistry.register(BackroomsEntities.SHELF_CRAWLER, com.yeyito.backrooms.client.entity.shelf_crawler.ShelfCrawlerRenderer::new);
		EntityRendererRegistry.register(BackroomsEntities.CUSTODIAN, com.yeyito.backrooms.client.entity.custodian.CustodianRenderer::new);
		EntityRendererRegistry.register(BackroomsEntities.VACANCY, com.yeyito.backrooms.client.entity.vacancy.VacancyRenderer::new);
		EntityRendererRegistry.register(BackroomsEntities.LOOKALIKE, com.yeyito.backrooms.client.entity.lookalike.LookalikeRenderer::new);
		EntityRendererRegistry.register(BackroomsEntities.NIGHT_WATCHMAN, com.yeyito.backrooms.client.entity.night_watchman.NightWatchmanRenderer::new);
		ModelLayerRegistry.registerModelLayer(com.yeyito.backrooms.client.entity.plumber.PlumberModel.LAYER,
				com.yeyito.backrooms.client.entity.plumber.PlumberModel::createBodyLayer);
		EntityRendererRegistry.register(BackroomsEntities.PLUMBER, com.yeyito.backrooms.client.entity.plumber.PlumberRenderer::new);
		ModelLayerRegistry.registerModelLayer(com.yeyito.backrooms.client.entity.boilerman.BoilermanModel.LAYER,
				com.yeyito.backrooms.client.entity.boilerman.BoilermanModel::createBodyLayer);
		EntityRendererRegistry.register(BackroomsEntities.BOILERMAN, com.yeyito.backrooms.client.entity.boilerman.BoilermanRenderer::new);
		ModelLayerRegistry.registerModelLayer(com.yeyito.backrooms.client.entity.hauler.HaulerModel.LAYER,
				com.yeyito.backrooms.client.entity.hauler.HaulerModel::createBodyLayer);
		EntityRendererRegistry.register(BackroomsEntities.HAULER, com.yeyito.backrooms.client.entity.hauler.HaulerRenderer::new);
		ModelLayerRegistry.registerModelLayer(com.yeyito.backrooms.client.entity.linesman.LinesmanModel.LAYER,
				com.yeyito.backrooms.client.entity.linesman.LinesmanModel::createBodyLayer);
		EntityRendererRegistry.register(BackroomsEntities.LINESMAN, com.yeyito.backrooms.client.entity.linesman.LinesmanRenderer::new);
		ModelLayerRegistry.registerModelLayer(com.yeyito.backrooms.client.entity.lagger.LaggerModel.LAYER,
				com.yeyito.backrooms.client.entity.lagger.LaggerModel::createBodyLayer);
		EntityRendererRegistry.register(BackroomsEntities.LAGGER, com.yeyito.backrooms.client.entity.lagger.LaggerRenderer::new);
		ModelLayerRegistry.registerModelLayer(com.yeyito.backrooms.client.entity.undertow.UndertowModel.LAYER,
				com.yeyito.backrooms.client.entity.undertow.UndertowModel::createBodyLayer);
		EntityRendererRegistry.register(BackroomsEntities.UNDERTOW, com.yeyito.backrooms.client.entity.undertow.UndertowRenderer::new);
		ModelLayerRegistry.registerModelLayer(com.yeyito.backrooms.client.entity.stoker.StokerModel.LAYER,
				com.yeyito.backrooms.client.entity.stoker.StokerModel::createBodyLayer);
		EntityRendererRegistry.register(BackroomsEntities.STOKER, com.yeyito.backrooms.client.entity.stoker.StokerRenderer::new);
		ModelLayerRegistry.registerModelLayer(com.yeyito.backrooms.client.entity.bellows.BellowsModel.LAYER,
				com.yeyito.backrooms.client.entity.bellows.BellowsModel::createBodyLayer);
		EntityRendererRegistry.register(BackroomsEntities.BELLOWS, com.yeyito.backrooms.client.entity.bellows.BellowsRenderer::new);
		EntityRendererRegistry.register(BackroomsEntities.SHIPMENT, com.yeyito.backrooms.client.entity.shipment.ShipmentRenderer::new);
	}
}
