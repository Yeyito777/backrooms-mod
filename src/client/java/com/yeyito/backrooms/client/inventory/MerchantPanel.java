package com.yeyito.backrooms.client.inventory;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import com.yeyito.backrooms.inventory.StationLayout;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundSelectTradePacket;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

/**
 * Villager and wandering trader: the trades as a list on the left (six rows, scrolls), the trader's experience as a
 * thin bar on the right over the two payment slots, the arrow and the result. Picking a trade fills the payment
 * slots from your inventory, like vanilla. No title or level line; hovering the bar names the level.
 */
final class MerchantPanel extends StationPanel {
	static final int RW = 88, RH = 20, VISIBLE = 6, SX = 91, SW = 5, SH = VISIBLE * RH, XP_X = 112, XP_Y = 40, XP_W = 100;
	private final MerchantMenu merchant;
	private int shopItem, scrollOff;
	private boolean dragging;

	MerchantPanel(PaperDollScreen screen, AbstractContainerMenu menu) {
		super(screen, menu, StationLayout.Kind.MERCHANT);
		this.merchant = (MerchantMenu) menu;
	}

	private int maxScroll() {
		return Math.max(0, merchant.getOffers().size() - VISIBLE);
	}

	/** Tests: centre of the row showing offer i (on screen), box-relative; the selected offer. */
	public int[] rowCenter(int i) {
		return new int[]{x(RW / 2), y((i - scrollOff) * RH + RH / 2)};
	}

	public int selected() {
		return shopItem;
	}

	public int scrollOff() {
		return scrollOff;
	}

	@Override
	void draw(GuiGraphicsExtractor g, Font font, DollPalette p, int mx, int my, float a) {
		MerchantOffers offers = merchant.getOffers();
		for (int r = 0; r < VISIBLE; r++) {
			int i = scrollOff + r, rx = x(0), ry = y(r * RH);
			if (i >= offers.size()) {
				g.fill(rx, ry + 1, rx + RW, ry + RH - 1, Draw.alpha(p.slotBg(), 120));
				Draw.ring(g, rx, ry + 1, RW, RH - 2, 0xFF141312);
				continue;
			}
			MerchantOffer offer = offers.get(i);
			boolean over = in(mx, my, rx, ry + 1, RW, RH - 2);
			button(g, p, rx, ry + 1, RW, RH - 2, true, over, i == shopItem);
			if (over) hand(g);
			int iy = ry + 2;
			ItemStack base = offer.getBaseCostA(), costA = offer.getCostA(), costB = offer.getCostB();
			g.fakeItem(costA, rx + 4, iy);
			if (base.getCount() == costA.getCount()) {
				g.itemDecorations(font, costA, rx + 4, iy);
			} else {
				g.itemDecorations(font, base, rx + 4, iy, base.getCount() == 1 ? "1" : null);
				g.itemDecorations(font, costA, rx + 4 + 14, iy, costA.getCount() == 1 ? "1" : null);
				g.nextStratum();
				g.fill(rx + 4 + 7, iy + 12, rx + 4 + 16, iy + 13, 0xFFE04B3B);
			}
			if (!costB.isEmpty()) {
				g.fakeItem(costB, rx + 32, iy);
				g.itemDecorations(font, costB, rx + 32, iy);
			}
			smallArrow(g, rx + 53, iy + 4, offer.isOutOfStock() ? ERROR : p.tanDark());
			g.fakeItem(offer.getResult(), rx + 66, iy);
			g.itemDecorations(font, offer.getResult(), rx + 66, iy);
			if (offer.isOutOfStock()) g.fill(rx + 1, ry + 2, rx + RW - 1, ry + RH - 2, 0x90000000);
		}
		int max = maxScroll();
		boolean hot = dragging || in(mx, my, x(SX), y(0), SW, SH);
		if (hot && max > 0) g.requestCursor(dragging ? CursorTypes.RESIZE_NS : CursorTypes.POINTING_HAND);
		scrollbar(g, p, x(SX), y(0), SW, SH, max > 0 ? (float) scrollOff / max : 0, 27, max > 0, hot);

		if (!offers.isEmpty() && shopItem < offers.size()) {
			MerchantOffer offer = offers.get(shopItem);
			if (merchant.showProgressBar()) xpBar(g, p);
			arrow(g, p, x(162), y(58), merchant.getSlot(2).hasItem() ? 1 : 0, p.gold());
			if (offer.isOutOfStock()) cross(g, x(173), y(66));
		} else {
			arrow(g, p, x(162), y(58), 0, p.gold());
		}
		resultSlot(g, p, x(194), y(58));
	}

