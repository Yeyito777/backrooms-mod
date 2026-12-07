package com.yeyito.backrooms.client.inventory;

import com.yeyito.backrooms.inventory.StationLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.EnchantmentNames;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.object.book.BookModel;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

/**
 * Enchanting table: the floating book over the item and lapis slots, three offer rows (lapis pips, the table's
 * glyphs, the level cost). Hovering a row names the clue and what it costs, like vanilla.
 */
final class EnchantingPanel extends StationPanel {
	private static final Identifier BOOK = Identifier.withDefaultNamespace("textures/entity/enchantment/enchanting_table_book.png");
	private static final int BX = 60, BY = 14, BW = 108, BH = 17, STEP = 19;
	private static final int LAPIS = 0xFF3F6BD8;
	private final EnchantmentMenu ench;
	private final RandomSource random = RandomSource.create();
	private BookModel book;
	private float flip, oFlip, flipT, flipA, open, oOpen;
	private ItemStack last = ItemStack.EMPTY;

	EnchantingPanel(PaperDollScreen screen, AbstractContainerMenu menu) {
		super(screen, menu, StationLayout.Kind.ENCHANTING);
		this.ench = (EnchantmentMenu) menu;
	}

	@Override
	void init(int left, int top) {
		book = new BookModel(mc.getEntityModels().bakeLayer(ModelLayers.BOOK));
	}

	private boolean affordable(int i) {
		int cost = ench.costs[i];
		return cost > 0 && (mc.player.hasInfiniteMaterials() || ench.getGoldCount() >= i + 1 && mc.player.experienceLevel >= cost);
	}

	/** Tests: centre of offer row i, box-relative. */
	public int[] rowCenter(int i) {
		return new int[]{x(BX + BW / 2), y(BY + i * STEP + BH / 2)};
	}

	@Override
	void draw(GuiGraphicsExtractor g, Font font, DollPalette p, int mx, int my, float a) {
		EnchantmentNames.getInstance().initSeed(ench.getEnchantmentSeed());
		for (int i = 0; i < 3; i++) {
			int bx = x(BX), by = y(BY + i * STEP), cost = ench.costs[i];
			boolean ok = affordable(i), over = ok && in(mx, my, bx, by, BW, BH);
			button(g, p, bx, by, BW, BH, cost > 0, over, false);
			if (cost == 0) continue;
			if (over) hand(g);
			for (int k = 0; k <= i; k++) {
				int px = bx + 4 + k * 4, py = by + 7;
				g.fill(px, py, px + 3, py + 3, ok || ench.getGoldCount() > k ? LAPIS : 0xFF1E2438);
			}
			String costText = String.valueOf(cost);
			int textW = 86 - font.width(costText);
			FormattedText name = EnchantmentNames.getInstance().getRandomName(font, textW);
			g.textWithWordWrap(font, name, bx + 18, by + 1, textW, over ? p.tan() : ok ? p.tanDark() : 0xFF3A3631, false);
			Draw.rtext(g, font, costText, bx + BW - 3, by + 5, ok ? (over ? 0xFFFFFFFF : p.gold()) : 0xFF6A4038);
		}
	}

	@Override
	void drawAbsolute(GuiGraphicsExtractor g, int left, int top, int mouseX, int mouseY, float a) {
		if (book == null) return;
		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		int x0 = left + x(14), y0 = top + y(14);
		g.book(book, BOOK, 40.0f, Mth.lerp(pt, oOpen, open), Mth.lerp(pt, oFlip, flip), x0, y0, x0 + 38, y0 + 31);
	}

	@Override
	void tooltips(GuiGraphicsExtractor g, Font font, int mx, int my, int sx, int sy) {
		boolean infinite = mc.player.hasInfiniteMaterials();
		int gold = ench.getGoldCount();
		for (int i = 0; i < 3; i++) {
			int minLevel = ench.costs[i];
			Optional<Holder.Reference<Enchantment>> e = mc.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(ench.enchantClue[i]);
			if (e.isEmpty() || minLevel <= 0 || ench.levelClue[i] < 0) continue;
			if (!in(mx, my, x(BX), y(BY + i * STEP), BW, BH)) continue;
			int lapis = i + 1;
			List<Component> lines = new ArrayList<>();
			lines.add(Component.translatable("container.enchant.clue", Enchantment.getFullname(e.get(), ench.levelClue[i])).withStyle(ChatFormatting.WHITE));
			if (!infinite) {
				lines.add(CommonComponents.EMPTY);
				if (mc.player.experienceLevel < minLevel) {
					lines.add(Component.translatable("container.enchant.level.requirement", minLevel).withStyle(ChatFormatting.RED));
				} else {
					lines.add((lapis == 1 ? Component.translatable("container.enchant.lapis.one") : Component.translatable("container.enchant.lapis.many", lapis))
							.withStyle(gold >= lapis ? ChatFormatting.GRAY : ChatFormatting.RED));
					lines.add((lapis == 1 ? Component.translatable("container.enchant.level.one") : Component.translatable("container.enchant.level.many", lapis))
							.withStyle(ChatFormatting.GRAY));
				}
			}
			g.setComponentTooltipForNextFrame(font, lines, sx, sy);
			return;
		}
	}

	@Override
	boolean mouseClicked(double mx, double my, int button) {
		for (int i = 0; i < 3; i++) {
			if (in(mx, my, x(BX), y(BY + i * STEP), BW, BH) && ench.clickMenuButton(mc.player, i)) {
				mc.gameMode.handleInventoryButtonClick(ench.containerId, i);
				return true;
			}
		}
		return false;
	}

	@Override
	void tick() {
		mc.player.experienceDisplayStartTick = mc.player.tickCount;
		ItemStack current = ench.getSlot(0).getItem();
		if (!ItemStack.matches(current, last)) {
			last = current;
			do {
				flipT += random.nextInt(4) - random.nextInt(4);
			} while (flip <= flipT + 1.0f && flip >= flipT - 1.0f);
		}
		oFlip = flip;
		oOpen = open;
		boolean shouldOpen = false;
		for (int i = 0; i < 3; i++) shouldOpen |= ench.costs[i] != 0;
		open = Mth.clamp(open + (shouldOpen ? 0.2f : -0.2f), 0, 1);
		float diff = Mth.clamp((flipT - flip) * 0.4f, -0.2f, 0.2f);
		flipA += (diff - flipA) * 0.9f;
		flip += flipA;
	}
}
