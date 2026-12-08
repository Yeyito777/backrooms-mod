package com.yeyito.backrooms.client.inventory;

import com.yeyito.backrooms.codex.Codex;
import com.yeyito.backrooms.item.NoteItem;
import com.yeyito.backrooms.client.overlay.OverlayStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;

/** "Codex" and the entry's name on the dark toast panel when something is found for the first time. */
public final class CodexToast implements Toast {
	private static final Identifier BACKGROUND = Identifier.withDefaultNamespace("toast/advancement");
	private static final long SHOWN_MS = 4000;
	private final CodexTab.Entry entry;
	private final ItemStack icon;
	private Toast.Visibility visibility = Toast.Visibility.HIDE;

	CodexToast(CodexTab.Entry entry) {
		this.entry = entry;
		this.icon = entry.creature() == null ? entry.icon()
				: SpawnEggItem.byId(entry.creature()).map(ItemStack::new).orElse(ItemStack.EMPTY);
	}

	public static void init() {
		ClientCodex.init();
		NoteItem.reader = stack -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player == null) return;
			String id = stack.get(com.yeyito.backrooms.item.BackroomsComponents.NOTE);
			PaperDollScreen.openCodex(mc.player, Codex.NOTES + "/" + (id == null ? "" : id));
		};
	}

	@Override
	public Toast.Visibility getWantedVisibility() {
		return visibility;
	}

	@Override
	public void update(ToastManager manager, long fullyVisibleForMs) {
		visibility = fullyVisibleForMs >= SHOWN_MS * manager.getNotificationDisplayTimeMultiplier() ? Toast.Visibility.HIDE : Toast.Visibility.SHOW;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, Font font, long fullyVisibleForMs) {
		g.blitSprite(RenderPipelines.GUI_TEXTURED, BACKGROUND, 0, 0, width(), height());
		g.text(font, "Codex", 30, 7, OverlayStyle.GOLD, false);
		g.text(font, font.plainSubstrByWidth(entry.name().getString(), 125), 30, 18, OverlayStyle.VALUE, false);
		var place = entry.place();
		if (place != null && PlacePictures.has(PlacePictures.icon(place))) PlacePictures.draw(g, PlacePictures.icon(place), 8, 8, 16, 16);
		else g.fakeItem(icon, 8, 8);
	}
}
