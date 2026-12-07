package com.yeyito.backrooms.client.menu;

import com.mojang.authlib.services.FriendsService.ResultCode;
import com.mojang.blaze3d.platform.MacosUtil;
import com.mojang.blaze3d.platform.Monitor;
import com.mojang.blaze3d.platform.VideoMode;
import com.mojang.blaze3d.platform.Window;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.TextureFilteringMethod;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.debug.DebugEntryCategory;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.client.gui.components.debug.DebugScreenEntryStatus;
import net.minecraft.client.gui.components.debug.DebugScreenProfile;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OnlineOptionsScreen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.client.gui.screens.social.PlayerSocialManager;
import net.minecraft.client.resources.language.LanguageInfo;
import net.minecraft.client.resources.language.LanguageManager;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.flag.FeatureFlags;
import org.jspecify.annotations.Nullable;

/**
 * The Options drill-down shared by the title screen and the pause menu (design/titlescreen/menus/4-options.png,
 * design/pause/2-options.png), and every options sub-screen as a text column: Video and Sound (with their More...),
 * Controls (Mouse, Key Binds), Language, Chat, Skin, Accessibility, Online, and the debug overlay's options.
 * Only Resource Packs opens a screen of its own. Vanilla's options screens opened from anywhere else land here too
 * (GuiMixin -> OptionsHostScreen).
 */
public final class OptionsColumns {
	private OptionsColumns() {}

	private static Minecraft mc() {
		return Minecraft.getInstance();
	}

	private static Options o() {
		return mc().options;
	}

	public static MenuColumn categories(Screen parent, Runnable back) {
		Minecraft mc = mc();
		Options o = mc.options;
		return new MenuColumn().dimsBackground().tall().onClose(o::save)
				.add(MenuItem.drill(Component.translatable("menu.backrooms.video"), () -> video(null)))
				.add(MenuItem.drill(Component.translatable("menu.backrooms.sound"), () -> sound(null)))
				.add(MenuItem.drill(Component.translatable("menu.backrooms.controls"), () -> controls(null)))
				.add(MenuItem.drill(Component.translatable("menu.backrooms.language"), () -> language(null)))
				.add(MenuItem.drill(Component.translatable("menu.backrooms.chat"), () -> chat(null)))
				.add(MenuItem.drill(Component.translatable("menu.backrooms.skin"), () -> skin(null)))
				.add(open(Component.translatable("menu.backrooms.resource_packs"), () -> new PackSelectionScreen(mc.getResourcePackRepository(), repo -> {
					o.updateResourcePacks(repo);
					mc.gui.setScreen(parent);
				}, mc.getResourcePackDirectory(), Component.translatable("resourcePack.title"))))
				.add(MenuItem.drill(Component.translatable("menu.backrooms.accessibility"), () -> accessibility(null)))
				.add(MenuItem.drill(Component.translatable("menu.backrooms.online"), () -> online(null)))
				.add(MenuItem.action(Component.translatable("gui.back"), back).gap(7));
	}

	private static MenuColumn options(int width, OptionInstance<?>... options) {
		MenuColumn col = new MenuColumn().width(width).tall();
		for (OptionInstance<?> op : options) col.add(MenuItem.option(op));
		return col;
	}

	/** Back at the end of a column that is the root of OptionsHostScreen. */
	private static MenuColumn withBack(MenuColumn col, @Nullable Runnable back) {
		return back == null ? col : col.add(MenuItem.action(Component.translatable("gui.back"), back).gap(7));
	}

	// ---------- Video ----------
	public static MenuColumn video(@Nullable Runnable back) {
		Options o = o();
		MenuColumn col = new MenuColumn().width(230).tall()
				.add(MenuItem.option(o.gamma()))
				.add(MenuItem.option(o.renderDistance()))
				.add(MenuItem.option(o.framerateLimit()))
				.add(MenuItem.option(o.fov()))
				.add(MenuItem.option(o.graphicsPreset()))
				.add(MenuItem.option(o.bobView()))
				.add(MenuItem.option(o.fullscreen()))
				.add(MenuItem.drill(Component.translatable("options.backrooms.more"), OptionsColumns::videoMore).gap(7));
		return withBack(col, back);
	}

	private static MenuColumn videoMore() {
		return new MenuColumn()
				.add(MenuItem.drill(Component.translatable("options.video.display.header"), OptionsColumns::videoDisplay))
				.add(MenuItem.drill(Component.translatable("options.video.quality.header"), OptionsColumns::videoQuality))
				.add(MenuItem.drill(Component.translatable("options.video.preferences.header"), OptionsColumns::videoPreferences));
	}