	private static void smallArrow(GuiGraphicsExtractor g, int x, int y, int col) {
		g.fill(x, y + 3, x + 6, y + 5, col);
		for (int i = 0; i < 4; i++) g.fill(x + 6 + i, y + i, x + 7 + i, y + 8 - i, col);
	}

	private void xpBar(GuiGraphicsExtractor g, DollPalette p) {
		int level = merchant.getTraderLevel(), xp = merchant.getTraderXp();
		if (level >= 5) {
			Draw.bar(g, p, x(XP_X), y(XP_Y), XP_W, 1, DollPalette.GOOD, 2);
			return;
		}
		int min = VillagerData.getMinXpPerLevel(level);
		float frac = 0, future = 0;
		if (xp >= min && VillagerData.canLevelUp(level)) {
			float span = VillagerData.getMaxXpPerLevel(level) - min;
			frac = Math.min(1, (xp - min) / span);
			future = Math.min(1 - frac, merchant.getFutureTraderXp() / span);
		}
		Draw.bar(g, p, x(XP_X), y(XP_Y), XP_W, frac, DollPalette.GOOD, 2);
		if (future > 0) {
			int fx = x(XP_X) + (int) (XP_W * frac);
			g.fill(fx, y(XP_Y), fx + Math.max(1, (int) (XP_W * future)), y(XP_Y) + 2, 0xFFB9F09A);
		}
	}

	@Override
	void tooltips(GuiGraphicsExtractor g, Font font, int mx, int my, int sx, int sy) {
		MerchantOffers offers = merchant.getOffers();
		if (merchant.showProgressBar() && in(mx, my, x(XP_X) - 1, y(XP_Y) - 3, XP_W + 2, 8)) {
			int level = merchant.getTraderLevel();
			if (level > 0 && level <= 5) g.setTooltipForNextFrame(font, Component.translatable("merchant.level." + level), sx, sy);
			return;
		}
		if (!offers.isEmpty() && shopItem < offers.size() && offers.get(shopItem).isOutOfStock() && merchant.canRestock()
				&& in(mx, my, x(162), y(56), 24, 20)) {
			g.setTooltipForNextFrame(font, Component.translatable("merchant.deprecated"), sx, sy);
			return;
		}
		for (int r = 0; r < VISIBLE; r++) {
			int i = scrollOff + r;
			if (i >= offers.size()) break;
			int rx = x(0), ry = y(r * RH);
			if (!in(mx, my, rx, ry + 1, RW, RH - 2)) continue;
			MerchantOffer offer = offers.get(i);
			ItemStack item = mx < rx + 24 ? offer.getCostA() : mx >= rx + 30 && mx < rx + 50 ? offer.getCostB() : mx >= rx + 64 ? offer.getResult() : ItemStack.EMPTY;
			if (!item.isEmpty()) g.setTooltipForNextFrame(font, item, sx, sy);
			return;
		}
	}

	@Override
	boolean mouseClicked(double mx, double my, int button) {
		MerchantOffers offers = merchant.getOffers();
		for (int r = 0; r < VISIBLE; r++) {
			int i = scrollOff + r;
			if (i >= offers.size()) break;
			if (in(mx, my, x(0), y(r * RH) + 1, RW, RH - 2)) {
				shopItem = i;
				merchant.setSelectionHint(i);
				merchant.tryMoveItems(i);
				mc.getConnection().send(new ServerboundSelectTradePacket(i));
				click();
				return true;
			}
		}
		if (maxScroll() > 0 && in(mx, my, x(SX), y(0), SW, SH)) {
			dragging = true;
			mouseDragged(mx, my);
			return true;
		}
		return false;
	}

	@Override
	boolean mouseDragged(double mx, double my) {
		if (!dragging) return false;
		float t = Mth.clamp((float) (my - y(0) - 13.5) / (SH - 27), 0, 1);
		scrollOff = Math.round(t * maxScroll());
		return true;
	}

	@Override
	void mouseReleased() {
		dragging = false;
	}

	@Override
	boolean mouseScrolled(double mx, double my, double dy) {
		if (!in(mx, my, x(0), y(0), SX + SW, SH)) return false;
		scrollOff = Mth.clamp(scrollOff - (int) Math.signum(dy), 0, maxScroll());
		return true;
	}
}
