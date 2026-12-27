package com.yeyito.backrooms.client.inventory;

import com.mojang.blaze3d.platform.Window;
import com.yeyito.backrooms.inventory.PlayerStorage;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import com.yeyito.backrooms.inventory.StorageLayout;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import static com.yeyito.backrooms.inventory.DollLayout.*;

/**
 * The player's inventory: the doll standing in the world with its gear around it, and one dark panel with four
 * tabs (Inventory, Health, Level, Codex). Design: design/inventory/paper-doll/. Storage containers open on the same
 * screen with their grid in the Inventory tab's free space (design/containers/K1-free-space.png), no name shown.
 */
public class PaperDollScreen extends AbstractContainerScreen<AbstractContainerMenu> {
	public enum Tab {
		INVENTORY(Items.BUNDLE), HEALTH(Items.CLOCK), LEVEL(Items.COMPASS), CODEX(Items.WRITTEN_BOOK);
		final ItemStack icon;

		Tab(net.minecraft.world.item.Item icon) {
			this.icon = new ItemStack(icon);
		}
	}

	/** Smallest GUI size the layout fits in; larger GUI scales are stepped down while the screen is open. */
	private static final int MIN_W = W + 8, MIN_H = H + 8;

	private final Player player;
	/** Someone else's Health tab (design/health/CARE.md): another player or a body; null for your own inventory. */
	private net.minecraft.world.entity.@org.jspecify.annotations.Nullable LivingEntity patient;
	private Tab tab = Tab.INVENTORY;
	private final int[] codexCategory = {0};
	private boolean rescaled;
	/** Normally one. Only windows smaller than the layout at GUI scale 1 need a fractional scale. */
	private float fit = 1;
	private float xMouse, yMouse;

	/** A hand treatment open over the screen (Health tab), or null. */
	private @org.jspecify.annotations.Nullable Minigame game;
	/** The sleep preview open over the screen, or null. */
	private @org.jspecify.annotations.Nullable SleepWindow sleep;

	private final boolean container;
	private final @org.jspecify.annotations.Nullable WorkbenchPanel bench;
	/** Workstation controls (furnace, anvil, villager ...) in the Inventory tab's free space; null for other screens. */
	private final @org.jspecify.annotations.Nullable StationPanel station;

	public PaperDollScreen(Player player) {
		this(player.inventoryMenu, player, Component.translatable("container.inventory"));
	}

	/** A storage menu already laid out by StorageLayout. */
	public PaperDollScreen(AbstractContainerMenu menu, Player player, Component title) {
		super(menu, player.getInventory(), title, W, H);
		this.player = player;
		this.container = menu != player.inventoryMenu;
		this.bench = menu instanceof net.minecraft.world.inventory.CraftingMenu ? new WorkbenchPanel(menu) : null;
		this.station = this.container ? StationPanel.of(this, menu) : null;
	}

	/** The workstation panel when this screen is a furnace, anvil, villager ..., else null. */
	public @org.jspecify.annotations.Nullable StationPanel station() {
		return station;
	}

	/** Station panels add their widgets (the anvil's name field) through here. */
	<T extends net.minecraft.client.gui.components.events.GuiEventListener & net.minecraft.client.gui.components.Renderable
			& net.minecraft.client.gui.narration.NarratableEntry> T addStationWidget(T widget) {
		return addRenderableWidget(widget);
	}

	@org.jspecify.annotations.Nullable Slot hoveredSlot() {
		return hoveredSlot;
	}

	@Override
	protected void slotClicked(@org.jspecify.annotations.Nullable Slot slot, int slotId, int buttonNum, net.minecraft.world.inventory.ContainerInput input) {
		if (station != null && slot != null) station.slotClicked(slot, slotId, buttonNum, input);
		super.slotClicked(slot, slotId, buttonNum, input);
	}

	@Override
	public void extractSlot(GuiGraphicsExtractor g, Slot slot, int mouseX, int mouseY) {
		if (station != null && station.drawSlot(g, slot)) return;
		super.extractSlot(g, slot, mouseX, mouseY);
	}

	/** The workbench panel when this screen is a crafting table, else null. */
	public @org.jspecify.annotations.Nullable WorkbenchPanel bench() {
		return bench;
	}

