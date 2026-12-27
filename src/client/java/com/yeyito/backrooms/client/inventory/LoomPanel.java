package com.yeyito.backrooms.client.inventory;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import com.yeyito.backrooms.inventory.StationLayout;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.object.banner.BannerFlagModel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.LoomMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import org.jspecify.annotations.Nullable;

/**
 * Loom: banner and dye side by side with the pattern item under them, a 6 x 4 grid of patterns (scrolls), the banner
 * as it will look, and the result under it. A red X over the result when the banner has no room for more layers.
 */
final class LoomPanel extends StationPanel {
	static final int GX = 44, GY = 0, COLS = 6, ROWS = 4, CELL = 16, SX = 144, SW = 6, SH = ROWS * CELL;
	private static final Identifier BANNER = Identifier.withDefaultNamespace("container/slot/banner");
	private static final Identifier DYE = Identifier.withDefaultNamespace("container/slot/dye");
	private static final Identifier PATTERN = Identifier.withDefaultNamespace("container/slot/banner_pattern");
	private final LoomMenu loom;
	private BannerFlagModel flag;
	private @Nullable BannerPatternLayers result;
	private ItemStack banner = ItemStack.EMPTY, dye = ItemStack.EMPTY, pattern = ItemStack.EMPTY;
	private boolean display, maxPatterns, scrolling;
	private int startRow;

	LoomPanel(PaperDollScreen screen, AbstractContainerMenu menu) {
		super(screen, menu, StationLayout.Kind.LOOM);
		this.loom = (LoomMenu) menu;
		loom.registerUpdateListener(this::changed);
	}

	@Override
	void init(int left, int top) {
		flag = new BannerFlagModel(mc.getEntityModels().bakeLayer(ModelLayers.STANDING_BANNER_FLAG));
		changed();
	}

	private int rows() {
		return Mth.positiveCeilDiv(loom.getSelectablePatterns().size(), COLS);
	}

	private int offscreenRows() {
		return display ? Math.max(0, rows() - ROWS) : 0;
	}

	/** Tests: centre of the cell showing pattern index i (on screen), box-relative. */
	public int[] cellCenter(int i) {
		int k = i - startRow * COLS;
		return new int[]{x(GX + k % COLS * CELL + 8), y(GY + k / COLS * CELL + 8)};
	}

	@Override
	void draw(GuiGraphicsExtractor g, Font font, DollPalette p, int mx, int my, float a) {
		ghostSprite(g, loom.getBannerSlot(), BANNER);
		ghostSprite(g, loom.getDyeSlot(), DYE);
		ghostSprite(g, loom.getPatternSlot(), PATTERN);
		List<Holder<BannerPattern>> patterns = loom.getSelectablePatterns();
		for (int k = 0; k < COLS * ROWS; k++) {
			int cx = x(GX + k % COLS * CELL), cy = y(GY + k / COLS * CELL), i = startRow * COLS + k;
			if (!display || i >= patterns.size()) {
				g.fill(cx, cy, cx + CELL, cy + CELL, Draw.alpha(p.slotBg(), 120));
				Draw.ring(g, cx, cy, CELL, CELL, 0xFF141312);
				continue;
			}
			boolean over = in(mx, my, cx, cy, CELL, CELL);
			button(g, p, cx, cy, CELL, CELL, true, over, i == loom.getSelectedBannerPatternIndex());
			if (over) hand(g);
			patternIcon(g, cx + 5, cy + 3, g.getSprite(Sheets.getBannerSprite(patterns.get(i))));
		}
		int off = offscreenRows();
		boolean hot = scrolling || in(mx, my, x(SX), y(GY), SW, SH);
		if (hot && off > 0) g.requestCursor(scrolling ? CursorTypes.RESIZE_NS : CursorTypes.POINTING_HAND);
		scrollbar(g, p, x(SX), y(GY), SW, SH, off > 0 ? (float) startRow / off : 0, 15, off > 0, hot);
		well(g, p, x(160), y(0), 22, 40);
		resultSlot(g, p, x(162), y(48));
		if (maxPatterns) cross(g, x(170), y(56));
	}

