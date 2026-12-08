package com.yeyito.backrooms.client.entity.shelf_crawler;

import com.yeyito.backrooms.entity.ShelfCrawler;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

/**
 * Draws the Shelf crawler with the model, texture and animations cube exported
 * (assets/backrooms/cube/entity/shelf_crawler.json). Nothing on it glows: in the dark it is unseen until a light finds it.
 */
public class ShelfCrawlerRenderer extends MobRenderer<ShelfCrawler, ShelfCrawlerRenderState, ShelfCrawlerModel> {
	public ShelfCrawlerRenderer(EntityRendererProvider.Context context) {
		super(context, new ShelfCrawlerModel(context.bakeLayer(ShelfCrawlerModel.LAYER)), 0.6F);
	}

	@Override
	public Identifier getTextureLocation(ShelfCrawlerRenderState state) {
		return ShelfCrawlerModel.TEXTURE;
	}

	@Override
	public ShelfCrawlerRenderState createRenderState() {
		return new ShelfCrawlerRenderState();
	}

	@Override
	public void extractRenderState(ShelfCrawler entity, ShelfCrawlerRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.perchAnimationState.copyFrom(entity.perchAnimationState);
		state.rattleAnimationState.copyFrom(entity.rattleAnimationState);
		state.dropAnimationState.copyFrom(entity.dropAnimationState);
		state.swipeAnimationState.copyFrom(entity.swipeAnimationState);
		state.recoilAnimationState.copyFrom(entity.recoilAnimationState);
	}
}