	/**
	 * Looking after someone else: their Health tab (their doll, readings and card; your kit), with {@code stack} (if any)
	 * started on their worst part it helps.
	 */
	public static PaperDollScreen openPatient(Player player, net.minecraft.world.entity.LivingEntity patient, ItemStack stack) {
		PaperDollScreen s = new PaperDollScreen(player);
		s.patient = patient;
		s.tab = Tab.HEALTH;
		HealthCard.patient = patient;
		HealthCard.selected = null;
		net.minecraft.client.Minecraft.getInstance().gui.setScreen(s);
		if (!stack.isEmpty() && com.yeyito.backrooms.health.Treatment.action(stack) != com.yeyito.backrooms.health.Treatment.NONE) HealthCard.useFromHand(s, player, stack);
		return s;
	}

	public net.minecraft.world.entity.@org.jspecify.annotations.Nullable LivingEntity patient() {
		return patient;
	}

	/** A medical item used from the hand: the Health tab opens on the worst part it helps, and the treatment starts. */
	public static void openHealth(Player player, ItemStack stack) {
		PaperDollScreen s = new PaperDollScreen(player);
		net.minecraft.client.Minecraft.getInstance().gui.setScreen(s);
		s.setTab(Tab.HEALTH);
		HealthCard.useFromHand(s, player, stack);
	}

	/** Tests: show this part's card and use this stack (empty = by hand, with the given action) on it. */
	public void treat(com.yeyito.backrooms.health.BodyPart part, ItemStack stack, int action) {
		HealthCard.selected = part;
		HealthCard.start(this, player, part, stack, action);
	}

	public static void selectPart(com.yeyito.backrooms.health.@org.jspecify.annotations.Nullable BodyPart part) {
		HealthCard.selected = part;
	}

	/** Opens the Health tab with the sleep preview over it ({@code bed} = sleeping in that bed). */
	public static void openSleep(Player player, net.minecraft.core.@org.jspecify.annotations.Nullable BlockPos bed) {
		PaperDollScreen s = new PaperDollScreen(player);
		net.minecraft.client.Minecraft.getInstance().gui.setScreen(s);
		s.setTab(Tab.HEALTH);
		s.sleep = new SleepWindow(player, bed);
	}

	/** Tests: centre of the Health tab's Sleep button, absolute GUI px. */
	public int[] sleepButtonAt() {
		return DollTabs.sleepButtonCentre(leftPos, topPos);
	}

	void openSleep() {
		sleep = new SleepWindow(player, null);
		click();
	}

	public @org.jspecify.annotations.Nullable SleepWindow sleepWindow() {
		return sleep;
	}

	/** Opens a treatment minigame over the screen. */
	void startMinigame(Minigame m) {
		game = m;
	}

	public @org.jspecify.annotations.Nullable Minigame minigame() {
		return game;
	}

	public Tab tab() {
		return tab;
	}

	public void setTab(Tab tab) {
		if (this.tab == Tab.HEALTH && tab != Tab.HEALTH) PegFit.cancel();
		this.tab = tab;
		if (tab != Tab.INVENTORY && bench != null) bench.setFocused(false);
	}

	/** Tests: the centre of a tab, in screen GUI pixels. */
	public int[] tabCenter(Tab t) {
		return new int[]{leftPos + TAB_X + t.ordinal() * TAB_STEP + TAB_W / 2, topPos + TAB_Y + TAB_H / 2};
	}

	/** Tests: the Codex category shown, and the centre of category i's label in screen GUI pixels. */
	public int codexCategory() {
		return codexCategory[0];
	}

	public void setCodexCategory(int i) {
		codexCategory[0] = i;
	}

	public int[] codexCategoryCenter(int i) {
		int[] b = CodexTab.categoryBox(font, i, codexCategory[0]);
		return new int[]{leftPos + (b[0] + b[2]) / 2, topPos + (b[1] + b[3]) / 2};
	}

	/** Tests: the centre of the k-th found entry's slot in the Codex grid, in screen GUI pixels. */
	public int[] codexSlotCenter(int k) {
		return toScreen(CodexTab.slotCenter(k));
	}

	/** Tests: the Codex entry shown (a key such as entities/tenant), or null. */
	public @org.jspecify.annotations.Nullable String codexSelected() {
		return CodexTab.selected(player, codexCategory[0]);
	}

