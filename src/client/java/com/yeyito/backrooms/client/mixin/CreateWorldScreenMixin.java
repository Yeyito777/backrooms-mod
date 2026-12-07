package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.menu.BackroomsTitleScreen;
import com.yeyito.backrooms.client.menu.ColumnMenu;
import com.yeyito.backrooms.client.menu.MenuColumn;
import com.yeyito.backrooms.client.menu.MenuItem;
import com.yeyito.backrooms.client.menu.StyledCreateWorld;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.PresetEditor;
import net.minecraft.client.gui.screens.worldselection.WorldCreationGameRulesScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.WorldDataConfiguration;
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
 * Create World in the title screen's style: the dimmed room behind, and the settings as a text column at the menu's
 * spot (name, game mode, difficulty, commands), with World and More drilling down to the right like Options, then
 * Create / Cancel. Vanilla's screen stays the one shown (its creation flow and sub-screens return to it); only its
 * tabs and buttons are never built, and every setting goes through its WorldCreationUiState.
 */
@Mixin(CreateWorldScreen.class)
public abstract class CreateWorldScreenMixin extends Screen implements StyledCreateWorld {
	@Shadow @Final private WorldCreationUiState uiState;

	@Shadow private void onCreate() {}

	@Shadow private void openExperimentsScreen(WorldDataConfiguration dataConfiguration) {}

	@Shadow private void openDataPackSelectionScreen(WorldDataConfiguration dataConfiguration) {}

	@Shadow public abstract void popScreen();

	@Unique private @Nullable ColumnMenu backrooms$menu;
	@Unique private @Nullable MenuColumn backrooms$root;
	@Unique private @Nullable MenuColumn backrooms$world;

	protected CreateWorldScreenMixin(Component title) {
		super(title);
	}

	@Override
	public @Nullable ColumnMenu backrooms$createMenu() {
		return backrooms$menu;
	}

	@Unique
	private static Component backrooms$t(String key, String fallback) {
		return Component.translatableWithFallback(key, fallback);
	}

	@Unique
	private static String backrooms$onOff(boolean on) {
		return (on ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF).getString();
	}

	@Unique
	private void backrooms$build() {
		WorldCreationUiState ui = uiState;
		EditBox name = new EditBox(font, 200, 12, Component.translatable("selectWorld.enterName"));
		name.setMaxLength(64);
		name.setValue(ui.getName());
		name.setResponder(ui::setName);
		EditBox seed = new EditBox(font, 200, 12, Component.translatable("selectWorld.enterSeed"));
		seed.setValue(ui.getSeed());
		seed.setResponder(ui::setSeed);

		MenuItem nameItem = MenuItem.field(backrooms$t("menu.backrooms.world_name", "World Name"), name, null);
		MenuColumn root = backrooms$root = new MenuColumn()
				.add(nameItem)
				.add(MenuItem.value(Component.translatable("selectWorld.gameMode"), () -> ui.getGameMode().displayName.getString(), () -> {
					List<WorldCreationUiState.SelectedGameMode> modes = List.of(WorldCreationUiState.SelectedGameMode.SURVIVAL,
							WorldCreationUiState.SelectedGameMode.HARDCORE, WorldCreationUiState.SelectedGameMode.CREATIVE);
					ui.setGameMode(modes.get((modes.indexOf(ui.getGameMode()) + 1) % modes.size()));
				}).enabledIf(() -> !ui.isDebug()))
				.add(MenuItem.value(Component.translatable("options.difficulty"), () -> ui.getDifficulty().getDisplayName().getString(), () -> {
					Difficulty[] all = Difficulty.values();
					ui.setDifficulty(all[(ui.getDifficulty().ordinal() + 1) % all.length]);
				}).enabledIf(() -> !ui.isHardcore()))
				.add(MenuItem.value(Component.translatable("selectWorld.allowCommands"), () -> backrooms$onOff(ui.isAllowCommands()),
						() -> ui.setAllowCommands(!ui.isAllowCommands())).enabledIf(() -> !ui.isDebug() && !ui.isHardcore()))
				.add(MenuItem.drill(Component.translatable("createWorld.tab.world.title"), () -> backrooms$worldColumn(seed)).gap(7))
				.add(MenuItem.drill(Component.translatable("createWorld.tab.more.title"), this::backrooms$moreColumn))
				.add(MenuItem.action(Component.translatable("selectWorld.create"), this::onCreate).gap(7))
				.add(MenuItem.action(CommonComponents.GUI_CANCEL, this::popScreen));
		backrooms$menu = new ColumnMenu(root);
		backrooms$menu.edit(nameItem);
	}