	private static MenuColumn videoDisplay() {
		Options o = o();
		Window window = mc().getWindow();
		Monitor monitor = window.findBestMonitor();
		int initial = monitor == null ? -1 : window.getPreferredFullscreenVideoMode().map(monitor::indexOfMode).orElse(-1);
		// vanilla builds this one inside VideoSettingsScreen
		OptionInstance<Integer> mode = new OptionInstance<>("options.fullscreen.exclusive.mode", OptionInstance.noTooltip(), (caption, value) -> {
			if (monitor == null) return Component.translatable("options.fullscreen.unavailable");
			if (value == -1) return Options.genericValueLabel(caption, Component.translatable("options.fullscreen.current"));
			VideoMode m = monitor.mode(value);
			return Options.genericValueLabel(caption, Component.translatable("options.fullscreen.entry",
					m.getWidth(), m.getHeight(), m.refreshRateLabel(), m.getRedBits() + m.getGreenBits() + m.getBlueBits()));
		}, new OptionInstance.IntRange(-1, monitor != null ? monitor.modeCount() - 1 : -1), initial, value -> {
			if (monitor != null) window.setPreferredFullscreenVideoMode(value == -1 ? Optional.empty() : Optional.of(monitor.mode(value)));
		});
		List<OptionInstance<?>> list = new ArrayList<>(List.of(o.framerateLimit(), o.enableVsync(), o.inactivityFpsLimit(), o.guiScale(),
				o.fullscreen(), o.exclusiveFullscreen(), mode, o.gamma(), o.preferredGraphicsBackend()));
		if (MacosUtil.IS_MACOS) list.add(o.macFullscreenMenuVisibility());
		MenuColumn col = options(230, list.toArray(OptionInstance[]::new));
		col.onClose(() -> mc().getWindow().changeFullscreenVideoMode());
		return col;
	}

	private static MenuColumn videoQuality() {
		Options o = o();
		int mip = o.mipmapLevels().get(), aniso = o.maxAnisotropyBit().get();
		TextureFilteringMethod filter = o.textureFiltering().get();
		MenuColumn col = new MenuColumn().width(230).tall().add(MenuItem.option(o.graphicsPreset()));
		for (OptionInstance<?> op : new OptionInstance<?>[]{o.biomeBlendRadius(), o.renderDistance(), o.prioritizeChunkUpdates(),
				o.simulationDistance(), o.ambientOcclusion(), o.cloudStatus(), o.particles(), o.mipmapLevels(), o.entityShadows(),
				o.entityDistanceScaling(), o.menuBackgroundBlurriness(), o.cloudRange(), o.cutoutLeaves(), o.improvedTransparency(),
				o.textureFiltering(), o.maxAnisotropyBit(), o.weatherRadius()}) {
			MenuItem item = MenuItem.option(op);
			if (op == o.maxAnisotropyBit()) item.enabledIf(() -> o.textureFiltering().get() == TextureFilteringMethod.ANISOTROPIC);
			col.add(item);
		}
		// like VideoSettingsScreen.removed(): texture changes reload once, on the way out
		return col.onClose(() -> {
			if (o.mipmapLevels().get() != mip || o.maxAnisotropyBit().get() != aniso || o.textureFiltering().get() != filter) {
				mc().updateMaxMipLevel(o.mipmapLevels().get());
				mc().delayTextureReload();
			}
		});
	}

	private static MenuColumn videoPreferences() {
		Options o = o();
		return options(230, o.showAutosaveIndicator(), o.vignette(), o.attackIndicator(), o.chunkSectionFadeInTime());
	}

	// ---------- Sound ----------
	public static MenuColumn sound(@Nullable Runnable back) {
		Options o = o();
		MenuColumn col = new MenuColumn().width(230).tall();
		for (SoundSource s : SoundSource.values()) col.add(MenuItem.option(o.getSoundSourceOptionInstance(s)));
		col.add(MenuItem.drill(Component.translatable("options.backrooms.more"), OptionsColumns::soundMore).gap(7));
		return withBack(col, back);
	}

	private static MenuColumn soundMore() {
		Options o = o();
		return options(230, o.soundDevice(), o.showSubtitles(), o.directionalAudio(), o.musicFrequency(), o.musicToast());
	}