	/** Opens the Codex on an entry (a note used from the hand). */
	public static void openCodex(Player player, String key) {
		PaperDollScreen s = new PaperDollScreen(player);
		net.minecraft.client.Minecraft.getInstance().gui.setScreen(s);
		s.setTab(Tab.CODEX);
		int c = com.yeyito.backrooms.codex.Codex.CATEGORIES.indexOf(com.yeyito.backrooms.codex.Codex.category(key));
		if (c >= 0) {
			s.codexCategory[0] = c;
			CodexTab.select(c, key);
		}
	}

	/** Tests: a point in the panel relative to the screen (the workbench reports panel-relative points). */
	public int[] toScreen(int[] p) {
		return new int[]{leftPos + p[0], topPos + p[1]};
	}

	/** Low light where the player stands: enter at raw brightness 5 or less, leave at 8 or more. */
	private boolean lowLight;

	DollPalette palette() {
		return lowLight ? DollPalette.LOW : DollPalette.REGULAR;
	}

	public boolean lowLight() {
		return lowLight;
	}

	private void updateLight() {
		int light = player.level().getMaxLocalRawBrightness(BlockPos.containing(player.getEyePosition()));
		if (lowLight ? light >= 8 : light <= 5) lowLight = !lowLight;
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		if (patient != null && (patient.isRemoved() || !com.yeyito.backrooms.health.Care.inReach(player, patient)
				|| patient instanceof Player other && !com.yeyito.backrooms.health.Health.active(other))) {
			if (game != null) game.stop();
			onClose();
			return;
		}
		updateLight();
		if (station != null) station.tick();
	}

	@Override
	protected void init() {
		HealthCard.patient = patient;
		updateLight();
		fitScale();
		super.init();
		if (station != null) station.init(leftPos, topPos);
	}

	private void fitScale() {
		Window win = minecraft.getWindow();
		fit = 1;
		width = win.getGuiScaledWidth();
		height = win.getGuiScaledHeight();
		if (width >= MIN_W && height >= MIN_H) return;
		int s = win.getGuiScale();
		while (s > 1) {
			s--;
			win.setGuiScale(s);
			if (win.getGuiScaledWidth() >= MIN_W && win.getGuiScaledHeight() >= MIN_H) break;
		}
		width = win.getGuiScaledWidth();
		height = win.getGuiScaledHeight();
		rescaled = true;
		if (width < W || height < H) {
			fit = Math.min(Math.max(1, width) / (float) MIN_W, Math.max(1, height) / (float) MIN_H);
			width = (int) Math.ceil(width / fit);
			height = (int) Math.ceil(height / fit);
		}
	}

	private MouseButtonEvent toLayout(MouseButtonEvent e) {
		return fit == 1 ? e : new MouseButtonEvent(e.x() / fit, e.y() / fit, e.buttonInfo());
	}

