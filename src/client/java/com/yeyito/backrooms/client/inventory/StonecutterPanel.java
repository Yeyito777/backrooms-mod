package com.yeyito.backrooms.client.inventory;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import com.yeyito.backrooms.inventory.StationLayout;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.SelectableRecipe;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;

/** Stonecutter: input on the left, a 6 x 4 grid of what it can become (scrolls), the result on the right. */
final class StonecutterPanel extends StationPanel {
	static final int GX = 30, GY = 0, COLS = 6, ROWS = 4, CELL = 18, SX = 142, SW = 6, SH = ROWS * CELL;
	private final StonecutterMenu cutter;
	private int startRow;
	private boolean scrolling;

	StonecutterPanel(PaperDollScreen screen, AbstractContainerMenu menu) {
		super(screen, menu, StationLayout.Kind.STONECUTTER);
		this.cutter = (StonecutterMenu) menu;
		cutter.registerUpdateListener(() -> startRow = 0);
	}

	private int total() {
		return cutter.hasInputItem() ? cutter.getNumberOfVisibleRecipes() : 0;
	}

	private int offscreenRows() {
		return Math.max(0, Mth.positiveCeilDiv(total(), COLS) - ROWS);
	}

	/** Tests: centre of the cell showing recipe index i (must be on screen), box-relative. */
	public int[] cellCenter(int i) {
		int k = i - startRow * COLS;
		return new int[]{x(GX + k % COLS * CELL + 9), y(GY + k / COLS * CELL + 9)};
	}

	@Override
	void draw(GuiGraphicsExtractor g, Font font, DollPalette p, int mx, int my, float a) {
		int n = total(), sel = cutter.getSelectedRecipeIndex();
		SelectableRecipe.SingleInputSet<StonecutterRecipe> recipes = cutter.getVisibleRecipes();
		ContextMap ctx = SlotDisplayContext.fromLevel(mc.level);
		for (int k = 0; k < COLS * ROWS; k++) {
			int cx = x(GX + k % COLS * CELL), cy = y(GY + k / COLS * CELL), i = startRow * COLS + k;
			if (i >= n) {
				g.fill(cx, cy, cx + CELL, cy + CELL, Draw.alpha(p.slotBg(), 120));
				Draw.ring(g, cx, cy, CELL, CELL, 0xFF141312);
				continue;
			}
			boolean over = in(mx, my, cx, cy, CELL, CELL);
			button(g, p, cx, cy, CELL, CELL, true, over, i == sel);
			if (over) hand(g);
			ItemStack icon = recipes.entries().get(i).recipe().optionDisplay().resolveForFirstStack(ctx);
			g.item(icon, cx + 1, cy + 1);
		}
		int off = offscreenRows();
		boolean hot = scrolling || in(mx, my, x(SX), y(GY), SW, SH);
		if (hot && off > 0) g.requestCursor(scrolling ? CursorTypes.RESIZE_NS : CursorTypes.POINTING_HAND);
		scrollbar(g, p, x(SX), y(GY), SW, SH, off > 0 ? (float) startRow / off : 0, 15, off > 0, hot);
		resultSlot(g, p, x(164), y(27));
	}

	@Override
	void tooltips(GuiGraphicsExtractor g, Font font, int mx, int my, int sx, int sy) {
		int n = total();
		ContextMap ctx = SlotDisplayContext.fromLevel(mc.level);
		for (int k = 0; k < COLS * ROWS; k++) {
			int i = startRow * COLS + k;
			if (i >= n) break;
			if (in(mx, my, x(GX + k % COLS * CELL), y(GY + k / COLS * CELL), CELL, CELL)) {
				g.setTooltipForNextFrame(font, cutter.getVisibleRecipes().entries().get(i).recipe().optionDisplay().resolveForFirstStack(ctx), sx, sy);
				return;
			}
		}
	}

	@Override
	boolean mouseClicked(double mx, double my, int button) {
		int n = total();
		for (int k = 0; k < COLS * ROWS; k++) {
			int i = startRow * COLS + k;
			if (i >= n) break;
			if (in(mx, my, x(GX + k % COLS * CELL), y(GY + k / COLS * CELL), CELL, CELL) && cutter.clickMenuButton(mc.player, i)) {
				sound(SoundEvents.UI_STONECUTTER_SELECT_RECIPE, 1.0f);
				mc.gameMode.handleInventoryButtonClick(cutter.containerId, i);
				return true;
			}
		}
		if (in(mx, my, x(SX), y(GY), SW, SH) && offscreenRows() > 0) {
			scrolling = true;
			mouseDragged(mx, my);
			return true;
		}
		return false;
	}

	@Override
	boolean mouseDragged(double mx, double my) {
		if (!scrolling) return false;
		int off = offscreenRows();
		float t = Mth.clamp((float) (my - y(GY) - 7.5) / (SH - 15), 0, 1);
		startRow = Math.round(t * off);
		return true;
	}

	@Override
	void mouseReleased() {
		scrolling = false;
	}

	@Override
	boolean mouseScrolled(double mx, double my, double dy) {
		if (!in(mx, my, x(GX), y(GY), SX + SW - GX, SH)) return false;
		startRow = Mth.clamp(startRow - (int) Math.signum(dy), 0, offscreenRows());
		return true;
	}

	int startRow() {
		return startRow;
	}
}