	private void ghostSprite(GuiGraphicsExtractor g, Slot s, Identifier sprite) {
		if (!s.hasItem()) g.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, s.x, s.y, 16, 16, 0x90FFFFFF);
	}

	private static void patternIcon(GuiGraphicsExtractor g, int x, int y, TextureAtlasSprite sprite) {
		float u0 = sprite.getU0(), u1 = u0 + (sprite.getU1() - sprite.getU0()) * 21.0f / 64.0f;
		float vSpan = sprite.getV1() - sprite.getV0(), v0 = sprite.getV0() + vSpan / 64.0f, v1 = v0 + vSpan * 40.0f / 64.0f;
		g.fill(x, y, x + 5, y + 10, DyeColor.GRAY.getTextureDiffuseColor());
		g.blit(sprite.atlasLocation(), x, y, x + 5, y + 10, u0, u1, v0, v1);
	}

	@Override
	void drawAbsolute(GuiGraphicsExtractor g, int left, int top, int mouseX, int mouseY, float a) {
		if (result != null && !maxPatterns && flag != null && loom.getResultSlot().getItem().getItem() instanceof BannerItem bi) {
			int x0 = left + x(161), y0 = top + y(0);
			float fit = g.pose().m00();
			g.bannerPattern(flag, bi.getColor(), result, Math.round(x0 * fit), Math.round(y0 * fit),
					Math.round((x0 + 20) * fit), Math.round((y0 + 40) * fit));
		}
		mc.gameRenderer.lighting().setupFor(Lighting.Entry.ITEMS_3D);
	}

	@Override
	void tooltips(GuiGraphicsExtractor g, Font font, int mx, int my, int sx, int sy) {
		if (!display) return;
		List<Holder<BannerPattern>> patterns = loom.getSelectablePatterns();
		for (int k = 0; k < COLS * ROWS; k++) {
			int i = startRow * COLS + k;
			if (i >= patterns.size()) break;
			if (in(mx, my, x(GX + k % COLS * CELL), y(GY + k / COLS * CELL), CELL, CELL)) {
				DyeColor col = dye.getOrDefault(DataComponents.DYE, DyeColor.WHITE);
				g.setTooltipForNextFrame(Component.translatable(patterns.get(i).value().translationKey() + "." + col.getName()), sx, sy);
				return;
			}
		}
	}

	@Override
	boolean mouseClicked(double mx, double my, int button) {
		if (!display) return false;
		for (int k = 0; k < COLS * ROWS; k++) {
			int i = startRow * COLS + k;
			if (in(mx, my, x(GX + k % COLS * CELL), y(GY + k / COLS * CELL), CELL, CELL) && loom.clickMenuButton(mc.player, i)) {
				sound(SoundEvents.UI_LOOM_SELECT_PATTERN, 1.0f);
				mc.gameMode.handleInventoryButtonClick(loom.containerId, i);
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
		float t = Mth.clamp((float) (my - y(GY) - 7.5) / (SH - 15), 0, 1);
		startRow = Math.round(t * offscreenRows());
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

	private void changed() {
		ItemStack out = loom.getResultSlot().getItem();
		result = out.isEmpty() ? null : out.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY);
		ItemStack b = loom.getBannerSlot().getItem(), d = loom.getDyeSlot().getItem(), pt = loom.getPatternSlot().getItem();
		maxPatterns = b.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY).layers().size() >= 6;
		if (maxPatterns) result = null;
		if (!ItemStack.matches(b, banner) || !ItemStack.matches(d, dye) || !ItemStack.matches(pt, pattern)) {
			display = !b.isEmpty() && !d.isEmpty() && !maxPatterns && !loom.getSelectablePatterns().isEmpty();
		}
		if (startRow >= rows()) startRow = 0;
		banner = b.copy();
		dye = d.copy();
		pattern = pt.copy();
	}
}
