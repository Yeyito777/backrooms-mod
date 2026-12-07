package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.menu.MenuColumn;
import com.yeyito.backrooms.client.menu.MenuHost;
import com.yeyito.backrooms.client.menu.MenuItem;
import com.yeyito.backrooms.client.menu.StyledFlatWorld;
import com.yeyito.backrooms.client.menu.StyledMenuScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.CreateFlatWorldScreen;
import net.minecraft.client.gui.screens.PresetFlatWorldScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationContext;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.FlatLevelGeneratorPresetTags;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorPreset;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Superflat presets as a text column: the preset code (typed or pasted; Use Preset applies it), then the presets,
 * each applied with one click.
 */
@Mixin(PresetFlatWorldScreen.class)
public abstract class PresetFlatWorldScreenMixin extends Screen implements StyledMenuScreen {
	@Shadow @Final private CreateFlatWorldScreen parent;

	@Shadow private static String save(FlatLevelGeneratorSettings settings) {
		return null;
	}

	@Unique private @Nullable MenuHost backrooms$host;
	@Unique private @Nullable EditBox backrooms$code;
	@Unique private @Nullable FlatLevelGeneratorSettings backrooms$base;

	protected PresetFlatWorldScreenMixin(Component title) {
		super(title);
	}

	@Override
	public @Nullable MenuHost backrooms$host() {
		return backrooms$host;
	}

	@Unique
	private void backrooms$build() {
		WorldCreationContext context = ((StyledFlatWorld) parent).backrooms$createWorld().getUiState().getSettings();
		RegistryAccess access = context.worldgenLoadContext();
		FeatureFlagSet features = context.dataConfiguration().enabledFeatures();
		backrooms$base = parent.settings();
		Component codeLabel = Component.translatableWithFallback("menu.backrooms.preset_code", "Code");
		EditBox code = backrooms$code = new EditBox(font, 200, 12, codeLabel);
		code.setMaxLength(1230);
		code.setValue(save(parent.settings()));
		code.moveCursorToStart(false);
		int w = Math.max(200, Math.min(280, (width - MenuHost.left(width)) / 2));
		MenuColumn col = new MenuColumn().width(w).fieldX(font.width(codeLabel) + 16);
		col.add(MenuItem.field(codeLabel, code, null));
		boolean first = true;
		for (Holder<FlatLevelGeneratorPreset> preset : access.lookupOrThrow(Registries.FLAT_LEVEL_GENERATOR_PRESET).getTagOrEmpty(FlatLevelGeneratorPresetTags.VISIBLE)) {
			FlatLevelGeneratorSettings settings = preset.value().settings();
			if (settings.getLayersInfo().stream().anyMatch(l -> !l.getBlockState().getBlock().isEnabled(features))) continue;
			Component name = preset.unwrapKey().map(k -> (Component) Component.translatable(k.identifier().toLanguageKey("flat_world_preset")))
					.orElse(PresetFlatWorldScreen.UNKNOWN_PRESET);
			col.add(MenuItem.action(name, () -> backrooms$apply(save(settings), settings)).gap(first ? 7 : 0));
			first = false;
		}
		col.add(MenuItem.action(Component.translatable("createWorld.customize.presets.select"), () -> backrooms$apply(code.getValue(), backrooms$base))
				.enabledIf(() -> code.getValue().length() > 1).gap(7));
		col.add(MenuItem.action(CommonComponents.GUI_CANCEL, this::onClose));
		backrooms$host = new MenuHost(title, col);
	}

	@Unique
	private void backrooms$apply(String code, FlatLevelGeneratorSettings base) {
		RegistryAccess access = ((StyledFlatWorld) parent).backrooms$createWorld().getUiState().getSettings().worldgenLoadContext();
		FeatureFlagSet features = ((StyledFlatWorld) parent).backrooms$createWorld().getUiState().getSettings().dataConfiguration().enabledFeatures();
		parent.setConfig(PresetFlatWorldScreen.fromString(access.lookupOrThrow(Registries.BLOCK).filterFeatures(features), access.lookupOrThrow(Registries.BIOME),
				access.lookupOrThrow(Registries.STRUCTURE_SET), access.lookupOrThrow(Registries.PLACED_FEATURE), code, base));
		minecraft.gui.setScreen(parent);
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void backrooms$init(CallbackInfo ci) {
		if (backrooms$host == null) backrooms$build();
		backrooms$host.layout(width, height);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		MenuHost.backdrop(g, width, height);
	}

	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void backrooms$draw(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
		ci.cancel();
		backrooms$host.extract(g, font);
	}

	@Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
	private void backrooms$scroll(double x, double y, double scrollX, double scrollY, CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(backrooms$host.mouseScrolled(font, x, y, scrollY));
	}

	@Override
	public void mouseMoved(double x, double y) {
		backrooms$host.mouseMoved(font, x, y);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		return backrooms$host.mouseClicked(font, event, doubleClick);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		return backrooms$host.keyPressed(event, this::onClose);
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		return backrooms$host.charTyped(event);
	}
}
