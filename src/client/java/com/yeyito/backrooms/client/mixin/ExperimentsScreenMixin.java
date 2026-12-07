package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.menu.MenuColumn;
import com.yeyito.backrooms.client.menu.MenuHost;
import com.yeyito.backrooms.client.menu.MenuItem;
import com.yeyito.backrooms.client.menu.StyledMenuScreen;
import it.unimi.dsi.fastutil.objects.Object2BooleanMap;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.ExperimentsScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.repository.Pack;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Experiments (Create World > More) as a text column: one On/Off row per experiment, Done / Cancel; the hovered one's description along the bottom. */
@Mixin(ExperimentsScreen.class)
public abstract class ExperimentsScreenMixin extends Screen implements StyledMenuScreen {
	@Shadow @Final private Object2BooleanMap<Pack> packs;

	@Shadow private void onDone() {}

	@Shadow private static Component getHumanReadableTitle(Pack pack) {
		return null;
	}

	@Unique private @Nullable MenuHost backrooms$host;

	protected ExperimentsScreenMixin(Component title) {
		super(title);
	}

	@Override
	public @Nullable MenuHost backrooms$host() {
		return backrooms$host;
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void backrooms$init(CallbackInfo ci) {
		if (backrooms$host == null) {
			int w = 150;
			for (Pack pack : packs.keySet()) w = Math.max(w, font.width(getHumanReadableTitle(pack)) + 40);
			w = Math.min(w, 300);
			MenuColumn col = new MenuColumn().width(w);
			MenuHost host = backrooms$host = new MenuHost(title, col);
			for (Pack pack : packs.keySet()) {
				MenuItem row = MenuItem.value(MenuHost.fit(font, getHumanReadableTitle(pack), w - 32),
						() -> (packs.getBoolean(pack) ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF).getString(),
						() -> packs.put(pack, !packs.getBoolean(pack)));
				col.add(host.note(row, () -> List.of(pack.getDescription())));
			}
			col.add(MenuItem.action(CommonComponents.GUI_DONE, this::onDone).gap(7));
			col.add(MenuItem.action(CommonComponents.GUI_CANCEL, this::onClose));
			host.fallbackNote(() -> List.of(Component.translatable("selectWorld.experiments.info")));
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
		return backrooms$host.keyPressed(event, this::onClose);
	}
}
