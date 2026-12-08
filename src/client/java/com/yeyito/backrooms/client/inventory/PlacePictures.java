package com.yeyito.backrooms.client.inventory;

import com.yeyito.backrooms.world.Place;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/**
 * The Codex's pictures of places: shots of each place taken in game (BACKROOMS_QA=places) and baked by
 * tools/codex_places.py into {@code textures/gui/codex/places/<id>.png} (the entry's picture, {@value #TW} x
 * {@value #TH}, drawn at {@value #W} x {@value #H}) and {@code <id>_icon.png} (the grid's, 48 x 48, drawn at 16 x 16).
 * A place without one (not generating yet when the pictures were last taken) shows the wallpaper block instead.
 */
public final class PlacePictures {
	public static final int W = 80, H = 48, TW = 240, TH = 144, ICON = 48;
	private static final Map<Identifier, Boolean> HAS = new HashMap<>();

	private PlacePictures() {}

	public static Identifier picture(Place p) {
		return Identifier.fromNamespaceAndPath("backrooms", "textures/gui/codex/places/" + p.id() + ".png");
	}

	public static Identifier icon(Place p) {
		return Identifier.fromNamespaceAndPath("backrooms", "textures/gui/codex/places/" + p.id() + "_icon.png");
	}

	/** Whether the resource packs have this picture (checked once per texture). */
	public static boolean has(Identifier tex) {
		return HAS.computeIfAbsent(tex, t -> Minecraft.getInstance().getResourceManager().getResource(t).isPresent());
	}

	static void draw(GuiGraphicsExtractor g, Identifier tex, int x, int y, int w, int h) {
		int tw = tex.getPath().endsWith("_icon.png") ? ICON : TW, th = tex.getPath().endsWith("_icon.png") ? ICON : TH;
		g.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, 0, 0, w, h, tw, th, tw, th);
	}
}
