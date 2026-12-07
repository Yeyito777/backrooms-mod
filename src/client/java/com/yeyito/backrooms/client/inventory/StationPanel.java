package com.yeyito.backrooms.client.inventory;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import com.yeyito.backrooms.inventory.StationLayout;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * A workstation's controls in the paper doll's Inventory-tab free space (StationLayout): furnace, brewing stand,
 * enchanting table, anvil, grindstone, smithing table, stonecutter, loom, cartography table, crafter, beacon,
 * villager trades and mount inventories. The doll screen draws the panel, slots and your grid; a panel adds the
 * station's own pieces (progress, buttons, lists, previews) in the same dark-and-gold style and handles their input.
 * Coordinates are box-relative like the rest of the doll; {@link #ox}/{@link #oy} is the station's origin.
 */
public abstract class StationPanel {
	protected final PaperDollScreen screen;
	protected final AbstractContainerMenu menu;
	protected final Minecraft mc = Minecraft.getInstance();
	protected final int ox, oy;

	protected StationPanel(PaperDollScreen screen, AbstractContainerMenu menu, StationLayout.Kind kind) {
		this.screen = screen;
		this.menu = menu;
		this.ox = kind.ox;
		this.oy = kind.oy;
	}

	static @Nullable StationPanel of(PaperDollScreen screen, AbstractContainerMenu menu) {
		StationLayout.Kind kind = StationLayout.kind(menu);
		if (kind == null) return null;
		return switch (kind) {
			case FURNACE -> new FurnacePanel(screen, menu);
			case BREWING -> new BrewingPanel(screen, menu);
			case ENCHANTING -> new EnchantingPanel(screen, menu);
			case ANVIL -> new AnvilPanel(screen, menu);
			case GRINDSTONE -> new GrindstonePanel(screen, menu);
			case SMITHING -> new SmithingPanel(screen, menu);
			case STONECUTTER -> new StonecutterPanel(screen, menu);
			case LOOM -> new LoomPanel(screen, menu);
			case CARTOGRAPHY -> new CartographyPanel(screen, menu);
			case CRAFTER -> new CrafterPanel(screen, menu);
			case BEACON -> new BeaconPanel(screen, menu);
			case MERCHANT -> new MerchantPanel(screen, menu);
			case MOUNT -> new MountPanel(screen, menu);
		};
	}

	// ---------- hooks (box-relative mouse unless noted) ----------
	/** Screen init/resize; left/top are the box's screen position (widgets need screen coordinates). */
	void init(int left, int top) {}

	void tick() {}

	/** Drawn in the box's translated pose, over the slot backgrounds, under the items. */
	abstract void draw(GuiGraphicsExtractor g, Font font, DollPalette p, int mx, int my, float a);

	/** Picture-in-picture pieces (entities, book, banner) take screen coordinates; drawn after {@link #draw}. */
	void drawAbsolute(GuiGraphicsExtractor g, int left, int top, int mouseX, int mouseY, float a) {}

	/** Tooltips and cursors after everything else; sx/sy are the screen mouse position. */
	void tooltips(GuiGraphicsExtractor g, Font font, int mx, int my, int sx, int sy) {}

	boolean mouseClicked(double mx, double my, int button) {
		return false;
	}

	boolean mouseDragged(double mx, double my) {
		return false;
	}

	void mouseReleased() {}

	boolean mouseScrolled(double mx, double my, double dy) {
		return false;
	}

	boolean keyPressed(KeyEvent event) {
		return false;
	}

	boolean charTyped(CharacterEvent event) {
		return false;
	}

	/** Before the screen's own slot click (the crafter toggles its slots here). */
	void slotClicked(Slot slot, int slotId, int button, ContainerInput input) {}

	/** True if the panel drew this slot itself (or wants nothing drawn). */
	boolean drawSlot(GuiGraphicsExtractor g, Slot slot) {
		return false;
	}

	/** The Inventory tab was shown or hidden (widgets follow). */
	void shown(boolean visible) {}

	void removed() {}

	// ---------- shared pieces ----------
	protected int x(int local) {
		return ox + local;
	}

	protected int y(int local) {
		return oy + local;
	}

	protected static boolean in(double mx, double my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	protected void click() {
		sound(SoundEvents.UI_BUTTON_CLICK, 1.0f);
	}

	protected void sound(Holder<SoundEvent> s, float pitch) {
		mc.getSoundManager().play(SimpleSoundInstance.forUI(s, pitch));
	}

	protected void sound(SoundEvent s, float pitch) {
		mc.getSoundManager().play(SimpleSoundInstance.forUI(s, pitch));
	}

	protected static void hand(GuiGraphicsExtractor g) {
		g.requestCursor(CursorTypes.POINTING_HAND);
	}

	/** Lit / unlit colour of the arrow-and-flame family. */
	static final int UNLIT = 0xFF2E2B27, EMBER = 0xFFE08A2E, REDSTONE = 0xFFD8362A, ERROR = 0xFFB8453A;

	/**
	 * Progress arrow pointing right (24 x 16 box like vanilla's): a shaft and a head, unlit, then gold up to frac of
	 * its width.
	 */
	static void arrow(GuiGraphicsExtractor g, DollPalette p, int x, int y, float frac, int lit) {
		int filled = Math.round(23 * Math.max(0, Math.min(1, frac)));
		for (int i = 0; i < 23; i++) {
			int half = i < 14 ? 2 : 6 - (i - 14) * 6 / 8;
			g.fill(x + i, y + 8 - half, x + i + 1, y + 9 + half, i < filled ? lit : UNLIT);
		}
	}

	/** Small vertical flame (14 x 14), unlit, then lit from the bottom up to frac of its height. */
	private static final String[] FLAME = {
			"......o.......",
			"......o.......",
			".....oo.......",
			".....ooo......",
			"....oooo..o...",
			"....ooooo.o...",
			"...ooooooooo..",
			"...ooooooooo..",
			"..ooooo.ooooo.",
			"..oooo...oooo.",
			"..oooo...oooo.",
			"..ooooo.ooooo.",
			"...ooooooooo..",
			".....ooooo....",
	};

	static void flame(GuiGraphicsExtractor g, int x, int y, float frac, int lit) {
		int litRows = frac <= 0 ? 0 : (int) Math.ceil(frac * 13) + 1;
		for (int j = 0; j < 14; j++) {
			int col = j >= 14 - litRows ? (j < 14 - litRows + 2 ? Draw.lerp(lit, 0xFFFFE3A0, 0.35f) : lit) : UNLIT;
			String row = FLAME[j];
			for (int i = 0; i < 14; i++) if (row.charAt(i) == 'o') g.fill(x + i, y + j, x + i + 1, y + j + 1, col);
		}
	}

	/** Error mark: a thin X centred on (cx, cy). */
	static void cross(GuiGraphicsExtractor g, int cx, int cy) {
		for (int i = -4; i <= 4; i++) {
			g.fill(cx + i, cy + i, cx + i + 1, cy + i + 1, ERROR);
			g.fill(cx + i + 1, cy + i, cx + i + 2, cy + i + 1, Draw.alpha(ERROR, 140));
			g.fill(cx - i, cy + i, cx - i + 1, cy + i + 1, ERROR);
			g.fill(cx - i + 1, cy + i, cx - i + 2, cy + i + 1, Draw.alpha(ERROR, 140));
		}
	}

	/** Bigger frame around a result slot (item at x, y), like vanilla's 26 x 26 output box. */
	static void resultSlot(GuiGraphicsExtractor g, DollPalette p, int x, int y) {
		g.fill(x - 5, y - 5, x + 21, y + 21, p.slotBg());
		Draw.ring(g, x - 5, y - 5, 26, 26, p.goldDark());
		Draw.ring(g, x - 1, y - 1, 18, 18, p.edge());
	}

	/** A button box: black, edge ring; gold-dark while hovered, gold with studs when selected; dim when inactive. */
	static void button(GuiGraphicsExtractor g, DollPalette p, int x, int y, int w, int h, boolean active, boolean hovered, boolean selected) {
		g.fill(x, y, x + w, y + h, selected ? 0xFF14110B : 0xFF030303);
		int ring = !active ? 0xFF181716 : selected ? p.gold() : hovered ? Draw.lerp(p.goldDark(), p.gold(), 0.45f) : p.edge();
		Draw.ring(g, x, y, w, h, ring);
		if (selected) {
			g.fill(x, y, x + 2, y + 1, 0xFFFFE9B0);
			g.fill(x + w - 2, y + h - 1, x + w, y + h, 0xFFFFE9B0);
		}
	}

	/** Text button (Craft-style): label centred, gold ring when it can be used. */
	static void textButton(GuiGraphicsExtractor g, Font font, DollPalette p, String label, int x, int y, int w, int h, boolean active, boolean hovered) {
		g.fill(x, y, x + w, y + h, 0xFF030303);
		Draw.ring(g, x, y, w, h, !active ? p.edge() : hovered ? p.gold() : p.goldDark());
		Draw.ctext(g, font, label, x + w / 2, y + (h - 8) / 2, !active ? p.tanDark() : hovered ? 0xFFFFFFFF : p.value());
	}

	/** Thin scrollbar: a dark track, gold thumb while there is something to scroll. */
	static void scrollbar(GuiGraphicsExtractor g, DollPalette p, int x, int y, int w, int h, float frac, int thumbH, boolean enabled, boolean hot) {
		g.fill(x, y, x + w, y + h, p.slotBg());
		Draw.ring(g, x, y, w, h, p.edge());
		int ty = y + 1 + Math.round((h - 2 - thumbH) * Math.max(0, Math.min(1, frac)));
		if (enabled) g.fill(x + 1, ty, x + w - 1, ty + thumbH, hot ? p.gold() : p.goldDark());
		else g.fill(x + 1, y + 1, x + w - 1, y + 1 + thumbH, 0xFF1C1A18);
	}

	/** Black box with an edge ring (previews: the mount, armor stand, map). */
	static void well(GuiGraphicsExtractor g, DollPalette p, int x, int y, int w, int h) {
		g.fill(x, y, x + w, y + h, 0xFF030303);
		Draw.ring(g, x - 1, y - 1, w + 2, h + 2, p.edge());
	}

	/** An item drawn faint into an empty slot (what goes there). */
	static void ghost(GuiGraphicsExtractor g, DollPalette p, ItemStack stack, int x, int y) {
		g.fakeItem(stack, x, y);
		g.fill(x, y, x + 16, y + 16, Draw.alpha(p.slotBg(), 190));
	}
}
