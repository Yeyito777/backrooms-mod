package com.yeyito.backrooms.client.inventory;

import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Treatment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import static com.yeyito.backrooms.client.inventory.Draw.*;
import static com.yeyito.backrooms.inventory.DollLayout.*;

/** Fitting a peg leg takes about two seconds: a strap-up bar fills on the card's line, then the server fits it. */
final class PegFit {
	static final long TIME = 2000;
	private static @Nullable BodyPart part;
	private static ItemStack stack = ItemStack.EMPTY;
	private static long start, seen;

	private PegFit() {}

	static void begin(BodyPart bp, ItemStack s) {
		part = bp;
		stack = s.copyWithCount(1);
		start = seen = Util.getMillis();
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.WOOD_HIT, 0.9f, 0.6f));
	}

	static boolean busy() {
		return part != null;
	}

	/** In place of the card's line while fitting; sends the fit when the bar is full. A fit left behind by a closed screen is dropped. */
	static void draw(GuiGraphicsExtractor g, Font f, DollPalette p, BodyPart shown) {
		if (part == null) return;
		long now = Util.getMillis();
		// the card stopped being drawn (screen closed, another tab) for a while, or another part is shown: dropped;
		// a slow frame or a lag spike is not leaving
		if (now - seen > 1500 || shown != part) {
			part = null;
			return;
		}
		seen = now;
		float t = Math.min(1, (now - start) / (float) TIME);
		text(g, f, "Fitting the peg", INNER_X, HealthCard.LINE_Y, p.tan());
		int bx = INNER_X + f.width("Fitting the peg") + 6;
		bar(g, p, bx, HealthCard.LINE_Y + 2, INNER_X + INNER_W - bx, t, p.gold(), 4);
		if (t >= 1) {
			HealthCard.send(part, Treatment.FIT, stack, 1, 0);
			part = null;
		}
	}
}