	// ---------- Controls ----------
	public static MenuColumn controls(@Nullable Runnable back) {
		Options o = o();
		MenuColumn col = new MenuColumn().width(230).tall()
				.add(MenuItem.drill(Component.translatable("menu.backrooms.mouse"), () -> mouse(null)))
				.add(MenuItem.drill(Component.translatable("menu.backrooms.key_binds"), () -> keyBinds(null)));
		List<OptionInstance<?>> list = new ArrayList<>(List.of(o.toggleCrouch(), o.toggleSprint(), o.toggleAttack(), o.toggleUse(), o.autoJump(),
				o.sprintWindow(), o.quitShortcuts()));
		if (net.minecraft.client.input.InputQuirks.EMULATE_RIGHT_CLICK_WITH_CTRL_KEY) list.add(o.ctrlClickEmulatesRightClick());
		list.add(o.operatorItemsTab());
		for (int i = 0; i < list.size(); i++) col.add(MenuItem.option(list.get(i)).gap(i == 0 ? 7 : 0));
		return withBack(col, back);
	}

	public static MenuColumn mouse(@Nullable Runnable back) {
		Options o = o();
		return withBack(options(230, o.sensitivity(), o.mouseWheelSensitivity(), o.discreteMouseScroll(), o.invertMouseX(), o.invertMouseY(),
				o.allowCursorChanges()), back);
	}

	/** Key bind categories, in vanilla's order; each drills to its binds. */
	public static MenuColumn keyBinds(@Nullable Runnable back) {
		Options o = o();
		KeyMapping[] keys = o.keyMappings.clone();
		Arrays.sort(keys);
		MenuColumn col = new MenuColumn().width(90).tall();
		KeyMapping.Category previous = null;
		for (KeyMapping key : keys) {
			KeyMapping.Category cat = key.getCategory();
			if (cat == previous) continue;
			previous = cat;
			col.add(MenuItem.drill(cat.label(), () -> binds(cat)));
		}
		col.add(MenuItem.action(Component.translatable("menu.backrooms.reset_keys"), () -> {
			for (KeyMapping key : o.keyMappings) key.setKey(key.getDefaultKey());
			KeyMapping.resetMapping();
			o.save();
		}).gap(7).enabledIf(() -> {
			for (KeyMapping key : o.keyMappings) if (!key.isDefault()) return true;
			return false;
		}));
		return withBack(col, back);
	}

	private static MenuColumn binds(KeyMapping.Category category) {
		KeyMapping[] keys = o().keyMappings.clone();
		Arrays.sort(keys);
		MenuColumn col = new MenuColumn().width(250).tall();
		for (KeyMapping key : keys) if (key.getCategory() == category) col.add(MenuItem.bind(key));
		return col;
	}

	// ---------- Language ----------
	public static MenuColumn language(@Nullable Runnable back) {
		Minecraft mc = mc();
		LanguageManager languages = mc.getLanguageManager();
		MenuColumn col = new MenuColumn().width(220).tall();
		EditBox search = new EditBox(mc.font, 0, 0, 100, 12, Component.empty());
		search.setMaxLength(40);
		MenuItem searchRow = MenuItem.field(Component.translatable("menu.backrooms.search"), search, null);
		List<MenuItem> tail = new ArrayList<>();
		tail.add(MenuItem.drill(Component.translatable("menu.backrooms.font"), () -> font(null)).gap(7));
		if (back != null) tail.add(MenuItem.action(Component.translatable("gui.back"), back));
		Runnable fill = () -> {
			String q = search.getValue().toLowerCase(Locale.ROOT);
			col.items().clear();
			col.add(searchRow);
			boolean first = true;
			for (Map.Entry<String, LanguageInfo> e : languages.getLanguages().entrySet()) {
				LanguageInfo info = e.getValue();
				if (!q.isEmpty() && !info.name().toLowerCase(Locale.ROOT).contains(q) && !info.region().toLowerCase(Locale.ROOT).contains(q)) continue;
				String code = e.getKey();
				col.add(MenuItem.action(info.toComponent(), () -> pickLanguage(code))
						.right((g, font, x, y, hov) -> {
							if (code.equals(languages.getSelected())) g.fill(x + 214, y + 2, x + 218, y + 6, MenuStyle.LIT);
						})
						.gap(first ? 7 : 0));
				first = false;
			}
			for (MenuItem t : tail) col.add(t);
		};
		fill.run();
		search.setResponder(s -> fill.run());
		col.typeTo(searchRow);
		int selected = 0;
		for (int i = 0; i < col.items().size(); i++) {
			if (col.items().get(i).label.get().getString().equals(languageLabel(languages))) selected = i;
		}
		return col.startAt(selected);
	}

	private static String languageLabel(LanguageManager languages) {
		LanguageInfo info = languages.getLanguage(languages.getSelected());
		return info == null ? "" : info.toComponent().getString();
	}

