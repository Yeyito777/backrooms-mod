package com.yeyito.backrooms.client.inventory;

import com.yeyito.backrooms.inventory.StationLayout;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.MapRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.jspecify.annotations.Nullable;

/**
 * Cartography table: map over paper / map / glass pane, an arrow (red X when the map can't be changed that way), the
 * resulting map in a dark well (two copies when duplicating, smaller when zooming out, a lock bar when locking).
 */
final class CartographyPanel extends StationPanel {
	private final MapRenderState state = new MapRenderState();

	CartographyPanel(PaperDollScreen screen, AbstractContainerMenu menu) {
		super(screen, menu, StationLayout.Kind.CARTOGRAPHY);
	}

	@Override
	void draw(GuiGraphicsExtractor g, Font font, DollPalette p, int mx, int my, float a) {
		ItemStack extra = menu.getSlot(1).getItem(), map = menu.getSlot(0).getItem();
		boolean dup = extra.is(Items.MAP), scale = extra.is(Items.PAPER), lock = extra.is(Items.GLASS_PANE);
		MapId id = map.get(DataComponents.MAP_ID);
		MapItemSavedData data = id != null ? MapItem.getSavedData(id, mc.level) : null;
		boolean bad = false;
		if (data != null) {
			if (data.locked && (scale || lock)) bad = true;
			if (scale && (!map.is(ItemTags.EXTENDABLE_MAPS) || data.scale >= 4)) bad = true;
		}
		arrow(g, p, x(38), y(39), menu.getSlot(2).hasItem() ? 1 : 0, p.gold());
		if (bad) cross(g, x(49), y(47));
		well(g, p, x(67), y(13), 66, 66);
		boolean locked = data != null && data.locked || bad;
		if (scale && !locked) {
			card(g, p, 84, 30, 32);
			map(g, id, data, x(85), y(31), 0.226f);
		} else if (dup) {
			card(g, p, 84, 14, 47);
			map(g, id, data, x(86), y(16), 0.34f);
			g.nextStratum();
			card(g, p, 68, 30, 47);
			map(g, id, data, x(70), y(32), 0.34f);
		} else {
			card(g, p, 69, 15, 62);
			map(g, id, data, x(71), y(17), 0.45f);
			if (lock) {
				g.fill(x(118), y(64), x(128), y(74), 0xFF030303);
				Draw.ring(g, x(118), y(64), 10, 10, p.gold());
				Draw.ring(g, x(120), y(60), 6, 5, p.gold());
			}
		}
		resultSlot(g, p, x(145), y(39));
	}

	/** A map card: dim paper with an edge, the map drawn inside it. */
	private void card(GuiGraphicsExtractor g, DollPalette p, int lx, int ly, int size) {
		g.fill(x(lx), y(ly), x(lx + size), y(ly + size), 0xFF2B261D);
		Draw.ring(g, x(lx), y(ly), size, size, p.edge());
	}

	private void map(GuiGraphicsExtractor g, @Nullable MapId id, @Nullable MapItemSavedData data, int x, int y, float s) {
		if (id == null || data == null) return;
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(s, s);
		mc.getMapRenderer().extractRenderState(id, data, state);
		g.map(state);
		g.pose().popMatrix();
	}
}
