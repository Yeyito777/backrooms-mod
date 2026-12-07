package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.text.AdvancementStyle;
import java.util.Map;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementTabType;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Advancements window in the panel style (AdvancementStyle); with WidgetSkin for the backdrop and Done. No heading. */
@Mixin(AdvancementsScreen.class)
public abstract class AdvancementsScreenMixin extends Screen {
	@Shadow private int leftPos;
	@Shadow private int topPos;
	@Shadow @Final private Map<AdvancementHolder, AdvancementTab> tabs;
	@Shadow private @Nullable AdvancementTab selectedTab;

	protected AdvancementsScreenMixin(Component title) {
		super(title);
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void backrooms$noHeading(CallbackInfo ci) {
		for (GuiEventListener child : java.util.List.copyOf(children())) {
			if (child instanceof StringWidget heading) removeWidget(heading);
		}
	}

	@Inject(method = "extractWindow", at = @At("HEAD"), cancellable = true)
	private void backrooms$window(GuiGraphicsExtractor g, int mouseX, int mouseY, CallbackInfo ci) {
		ci.cancel();
		AdvancementStyle.window(g, leftPos, topPos);
		if (tabs.size() > 1) {
			for (AdvancementTab tab : tabs.values()) {
				AdvancementTabType type = tab.getType();
				AdvancementStyle.tab(g, type, leftPos + type.getX(tab.getIndex()), topPos + type.getY(tab.getIndex()), tab == selectedTab,
						tab.isMouseOver(leftPos, topPos, mouseX, mouseY));
			}
			for (AdvancementTab tab : tabs.values()) {
				tab.extractIcon(g, leftPos, topPos);
				if (tab != selectedTab && !tab.isMouseOver(leftPos, topPos, mouseX, mouseY)) {
					AdvancementTabType type = tab.getType();
					int x = leftPos + type.getX(tab.getIndex()), y = topPos + type.getY(tab.getIndex());
					switch (type) {
						case ABOVE -> AdvancementStyle.dimIcon(g, x + 6, y + 9);
						case BELOW -> AdvancementStyle.dimIcon(g, x + 6, y + 6);
						case LEFT -> AdvancementStyle.dimIcon(g, x + 10, y + 5);
						case RIGHT -> AdvancementStyle.dimIcon(g, x + 6, y + 5);
					}
				}
			}
		}
		Component title = selectedTab != null ? selectedTab.getTitle() : getTitle();
		g.text(font, title, leftPos + 8, topPos + 6, AdvancementStyle.title(), false);
	}
}