	/** Same as vanilla's Done on the language list, at once. */
	private static void pickLanguage(String code) {
		Minecraft mc = mc();
		if (code.equals(mc.getLanguageManager().getSelected())) return;
		mc.getLanguageManager().setSelected(code);
		mc.options.languageCode = code;
		mc.reloadResourcePacks();
		mc.options.save();
	}

	public static MenuColumn font(@Nullable Runnable back) {
		Options o = o();
		return withBack(options(230, o.forceUnicodeFont(), o.japaneseGlyphVariants()), back);
	}

	// ---------- Chat, Skin, Accessibility ----------
	public static MenuColumn chat(@Nullable Runnable back) {
		Options o = o();
		MenuColumn col = new MenuColumn().width(230).tall();
		OptionInstance<?>[][] groups = {
				{o.chatVisibility(), o.chatColors(), o.chatLinks(), o.chatLinksPrompt()},
				{o.chatOpacity(), o.textBackgroundOpacity(), o.chatScale(), o.chatLineSpacing(), o.chatDelay(), o.chatWidth(),
						o.chatHeightFocused(), o.chatHeightUnfocused()},
				{o.narrator(), o.autoSuggestions(), o.hideMatchedNames(), o.reducedDebugInfo(), o.onlyShowSecureChat(), o.saveChatDrafts()}};
		groups(col, groups);
		return withBack(col, back);
	}

	private static void groups(MenuColumn col, OptionInstance<?>[][] groups) {
		Options o = o();
		for (int g = 0; g < groups.length; g++) {
			for (int i = 0; i < groups[g].length; i++) {
				OptionInstance<?> op = groups[g][i];
				MenuItem item = MenuItem.option(op).gap(g > 0 && i == 0 ? 7 : 0);
				if (op == o.narrator()) item.enabledIf(() -> mc().getNarrator().isActive());
				col.add(item);
			}
		}
	}

	public static MenuColumn skin(@Nullable Runnable back) {
		Options o = o();
		MenuColumn col = new MenuColumn().width(200).tall();
		for (PlayerModelPart part : PlayerModelPart.values()) {
			col.add(MenuItem.value(part.getName(), () -> onOff(o.isModelPartEnabled(part)), () -> o.setModelPart(part, !o.isModelPartEnabled(part))));
		}
		col.add(MenuItem.option(o.mainHand()).gap(7));
		return withBack(col, back);
	}

	private static String onOff(boolean on) {
		return (on ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF).getString();
	}

	public static MenuColumn accessibility(@Nullable Runnable back) {
		Minecraft mc = mc();
		Options o = o();
		MenuColumn col = new MenuColumn().width(230).tall();
		OptionInstance<?>[][] groups = {
				{o.narrator(), o.narratorHotkey(), o.showSubtitles(), o.highContrast(), o.highContrastBlockOutline()},
				{o.menuBackgroundBlurriness(), o.textBackgroundOpacity(), o.backgroundForChatOnly(), o.chatOpacity(), o.chatLineSpacing(),
						o.chatDelay(), o.notificationDisplayTime()},
				{o.bobView(), o.screenEffectScale(), o.fovEffectScale(), o.darknessEffectScale(), o.damageTiltStrength(), o.glintSpeed(),
						o.glintStrength(), o.hideLightningFlash(), o.rotateWithMinecart()},
				{o.darkMojangStudiosBackground(), o.panoramaSpeed(), o.hideSplashTexts()}};
		groups(col, groups);
		for (MenuItem item : col.items()) {
			if (item.option == o.highContrast()) item.enabledIf(() -> mc.getResourcePackRepository().getAvailableIds().contains("high_contrast"));
			if (item.option == o.rotateWithMinecart()) item.enabledIf(() -> mc.level != null && mc.level.enabledFeatures().contains(FeatureFlags.MINECART_IMPROVEMENTS));
		}
		return withBack(col, back);
	}