	@Override
	public void removed() {
		super.removed();
		PegFit.cancel();
		if (HealthCard.patient == patient) HealthCard.patient = null;
		if (patient != null) HealthCard.selected = null;
		if (station != null) station.removed();
		if (bench != null) bench.setFocused(false);
		if (rescaled) {
			Window win = minecraft.getWindow();
			win.setGuiScale(win.calculateScale(minecraft.options.guiScale().get(), minecraft.isEnforceUnicode()));
			rescaled = false;
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int sx, int sy, float a) {
		int mouseX = (int) (sx / fit), mouseY = (int) (sy / fit);
		g.pose().pushMatrix();
		g.pose().scale(fit, fit);
		if (station != null) station.shown(tab == Tab.INVENTORY);
		super.extractRenderState(g, mouseX, mouseY, a);
		g.pose().popMatrix();
		if (station != null && tab == Tab.INVENTORY) station.tooltips(g, font, mouseX - leftPos, mouseY - topPos, sx, sy);
		com.yeyito.backrooms.client.moodle.MoodleRender.inventory(g, sx, sy);
		g.pose().pushMatrix();
		g.pose().scale(fit, fit);
		if (game != null) {
			g.nextStratum();
			game.draw(g, font, palette(), width, height, mouseX, mouseY);
			if (game.done) game = null;
		}
		if (sleep != null) {
			g.nextStratum();
			sleep.draw(g, font, palette(), width, height, mouseX, mouseY);
			if (sleep.done) sleep = null;
		}
		g.pose().popMatrix();
		xMouse = mouseX;
		yMouse = mouseY;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		extractBlurredBackground(g);
		g.pose().pushMatrix();
		g.pose().scale(fit, fit);
		mouseX = (int) (mouseX / fit);
		mouseY = (int) (mouseY / fit);
		DollPalette p = palette();
		if (lowLight) {
			// Title-screen darkness: the doll and the world sit in black under one soft overhead light.
			Draw.glow(g, leftPos + DOLL_X - 80, topPos + DOLL_FEET - 24, 160, 48, 0x1AFFF0C8);
			doll(g);
			g.nextStratum();
			darkness(g);
			if (tab == Tab.HEALTH) healthDoll(g, mouseX, mouseY);
		} else {
			g.fill(0, 0, width, height, 0x94000000);
			Draw.glow(g, leftPos + DOLL_X - 110, topPos + DOLL_FEET - 236, 220, 290, 0x3CFFECAA);
		}
		g.pose().pushMatrix();
		g.pose().translate(leftPos, topPos);
		Draw.glow(g, DOLL_X - 58, DOLL_FEET - 11, 116, 22, 0xC0000000);
		tabs(g, p);
		for (Slot s : menu.slots) {
			if (patient == null && s.x > HIDDEN && s.isActive() && (tab == Tab.INVENTORY || !isGridSlot(s))) Draw.slot(g, p, s.x, s.y);
		}
		switch (tab) {
			case INVENTORY -> {
				if (container || com.yeyito.backrooms.curio.Backpack.shown(menu)) Draw.divider(g, p, INNER_X + 10, INNER_X + INNER_W - 10, StorageLayout.DIVIDER_Y);
				if (bench != null) bench.draw(g, font, p, mouseX - leftPos, mouseY - topPos);
				if (station != null) station.draw(g, font, p, mouseX - leftPos, mouseY - topPos, a);
			}
			case HEALTH -> DollTabs.health(g, font, p, player, mouseX - leftPos, mouseY - topPos);
			case LEVEL -> DollTabs.level(g, font, p, player, LevelInfo.current());
			case CODEX -> CodexTab.draw(g, font, p, player, codexCategory[0], leftPos, topPos, mouseX - leftPos, mouseY - topPos);
		}
		g.pose().popMatrix();
		if (station != null && tab == Tab.INVENTORY) station.drawAbsolute(g, leftPos, topPos, mouseX, mouseY, a);
		if (!lowLight) {
			doll(g);
			if (tab == Tab.HEALTH) healthDoll(g, mouseX, mouseY);
		}
		g.pose().popMatrix();
	}

	@Override
	protected void extractTooltip(GuiGraphicsExtractor g, int x, int y) {
		super.extractTooltip(g, Math.round(x * fit), Math.round(y * fit));
	}

	private void healthDoll(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		g.nextStratum();
		g.pose().pushMatrix();
		g.pose().translate(leftPos, topPos);
		HealthCard.drawDoll(g, palette(), player, mouseX - leftPos, mouseY - topPos);
		g.pose().popMatrix();
	}

	private static final Identifier DARK = Identifier.fromNamespaceAndPath("backrooms", "textures/gui/doll_dark.png");

	/** design/tools/pdoll.py dim_world as an overlay: textured around the light, flat black (alpha 250) elsewhere. */
	private void darkness(GuiGraphicsExtractor g) {
		int x0 = leftPos + DOLL_X - 180, y0 = topPos + DOLL_FEET - 175 - 330, x1 = x0 + 360, y1 = y0 + 660;
		int outside = 0xFA000000;
		g.fill(0, 0, width, Math.max(0, y0), outside);
		g.fill(0, y1, width, height, outside);
		g.fill(0, y0, x0, y1, outside);
		g.fill(x1, y0, width, y1, outside);
		g.blit(RenderPipelines.GUI_TEXTURED, DARK, x0, y0, 0, 0, 360, 660, 64, 128, 64, 128, 0xFFFFFFFF);
	}

	/**
	 * The player standing in the world, turned a little toward the panel (mockup yaw -0.35, pitch 0.12). Unlike
	 * vanilla's doll it doesn't swing to face the cursor; only the head follows it, gently.
	 */
	private void doll(GuiGraphicsExtractor g) {
		int cx = leftPos + DOLL_X, y1 = topPos + DOLL_FEET + 12, y0 = y1 - 200;
		float headYaw = (float) Math.toDegrees(Math.atan((xMouse - cx) / 160f)) * 0.5f;
		float headPitch = (float) Math.toDegrees(Math.atan((yMouse - (topPos + DOLL_FEET - DOLL_H + 20)) / 160f)) * 0.4f;
		Quaternionf camera = new Quaternionf().rotateX((float) Math.toRadians(7));
		Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI).mul(camera);
		net.minecraft.world.entity.LivingEntity shown = patient != null ? patient : player;
		EntityRenderer<? super net.minecraft.world.entity.LivingEntity, ?> renderer = minecraft.getEntityRenderDispatcher().getRenderer(shown);
		EntityRenderState state = renderer.createRenderState(shown, 1.0f);
		com.yeyito.backrooms.client.render.CareRender.standing(state);
		state.shadowPieces.clear();
		state.outlineColor = 0;
		if (state instanceof LivingEntityRenderState living) {
			living.bodyRot = 180 - 20;
			living.yRot = Math.max(-30, Math.min(30, headYaw + 20)) - 20;
			living.xRot = Math.max(-20, Math.min(25, headPitch));
			living.pose = net.minecraft.world.entity.Pose.STANDING;   // the doll stands even while you crawl
			var standing = net.minecraft.world.entity.EntityDimensions.scalable(0.6f, 1.8f).scale(shown.getScale());
			living.boundingBoxWidth = standing.width();
			living.boundingBoxHeight = standing.height();
			if (living instanceof net.minecraft.client.renderer.entity.state.HumanoidRenderState h) {
				h.isVisuallySwimming = false;
				h.swimAmount = 0;
			}
			living.boundingBoxWidth /= living.scale;
			living.boundingBoxHeight /= living.scale;
			living.scale = 1;
		}
		Vector3f translation = new Vector3f(0, state.boundingBoxHeight / 2 + 0.0625f, 0);
		Draw.entity(g, state, DOLL_H / 1.8f, translation, rotation, camera, cx - 60, y0, cx + 60, y1);
	}

