package com.yeyito.backrooms.client.sound;

import com.yeyito.backrooms.Backrooms;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;

/**
 * The mod's own UI sounds (assets/backrooms/sounds/ui, made by tools/uisounds/gen.py): a plastic switch, a rocker
 * switch, paper sliding on a desk, keyboard keys, a page flip. They play like vanilla's button click (UI category,
 * volume 0.25), whose level the files are matched against. Client-only events: they live in sounds.json, not the
 * registry. Vanilla's ui.button.click is replaced with SELECT in assets/minecraft/sounds.json, so leftover vanilla
 * widgets click the same way.
 */
public final class UiSounds {
	public static final Identifier HOVER = id("ui.hover");
	public static final Identifier SELECT = id("ui.select");
	public static final Identifier TOGGLE = id("ui.toggle");
	public static final Identifier DRILL = id("ui.drill");
	public static final Identifier BACK = id("ui.back");
	public static final Identifier TYPE = id("ui.type");
	public static final Identifier PICKUP = id("ui.pickup");
	public static final Identifier PLACE = id("ui.place");
	public static final Identifier TAB = id("ui.tab");

	private static long lastHover;
	private static ItemStack lastCarried = ItemStack.EMPTY;

	private UiSounds() {}

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, path);
	}

	public static void play(Identifier sound) {
		Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(sound, SoundSource.UI, 0.25f, 1.0f,
				SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, 0.0, 0.0, 0.0, true));
	}

	/** The hover tick; a fast sweep over a list ticks at most every 35 ms instead of buzzing. */
	public static void hover() {
		long now = Util.getMillis();
		if (now - lastHover < 35) return;
		lastHover = now;
		play(HOVER);
	}

	/** Every client tick: picking a stack up onto the cursor or setting it down, in any container screen. */
	public static void tick(Minecraft mc) {
		ItemStack carried = mc.gui.screen() instanceof AbstractContainerScreen<?> s ? s.getMenu().getCarried() : ItemStack.EMPTY;
		if (mc.gui.screen() instanceof AbstractContainerScreen<?>) {
			if (lastCarried.isEmpty() && !carried.isEmpty()) play(PICKUP);
			else if (!lastCarried.isEmpty() && (carried.isEmpty() || carried.getCount() < lastCarried.getCount()
					|| !ItemStack.isSameItemSameComponents(carried, lastCarried))) play(PLACE);
		}
		lastCarried = carried.copy();
	}
}