	// ---------- Online ----------
	public static MenuColumn online(@Nullable Runnable back) {
		Minecraft mc = mc();
		Options o = o();
		PlayerSocialManager social = mc.getPlayerSocialManager();
		MenuColumn col = new MenuColumn().width(230).tall()
				.add(MenuItem.value(Component.translatable("options.friendsList"), () -> onOff(social.isFriendListEnabled()), OptionsColumns::toggleFriends)
						.enabledIf(() -> !mc.isDemo() && !mc.isOfflineDeveloperMode()))
				.add(MenuItem.value(Component.translatable("options.allowFriendRequests"), () -> onOff(social.isAllowFriendRequests()), () -> {
					boolean want = !social.isAllowFriendRequests();
					social.updateFriendSettings(social.isFriendListEnabled(), want).whenCompleteAsync((r, e) -> {
						if (r == ResultCode.SUCCESS) social.setAllowFriendRequests(want);
					}, mc);
				}).enabledIf(social::isFriendListEnabled))
				.add(MenuItem.value(Component.translatable("options.inGameNotification"), () -> onOff(o.inGameNotification().get()),
						() -> o.inGameNotification().set(!o.inGameNotification().get())).enabledIf(social::isFriendListEnabled))
				.add(MenuItem.option(o.sharePresence()).enabledIf(social::isFriendListEnabled))
				.add(MenuItem.option(o.allowServerListing()).gap(7))
				.add(MenuItem.option(o.realmsNotifications()));
		return withBack(col, back);
	}

	/** OnlineOptionsScreen's friends list switch: turning it on asks first, turning it off rolls back if the service fails. */
	private static void toggleFriends() {
		Minecraft mc = mc();
		PlayerSocialManager social = mc.getPlayerSocialManager();
		Screen here = mc.gui.screen();
		if (!social.isFriendListEnabled()) {
			OnlineOptionsScreen.confirmFriendsListEnabled(mc, () -> mc.gui.setScreen(here), here);
			return;
		}
		boolean requests = social.isAllowFriendRequests();
		social.setFriendListEnabled(false);
		social.setAllowFriendRequests(false);
		mc.options.inGameNotification().set(false);
		social.updateFriendSettings(false, false).whenCompleteAsync((r, e) -> {
			if (r != ResultCode.SUCCESS) {
				social.setFriendListEnabled(true);
				social.setAllowFriendRequests(requests);
			}
		}, mc);
	}

	// ---------- Debug overlay options (F3 + F6) ----------
	public static MenuColumn debug(@Nullable Runnable back) {
		Minecraft mc = mc();
		MenuColumn col = new MenuColumn().width(230).tall();
		for (DebugScreenProfile profile : DebugScreenProfile.values()) {
			col.add(MenuItem.action(Component.translatable(profile.translationKey()), () -> {
				mc.debugEntries.loadProfile(profile);
				mc.debugEntries.save();
			}).enabledIf(() -> !mc.debugEntries.isUsingProfile(profile)));
		}
		List<DebugEntryCategory> cats = new ArrayList<>();
		for (DebugScreenEntry e : DebugScreenEntries.allEntries().values()) if (!cats.contains(e.category())) cats.add(e.category());
		cats.sort((a, b) -> Float.compare(a.sortKey(), b.sortKey()));
		for (int i = 0; i < cats.size(); i++) {
			DebugEntryCategory cat = cats.get(i);
			col.add(MenuItem.drill(Component.literal(cat.label().getString()), () -> debugEntries(cat)).gap(i == 0 ? 7 : 0));
		}
		col.add(MenuItem.option(mc.options.debugGuiScale()).gap(7));
		return withBack(col, back);
	}

	private static MenuColumn debugEntries(DebugEntryCategory category) {
		Minecraft mc = mc();
		MenuColumn col = new MenuColumn().width(250).tall();
		List<Identifier> ids = new ArrayList<>();
		for (Map.Entry<Identifier, DebugScreenEntry> e : DebugScreenEntries.allEntries().entrySet()) if (e.getValue().category().equals(category)) ids.add(e.getKey());
		ids.sort(null);
		for (Identifier id : ids) {
			// Off -> In Overlay -> Always, like the three buttons on vanilla's row
			col.add(MenuItem.value(Component.literal(id.getPath()), () -> Component.translatable(switch (mc.debugEntries.getStatus(id)) {
				case ALWAYS_ON -> "debug.entry.always";
				case IN_OVERLAY -> "debug.entry.overlay";
				case NEVER -> "options.off";
			}).getString(), () -> {
				DebugScreenEntryStatus next = switch (mc.debugEntries.getStatus(id)) {
					case NEVER -> DebugScreenEntryStatus.IN_OVERLAY;
					case IN_OVERLAY -> DebugScreenEntryStatus.ALWAYS_ON;
					case ALWAYS_ON -> DebugScreenEntryStatus.NEVER;
				};
				mc.debugEntries.setStatus(id, next);
			}));
		}
		return col;
	}

	private static MenuItem open(Component label, Supplier<Screen> screen) {
		return MenuItem.action(label, () -> Minecraft.getInstance().gui.setScreen(screen.get()));
	}

}