	private void tabs(GuiGraphicsExtractor g, DollPalette p) {
		Tab[] all = Tab.values();
		for (int i = 0; i < all.length; i++) {
			if (patient != null && all[i] != Tab.HEALTH) continue;
			int tx = TAB_X + i * TAB_STEP;
			boolean sel = all[i] == tab;
			g.fill(tx, TAB_Y, tx + TAB_W, PANEL_Y + (sel ? 2 : 0), sel ? Draw.alpha(p.panelBg(), 250) : p.tabBg());
			Draw.ring(g, tx, TAB_Y, TAB_W, TAB_H + (sel ? 2 : 0), sel ? p.goldDark() : p.edge());
			g.item(all[i].icon, tx + 5, TAB_Y + 4);
			if (!sel) g.fill(tx + 5, TAB_Y + 4, tx + 21, TAB_Y + 20, Draw.alpha(p.tabBg(), 135));
		}
		Draw.frame(g, p, PANEL_X, PANEL_Y, PANEL_W, PANEL_H, p.panelBg());
		int tx = TAB_X + tab.ordinal() * TAB_STEP;
		g.fill(tx + 1, PANEL_Y, tx + TAB_W - 1, PANEL_Y + 3, p.panelBg() | 0xFF000000);
	}

	/** Slots in the panel (the Inventory tab's grids); armor and gear around the doll show on every tab. */
	private static boolean isGridSlot(Slot s) {
		return s.x >= PANEL_X;
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor g, int xm, int ym) {
	}

	@Override
	protected void extractSlots(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		if (patient != null) return;
		for (Slot slot : menu.slots) {
			if (slot.isActive() && slot.x > HIDDEN && (tab == Tab.INVENTORY || !isGridSlot(slot))) extractSlot(g, slot, mouseX, mouseY);
		}
	}

