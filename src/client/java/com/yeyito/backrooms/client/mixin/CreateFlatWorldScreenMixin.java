package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.menu.MenuColumn;
import com.yeyito.backrooms.client.menu.MenuHost;
import com.yeyito.backrooms.client.menu.MenuItem;
import com.yeyito.backrooms.client.menu.StyledFlatWorld;
import com.yeyito.backrooms.client.menu.StyledMenuScreen;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.CreateFlatWorldScreen;
import net.minecraft.client.gui.screens.PresetFlatWorldScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.levelgen.flat.FlatLayerInfo;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Superflat Customization (Create World > World > Customize on a Superflat world) as a text column: the layers top
 * to bottom as block / height rows (a layer drills right to Remove Layer), then Presets, Done / Cancel.
 */
@Mixin(CreateFlatWorldScreen.class)
public abstract class CreateFlatWorldScreenMixin extends Screen implements StyledMenuScreen, StyledFlatWorld {
	@Shadow @Final protected CreateWorldScreen parent;
	@Shadow @Final private Consumer<FlatLevelGeneratorSettings> applySettings;
	@Shadow private FlatLevelGeneratorSettings generator;

	@Shadow public abstract void setConfig(FlatLevelGeneratorSettings generator);

	@Unique private @Nullable MenuHost backrooms$host;
	@Unique private final MenuColumn backrooms$col = new MenuColumn();

	protected CreateFlatWorldScreenMixin(Component title) {
		super(title);
	}

	@Override
	public @Nullable MenuHost backrooms$host() {
		return backrooms$host;
	}

	@Override
	public CreateWorldScreen backrooms$createWorld() {
		return parent;
	}

	@Unique
	private List<Object> backrooms$signature() {
		return List.of(generator, new ArrayList<>(generator.getLayersInfo()));
	}

	@Unique
	private void backrooms$rebuild() {
		MenuHost host = backrooms$host;
		host.menu.closeAll();
		MenuColumn col = backrooms$col;
		col.items().clear();
		List<FlatLayerInfo> layers = generator.getLayersInfo().reversed();
		int w = 170;
		List<Component> heights = new ArrayList<>();
		for (int i = 0; i < layers.size(); i++) {
			FlatLayerInfo layer = layers.get(i);
			int h = layer.getHeight();
			Component height = i == 0 ? Component.translatable("createWorld.customize.flat.layer.top", h)
					: i == layers.size() - 1 ? Component.translatable("createWorld.customize.flat.layer.bottom", h)
					: Component.translatable("createWorld.customize.flat.layer", h);
			heights.add(height);
			w = Math.max(w, font.width(layer.getBlockState().getBlock().getName()) + font.width(height) + 24);
		}
		w = Math.min(w, 260);
		col.width(w);
		for (int i = 0; i < layers.size(); i++) {
			FlatLayerInfo layer = layers.get(i);
			String height = heights.get(i).getString();
			col.add(MenuItem.value(MenuHost.fit(font, layer.getBlockState().getBlock().getName(), w - font.width(height) - 20), () -> height, () -> {})
					.opens(() -> new MenuColumn().width(110)
							.add(MenuItem.action(Component.translatable("createWorld.customize.flat.removeLayer"), () -> backrooms$remove(layer)))
							.add(MenuItem.action(Component.translatable("gui.back"), host.menu::back).gap(7))));
		}
		col.add(MenuItem.action(Component.translatable("createWorld.customize.presets"), () -> {
			minecraft.gui.setScreen(new PresetFlatWorldScreen((CreateFlatWorldScreen) (Object) this));
			generator.updateLayers();
		}).gap(layers.isEmpty() ? 0 : 7));
		col.add(MenuItem.action(CommonComponents.GUI_DONE, () -> {
			applySettings.accept(generator);
			onClose();
			generator.updateLayers();
		}).gap(7));
		col.add(MenuItem.action(CommonComponents.GUI_CANCEL, () -> {
			onClose();
			generator.updateLayers();
		}));
		host.menu.refresh(col);
	}

	@Unique
	private void backrooms$remove(FlatLayerInfo layer) {
		backrooms$host.menu.back();
		generator.getLayersInfo().remove(layer);
		generator.updateLayers();
		setConfig(generator);
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void backrooms$init(CallbackInfo ci) {
		if (backrooms$host == null) {
			MenuHost host = backrooms$host = new MenuHost(title, backrooms$col);
			host.layout(width, height);
			backrooms$rebuild();
			host.watch(this::backrooms$signature, this::backrooms$rebuild);
		}
		backrooms$host.layout(width, height);
	}

	@Inject(method = "repositionElements", at = @At("TAIL"))
	private void backrooms$reposition(CallbackInfo ci) {
		if (backrooms$host != null) backrooms$host.layout(width, height);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		MenuHost.backdrop(g, width, height);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		backrooms$host.extract(g, font);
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
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		return backrooms$host.mouseScrolled(font, x, y, scrollY);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		return backrooms$host.keyPressed(event, () -> {
			onClose();
			generator.updateLayers();
		});
	}
}
