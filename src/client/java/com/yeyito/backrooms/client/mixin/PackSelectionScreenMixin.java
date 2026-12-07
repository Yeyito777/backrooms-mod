package com.yeyito.backrooms.client.mixin;

import com.mojang.blaze3d.Blaze3D;
import com.mojang.blaze3d.platform.InputConstants;
import com.yeyito.backrooms.client.menu.MenuColumn;
import com.yeyito.backrooms.client.menu.MenuHost;
import com.yeyito.backrooms.client.menu.MenuItem;
import com.yeyito.backrooms.client.menu.StyledMenuScreen;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.packs.PackSelectionModel;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static com.yeyito.backrooms.client.menu.MenuStyle.*;

/**
 * Resource packs (Options) and data packs (Create World > More) as one text column: the selected packs (top one wins),
 * then the available ones; clicking a pack (or Enter) moves it across, and the hovered selected pack shows up / down
 * arrows (Shift+Up/Down) to reorder it. Open Pack Folder and Done close it. Vanilla's screen, model, folder watcher
 * and drag-and-drop stay as they are; the column follows the model.
 */
@Mixin(PackSelectionScreen.class)
public abstract class PackSelectionScreenMixin extends Screen implements StyledMenuScreen {
	@Shadow @Final private PackSelectionModel model;
	@Shadow @Final private Path packDir;

	@Unique private static final int ARROWS = 22;
	@Unique private @Nullable MenuHost backrooms$host;
	@Unique private final MenuColumn backrooms$col = new MenuColumn();
	@Unique private final Map<MenuItem, PackSelectionModel.Entry> backrooms$packs = new HashMap<>();
	@Unique private double backrooms$mx, backrooms$my;
	@Unique private boolean backrooms$follow;

	protected PackSelectionScreenMixin(Component title) {
		super(title);
	}

	@Override
	public @Nullable MenuHost backrooms$host() {
		return backrooms$host;
	}

	@Unique
	private List<List<String>> backrooms$signature() {
		return List.of(model.getSelected().map(PackSelectionModel.Entry::getId).toList(), model.getUnselected().map(PackSelectionModel.Entry::getId).toList());
	}

	@Unique
	private void backrooms$rebuild() {
		MenuHost host = backrooms$host;
		PackSelectionModel.Entry was = host.menu.hovered() != null ? backrooms$packs.get(host.menu.hovered()) : null;
		MenuColumn col = backrooms$col;
		col.items().clear();
		backrooms$packs.clear();
		host.forgetNotes();
		int w = 160;
		List<PackSelectionModel.Entry> selected = model.getSelected().toList(), unselected = model.getUnselected().toList();
		for (PackSelectionModel.Entry e : selected) w = Math.max(w, font.width(backrooms$title(e)) + 12 + ARROWS);
		for (PackSelectionModel.Entry e : unselected) w = Math.max(w, font.width(backrooms$title(e)) + 12 + ARROWS);
		w = Math.min(w, Math.min(260, host.roomRightOf(MenuHost.left(width))));
		col.width(w);
		col.add(MenuItem.label(Component.translatable("pack.selected.title")));
		for (PackSelectionModel.Entry e : selected) col.add(backrooms$row(e, w));
		col.add(MenuItem.label(Component.translatable("pack.available.title")).gap(7));
		for (PackSelectionModel.Entry e : unselected) col.add(backrooms$row(e, w));
		col.add(MenuItem.action(Component.translatable("pack.openFolder"), () -> Blaze3D.openPath(packDir)).gap(7));
		col.add(MenuItem.action(CommonComponents.GUI_DONE, this::onClose).enabledIf(() -> model.getSelected().findAny().isPresent()));
		host.menu.refresh(col);
		if (!backrooms$follow) {
			// the mouse: the hover stays with the row under the cursor
			host.menu.mouseMoved(font, backrooms$mx, backrooms$my);
			return;
		}
		// the keyboard: the hover follows the pack that moved
		for (int i = 0; i < col.items().size(); i++) {
			PackSelectionModel.Entry e = backrooms$packs.get(col.items().get(i));
			if (e != null && was != null && e.getId().equals(was.getId())) {
				host.menu.currentItem(i);
				host.menu.reveal();
			}
		}
	}

