package com.yeyito.backrooms.client.hud;

import com.yeyito.backrooms.client.rarity.RarityRender;
import com.yeyito.backrooms.item.LootRarity;
import com.yeyito.backrooms.player.Vitals;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

/** Drawing for HUD B (design/tools/hud.py hotbar_dark, sanity_bar, thirst). */
public final class DarkHud {
	private static final int GOLD = 0xFFC8AA6E, GOLD_D = 0xFF4A402C, EDGE = 0xFF222120, SANITY = 0xFF8E6CE8;
	private static final int PANEL = 0xCD060607;
	private static final Identifier HOTBAR = Identifier.withDefaultNamespace("hud/hotbar");
	private static final Identifier SELECTION = Identifier.withDefaultNamespace("hud/hotbar_selection");
	private static final Identifier OFFHAND_LEFT = Identifier.withDefaultNamespace("hud/hotbar_offhand_left");
	private static final Identifier OFFHAND_RIGHT = Identifier.withDefaultNamespace("hud/hotbar_offhand_right");
	private static final Identifier THIRST_FULL = Identifier.fromNamespaceAndPath("backrooms", "hud/thirst_full");
	private static final Identifier THIRST_HALF = Identifier.fromNamespaceAndPath("backrooms", "hud/thirst_half");
	private static final Identifier THIRST_EMPTY = Identifier.fromNamespaceAndPath("backrooms", "hud/thirst_empty");

	private DarkHud() {}

	private static void ring(GuiGraphicsExtractor g, int x, int y, int w, int h, int col) {
		g.fill(x, y, x + w, y + 1, col);
		g.fill(x, y + h - 1, x + w, y + h, col);
		g.fill(x, y + 1, x + 1, y + h - 1, col);
		g.fill(x + w - 1, y + 1, x + w, y + h - 1, col);
	}

	/** Replaces a vanilla hotbar sprite; false = not ours, draw vanilla's. */
	public static boolean hotbarSprite(GuiGraphicsExtractor g, Identifier sprite, int x, int y, int w, int h) {
		Player player = Minecraft.getInstance().player;
		if (sprite.equals(HOTBAR)) {
			g.fill(x, y, x + 182, y + 22, PANEL);
			ring(g, x, y, 182, 22, 0xFF000000);
			ring(g, x + 1, y + 1, 180, 20, GOLD_D);
			for (int i = 1; i < 9; i++) g.fill(x + 1 + i * 20, y + 2, x + 2 + i * 20, y + 20, EDGE);
			if (player != null) {
				for (int i = 0; i < 9; i++) tint(g, player.getInventory().getItem(i), x + 3 + i * 20, y + 3);
			}
			return true;
		}
		if (sprite.equals(SELECTION)) {
			ring(g, x, y, 24, 24, 0xFF000000);
			ring(g, x + 1, y + 1, 22, 22, GOLD);
			int stud = 0xFFDECBA5;
			g.fill(x + 1, y + 1, x + 2, y + 2, stud);
			g.fill(x + 22, y + 1, x + 23, y + 2, stud);
			g.fill(x + 1, y + 22, x + 2, y + 23, stud);
			g.fill(x + 22, y + 22, x + 23, y + 23, stud);
			return true;
		}
		if (sprite.equals(OFFHAND_LEFT) || sprite.equals(OFFHAND_RIGHT)) {
			// vanilla's 29 x 24 sprite holds a 22 x 22 slot: left one at x+0, right one at x+7 (y+1)
			int sx = sprite.equals(OFFHAND_LEFT) ? x : x + 7, sy = y + 1;
			g.fill(sx, sy, sx + 22, sy + 22, PANEL);
			ring(g, sx, sy, 22, 22, 0xFF000000);
			ring(g, sx + 1, sy + 1, 20, 20, GOLD_D);
			if (player != null) tint(g, player.getOffhandItem(), sx + 3, sy + 3);
			return true;
		}
		return false;
	}

	private static void tint(GuiGraphicsExtractor g, net.minecraft.world.item.ItemStack stack, int x, int y) {
		if (stack.isEmpty()) return;
		LootRarity r = LootRarity.of(stack);
		if (r != LootRarity.COMMON) RarityRender.slotTint(g, x, y, r);
	}

	/** Thin purple bar in the XP bar's place, ticks every 10%. */
	public static void sanityBar(GuiGraphicsExtractor g, Player player, int x, int y) {
		int w = 182;
		g.fill(x, y, x + w, y + 5, 0xE6000000);
		ring(g, x, y, w, 5, GOLD_D);
		int f = Math.round((w - 2) * Vitals.sanity(player));
		if (f > 0) g.fillGradient(x + 1, y + 1, x + 1 + f, y + 4, mul(SANITY, 1.15f), mul(SANITY, 0.55f));
		for (int t = 1; t < 10; t++) g.fill(x + t * w / 10, y + 1, x + t * w / 10 + 1, y + 2, 0xA0000000);
	}

	/** Ten drops filling from the right like hunger; thirst is in halves (0-20). */
	public static void thirst(GuiGraphicsExtractor g, Player player, int xRight, int y) {
		int val = Vitals.thirst(player);
		for (int i = 0; i < 10; i++) {
			int x = xRight - 9 - i * 8;
			Identifier s = val >= (i + 1) * 2 ? THIRST_FULL : val == i * 2 + 1 ? THIRST_HALF : THIRST_EMPTY;
			g.blitSprite(RenderPipelines.GUI_TEXTURED, s, x, y, 9, 9);
		}
	}

	private static int mul(int c, float k) {
		int r = Math.min(255, (int) ((c >> 16 & 255) * k)), gg = Math.min(255, (int) ((c >> 8 & 255) * k)), b = Math.min(255, (int) ((c & 255) * k));
		return (c & 0xFF000000) | r << 16 | gg << 8 | b;
	}
}