	@Override
	protected boolean isHovering(int left, int top, int w, int h, double xm, double ym) {
		if (patient != null && w == 16) return false;
		if (tab != Tab.INVENTORY && left >= PANEL_X && w == 16) return false;
		return super.isHovering(left, top, w, h, xm, ym);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		event = toLayout(event);
		double mx = event.x() - leftPos, my = event.y() - topPos;
		if (game != null) {
			game.mouseClicked(event.x(), event.y(), event.button());
			return true;
		}
		if (sleep != null) {
			sleep.mouseClicked(event.x(), event.y(), event.button());
			if (sleep != null && sleep.done) sleep = null;
			return true;
		}
		if (tab == Tab.HEALTH && event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT
				&& DollTabs.onSleepButton(mx, my) && menu.getCarried().isEmpty()) {
			if (patient == null) openSleep();
			else if (!(patient instanceof Player)) {
				click();
				net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.yeyito.backrooms.health.Corpses.Search(patient.getId()));
			}
			return true;
		}
		if (tab == Tab.HEALTH && HealthCard.click(this, player, mx, my, event.button(), menu.getCarried())) return true;
		if (bench != null && tab == Tab.INVENTORY && bench.mouseClicked(mx, my, event.button())) return true;
		if (station != null && tab == Tab.INVENTORY && station.mouseClicked(mx, my, event.button())) return true;
		if (patient != null) return true;
		if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && menu.getCarried().isEmpty()) {
			for (Tab t : Tab.values()) {
				int tx = TAB_X + t.ordinal() * TAB_STEP;
				if (mx >= tx && mx < tx + TAB_W && my >= TAB_Y && my < TAB_Y + TAB_H) {
					if (t != tab) {
						setTab(t);
						click();
					}
					return true;
				}
			}
			if (tab == Tab.CODEX && CodexTab.click(font, player, codexCategory, mx, my)) {
				click();
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (game != null) {
			if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE || minecraft.options.keyInventory.matches(event)) game.stop();
			return true;
		}
		if (sleep != null) {
			if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE || minecraft.options.keyInventory.matches(event)) sleep = null;
			else if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN && com.yeyito.backrooms.sleep.Sleep.refusal(player) == null) sleep.sleep();
			return true;
		}
		if (bench != null && tab == Tab.INVENTORY && bench.keyPressed(event)) return true;
		if (station != null && tab == Tab.INVENTORY && station.keyPressed(event)) return true;
		return super.keyPressed(event);
	}

	@Override
	public boolean charTyped(net.minecraft.client.input.CharacterEvent event) {
		if (bench != null && tab == Tab.INVENTORY && bench.charTyped(event)) return true;
		if (station != null && tab == Tab.INVENTORY && station.charTyped(event)) return true;
		return super.charTyped(event);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		x /= fit;
		y /= fit;
		if (bench != null && tab == Tab.INVENTORY && bench.mouseScrolled(x - leftPos, y - topPos, scrollY)) return true;
		if (station != null && tab == Tab.INVENTORY && station.mouseScrolled(x - leftPos, y - topPos, scrollY)) return true;
		return super.mouseScrolled(x, y, scrollX, scrollY);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		event = toLayout(event);
		if (game != null) {
			game.mouseDragged(event.x(), event.y());
			return true;
		}
		if (station != null && tab == Tab.INVENTORY && station.mouseDragged(event.x() - leftPos, event.y() - topPos)) return true;
		return super.mouseDragged(event, dx / fit, dy / fit);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		event = toLayout(event);
		if (game != null) {
			game.mouseReleased();
			return true;
		}
		if (station != null) station.mouseReleased();
		return super.mouseReleased(event);
	}

	private void click() {
		com.yeyito.backrooms.client.sound.UiSounds.play(com.yeyito.backrooms.client.sound.UiSounds.TAB);
	}

	@Override
	protected boolean hasClickedOutside(double mx, double my, int xo, int yo) {
		// Clicking on empty panel space must not drop the carried stack; only clicks outside doll + panel do.
		boolean inPanel = mx >= xo + PANEL_X && mx < xo + PANEL_X + PANEL_W && my >= yo + TAB_Y && my < yo + PANEL_Y + PANEL_H;
		boolean inDoll = mx >= xo && mx < xo + PANEL_X && my >= yo && my < yo + H;
		return !inPanel && !inDoll;
	}

	public static boolean isExtraGridSlot(Slot s) {
		return s.index >= PlayerStorage.MENU_EXTRA_START && s.index < PlayerStorage.MENU_GEAR_START;
	}
}