	/** Feature packs (minecart_improvements ...) by the names Experiments uses. */
	@Unique
	private static Component backrooms$title(PackSelectionModel.Entry e) {
		String key = "dataPack." + e.getId() + ".name";
		return net.minecraft.locale.Language.getInstance().has(key) ? Component.translatable(key) : e.getTitle();
	}

	@Unique
	private MenuItem backrooms$row(PackSelectionModel.Entry e, int w) {
		MenuItem item = MenuItem.action(MenuHost.fit(font, backrooms$title(e), w - 12 - ARROWS), () -> backrooms$toggle(e));
		if (e.isSelected()) {
			item.right((g, font, x, y, hovered) -> {
				if (!hovered) return;
				int ux = x + w - 16, dx = x + w - 6;
				int[] zone = backrooms$arrowAt(backrooms$mx, backrooms$my);
				if (e.canMoveUp()) backrooms$triangle(g, ux, y + 2, true, zone != null && zone[0] < 0 ? LIT : GRAY);
				if (e.canMoveDown()) backrooms$triangle(g, dx, y + 2, false, zone != null && zone[0] > 0 ? LIT : GRAY);
			});
		}
		backrooms$packs.put(item, e);
		return backrooms$host.note(item, () -> e.getCompatibility().isCompatible() ? List.of(e.getExtendedDescription())
				: List.of(e.getExtendedDescription(), e.getCompatibility().getDescription()));
	}

	@Unique
	private static void backrooms$triangle(GuiGraphicsExtractor g, int cx, int y, boolean up, int color) {
		for (int i = 0; i < 4; i++) {
			int r = up ? i : 3 - i;
			g.fill(cx - r, y + i, cx + r + 1, y + i + 1, color);
		}
	}

	/** {-1 up / +1 down, row index} when (x, y) is over the hovered selected pack's arrows. */
	@Unique
	private int @Nullable [] backrooms$arrowAt(double x, double y) {
		MenuHost host = backrooms$host;
		MenuItem item = host.menu.hovered();
		PackSelectionModel.Entry e = item != null ? backrooms$packs.get(item) : null;
		if (e == null || !e.isSelected()) return null;
		int[] box = host.menu.itemBox(font, 0, host.menu.hover());
		int colX = box[0] + 2, w = backrooms$col.width();
		if (y < box[1] || y >= box[1] + box[3]) return null;
		if (x >= colX + w - 21 && x < colX + w - 11 && e.canMoveUp()) return new int[]{-1, host.menu.hover()};
		if (x >= colX + w - 11 && x < colX + w + 1 && e.canMoveDown()) return new int[]{1, host.menu.hover()};
		return null;
	}

	@Unique
	private void backrooms$toggle(PackSelectionModel.Entry e) {
		if (e.canUnselect()) {
			e.unselect();
		} else if (e.canSelect()) {
			if (e.getCompatibility().isCompatible()) {
				e.select();
			} else {
				Screen self = this;
				minecraft.gui.setScreen(new ConfirmScreen(ok -> {
					minecraft.gui.setScreen(self);
					if (ok) e.select();
				}, Component.translatable("pack.incompatible.confirm.title"), e.getCompatibility().getConfirmation()));
			}
		}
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
		backrooms$mx = x;
		backrooms$my = y;
		backrooms$host.mouseMoved(font, x, y);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		backrooms$follow = false;
		int[] arrow = event.button() == InputConstants.MOUSE_BUTTON_LEFT ? backrooms$arrowAt(event.x(), event.y()) : null;
		if (arrow != null) {
			PackSelectionModel.Entry e = backrooms$packs.get(backrooms$host.menu.hovered());
			if (arrow[0] < 0) e.moveUp();
			else e.moveDown();
			return true;
		}
		return backrooms$host.mouseClicked(font, event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		return backrooms$host.mouseScrolled(font, x, y, scrollY);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		backrooms$follow = true;
		MenuItem item = backrooms$host.menu.hovered();
		PackSelectionModel.Entry e = item != null ? backrooms$packs.get(item) : null;
		if (e != null && e.isSelected() && (event.hasShiftDown() || minecraft.hasShiftDown()) && (event.isUp() || event.isDown())) {
			if (event.isUp() && e.canMoveUp()) e.moveUp();
			if (event.isDown() && e.canMoveDown()) e.moveDown();
			return true;
		}
		return backrooms$host.keyPressed(event, this::onClose);
	}
}
