package com.yeyito.backrooms.client.menu;

import com.yeyito.backrooms.client.mixin.OptionsSubScreenAccessor;
import java.util.Map;
import java.util.function.BiFunction;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.debug.DebugOptionsScreen;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screens.options.ChatOptionsScreen;
import net.minecraft.client.gui.screens.options.FontOptionsScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.MouseSettingsScreen;
import net.minecraft.client.gui.screens.options.OnlineOptionsScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.options.SkinCustomizationScreen;
import net.minecraft.client.gui.screens.options.SoundOptionsScreen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.client.gui.screens.options.controls.ControlsScreen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import org.jspecify.annotations.Nullable;

/** Vanilla's options screens, wherever they are opened from, become our option columns (GuiMixin). */
public final class OptionsScreens {
	private OptionsScreens() {}

	private interface Column extends BiFunction<Screen, Runnable, MenuColumn> {}

	private static final Map<Class<?>, Column> COLUMNS = Map.ofEntries(
			Map.entry(OptionsScreen.class, OptionsColumns::categories),
			Map.entry(VideoSettingsScreen.class, (s, back) -> OptionsColumns.video(back)),
			Map.entry(SoundOptionsScreen.class, (s, back) -> OptionsColumns.sound(back)),
			Map.entry(ControlsScreen.class, (s, back) -> OptionsColumns.controls(back)),
			Map.entry(MouseSettingsScreen.class, (s, back) -> OptionsColumns.mouse(back)),
			Map.entry(KeyBindsScreen.class, (s, back) -> OptionsColumns.keyBinds(back)),
			Map.entry(LanguageSelectScreen.class, (s, back) -> OptionsColumns.language(back)),
			Map.entry(FontOptionsScreen.class, (s, back) -> OptionsColumns.font(back)),
			Map.entry(ChatOptionsScreen.class, (s, back) -> OptionsColumns.chat(back)),
			Map.entry(SkinCustomizationScreen.class, (s, back) -> OptionsColumns.skin(back)),
			Map.entry(AccessibilityOptionsScreen.class, (s, back) -> OptionsColumns.accessibility(back)),
			Map.entry(OnlineOptionsScreen.class, (s, back) -> OptionsColumns.online(back)),
			Map.entry(DebugOptionsScreen.class, (s, back) -> OptionsColumns.debug(back)));

	/** The column screen standing in for this vanilla options screen, or null when it isn't one. */
	public static @Nullable Screen replace(@Nullable Screen screen) {
		if (screen == null) return null;
		Column column = COLUMNS.get(screen.getClass());
		if (column == null) return null;
		Screen last = screen instanceof OptionsScreen o ? o.getLastScreen()
				: screen instanceof OptionsSubScreenAccessor sub ? sub.backrooms$lastScreen() : null;
		return new OptionsHostScreen(last, screen.getTitle(), column);
	}
}
