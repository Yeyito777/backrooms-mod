package com.yeyito.backrooms.client.menu;

import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screens.options.ChatOptionsScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.SkinCustomizationScreen;
import net.minecraft.client.gui.screens.options.SoundOptionsScreen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.client.gui.screens.options.controls.ControlsScreen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;

/**
 * The Options drill-down shared by the title screen and the pause menu (design/titlescreen/menus/4-options.png,
 * design/pause/2-options.png). Video and Sound open as option columns; the rest open vanilla's screens.
 */
public final class OptionsColumns {
	private OptionsColumns() {}

	public static MenuColumn categories(Screen parent, Runnable back) {
		Minecraft mc = Minecraft.getInstance();
		Options o = mc.options;
		return new MenuColumn().dimsBackground().onClose(o::save)
				.add(MenuItem.drill(Component.translatable("menu.backrooms.video"), () -> video(parent)))
				.add(MenuItem.drill(Component.translatable("menu.backrooms.sound"), () -> sound(parent)))
				.add(open(Component.translatable("menu.backrooms.controls"), () -> new ControlsScreen(parent, o)))
				.add(open(Component.translatable("menu.backrooms.language"), () -> new LanguageSelectScreen(parent, o, mc.getLanguageManager())))
				.add(open(Component.translatable("menu.backrooms.chat"), () -> new ChatOptionsScreen(parent, o)))
				.add(open(Component.translatable("menu.backrooms.skin"), () -> new SkinCustomizationScreen(parent, o)))
				.add(open(Component.translatable("menu.backrooms.resource_packs"), () -> new PackSelectionScreen(mc.getResourcePackRepository(), repo -> {
					o.updateResourcePacks(repo);
					mc.gui.setScreen(parent);
				}, mc.getResourcePackDirectory(), Component.translatable("resourcePack.title"))))
				.add(open(Component.translatable("menu.backrooms.accessibility"), () -> new AccessibilityOptionsScreen(parent, o)))
				.add(MenuItem.action(Component.translatable("gui.back"), back).gap(7));
	}

	private static MenuColumn video(Screen parent) {
		Minecraft mc = Minecraft.getInstance();
		Options o = mc.options;
		return new MenuColumn().width(230)
				.add(MenuItem.option(o.gamma()))
				.add(MenuItem.option(o.renderDistance()))
				.add(MenuItem.option(o.framerateLimit()))
				.add(MenuItem.option(o.fov()))
				.add(MenuItem.option(o.graphicsPreset()))
				.add(MenuItem.option(o.bobView()))
				.add(MenuItem.option(o.fullscreen()))
				.add(open(Component.translatable("options.backrooms.more"), () -> new VideoSettingsScreen(parent, mc, o)).gap(7));
	}

	private static MenuColumn sound(Screen parent) {
		Minecraft mc = Minecraft.getInstance();
		Options o = mc.options;
		MenuColumn col = new MenuColumn().width(230);
		for (SoundSource s : SoundSource.values()) col.add(MenuItem.option(o.getSoundSourceOptionInstance(s)));
		return col.add(open(Component.translatable("options.backrooms.more"), () -> new SoundOptionsScreen(parent, o)).gap(7));
	}

	private static MenuItem open(Component label, Supplier<Screen> screen) {
		return MenuItem.action(label, () -> Minecraft.getInstance().gui.setScreen(screen.get()));
	}
}