	@Unique
	private MenuColumn backrooms$worldColumn(EditBox seed) {
		WorldCreationUiState ui = uiState;
		return backrooms$world = new MenuColumn().width(backrooms$wide())
				.add(MenuItem.field(backrooms$t("menu.backrooms.seed", "Seed"), seed, Component.translatable("selectWorld.seedInfo")))
				.add(MenuItem.value(Component.translatable("selectWorld.mapType"), () -> ui.getWorldType().describePreset().getString(), () -> {
					List<WorldCreationUiState.WorldTypeEntry> types = ui.getNormalPresetList();
					int i = types.indexOf(ui.getWorldType());
					ui.setWorldType(types.get((i + 1) % types.size()));
				}).enabledIf(() -> ui.getWorldType().preset() != null))
				.add(MenuItem.action(Component.translatable("selectWorld.customizeType"), () -> {
					PresetEditor editor = ui.getPresetEditor();
					if (editor != null) minecraft.gui.setScreen(editor.createEditScreen((CreateWorldScreen) (Object) this, ui.getSettings()));
				}).enabledIf(() -> !ui.isDebug() && ui.getPresetEditor() != null))
				.add(MenuItem.value(Component.translatable("selectWorld.mapFeatures"), () -> backrooms$onOff(ui.isGenerateStructures()),
						() -> ui.setGenerateStructures(!ui.isGenerateStructures())).enabledIf(() -> !ui.isDebug()))
				.add(MenuItem.value(Component.translatable("selectWorld.bonusItems"), () -> backrooms$onOff(ui.isBonusChest()),
						() -> ui.setBonusChest(!ui.isBonusChest())).enabledIf(() -> !ui.isHardcore() && !ui.isDebug()))
				.add(MenuItem.action(Component.translatable("gui.back"), () -> backrooms$menu.back()).gap(7));
	}

	@Unique
	private MenuColumn backrooms$moreColumn() {
		WorldCreationUiState ui = uiState;
		CreateWorldScreen self = (CreateWorldScreen) (Object) this;
		return new MenuColumn().width(120)
				.add(MenuItem.action(Component.translatable("selectWorld.gameRules"), () -> minecraft.gui.setScreen(new WorldCreationGameRulesScreen(
						ui.getGameRules().copy(ui.getSettings().dataConfiguration().enabledFeatures()), rules -> {
							minecraft.gui.setScreen(self);
							rules.ifPresent(ui::setGameRules);
						}))))
				.add(MenuItem.action(Component.translatable("selectWorld.dataPacks"), () -> openDataPackSelectionScreen(ui.getSettings().dataConfiguration())))
				.add(MenuItem.action(Component.translatable("selectWorld.experiments"), () -> openExperimentsScreen(ui.getSettings().dataConfiguration())))
				.add(MenuItem.action(Component.translatable("gui.back"), () -> backrooms$menu.back()).gap(7));
	}

	// Vanilla still builds its tabs and buttons (other code, e.g. Fabric's test worlds, presses them), but they are
	// never drawn and get no input: drawing, mouse and keys all go to the text column.
	@Inject(method = "init", at = @At("TAIL"))
	private void backrooms$init(CallbackInfo ci) {
		if (backrooms$menu == null) backrooms$build();
		backrooms$layout();
	}

	@Inject(method = "repositionElements", at = @At("TAIL"))
	private void backrooms$reposition(CallbackInfo ci) {
		if (backrooms$menu != null) backrooms$layout();
	}

	/** The width of the settings and World columns: both fit side by side on small (high GUI scale) screens. */
	@Unique
	private int backrooms$wide() {
		int x0 = Math.round(width * 40 / 640f);
		return Math.max(150, Math.min(240, (width - x0 - 16 - 16) / 2));
	}

	@Unique
	private void backrooms$layout() {
		backrooms$root.width(backrooms$wide());
		if (backrooms$world != null) backrooms$world.width(backrooms$wide());
		backrooms$menu.layout(Math.round(width * 40 / 640f), Math.round(height * 150 / 360f), height - 22);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		return backrooms$menu != null && backrooms$menu.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		return backrooms$menu != null && backrooms$menu.mouseReleased(event);
	}

	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void backrooms$draw(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
		ci.cancel();
		if (backrooms$menu != null) backrooms$menu.extract(g, font);
	}

	@Inject(method = "extractMenuBackground", at = @At("HEAD"), cancellable = true)
	private void backrooms$menuBackground(GuiGraphicsExtractor g, CallbackInfo ci) {
		ci.cancel();
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		BackroomsTitleScreen.room(g, width, height, 0.55f);
	}

	@Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
	private void backrooms$key(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
		if (backrooms$menu == null) return;
		if (backrooms$menu.keyPressed(event)) {
			cir.setReturnValue(true);
			return;
		}
		if (event.isEscape()) {
			popScreen();
			cir.setReturnValue(true);
			return;
		}
		cir.setReturnValue(false);
	}

	@Override
	public void mouseMoved(double x, double y) {
		if (backrooms$menu != null) backrooms$menu.mouseMoved(font, x, y);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		return backrooms$menu != null && backrooms$menu.mouseClicked(font, event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		return backrooms$menu != null && backrooms$menu.mouseScrolled(font, x, y, scrollY);
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		return backrooms$menu != null && backrooms$menu.charTyped(event);
	}
}
