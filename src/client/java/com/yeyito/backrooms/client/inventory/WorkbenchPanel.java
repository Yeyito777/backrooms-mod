package com.yeyito.backrooms.client.inventory;

import com.mojang.blaze3d.platform.InputConstants;
import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.crafting.WorkbenchRecipes;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import org.jspecify.annotations.Nullable;

import static com.yeyito.backrooms.inventory.DollLayout.*;
import static com.yeyito.backrooms.inventory.StorageLayout.*;

/**
 * Crafting C1 v2 (design/crafting/C1v2-*.png), the workbench in the Inventory tab's free space. Left: a search bar
 * that finds any crafting recipe, over the mod's recipes split into General and the current level's. Right: the
 * 3x3 grid and a Craft button, no result slot. Hovering a recipe ghosts it into the grid (clicking one keeps it
 * there); you move the items in yourself and press Craft. Coordinates are box-relative, like the rest of the doll.
 */
public final class WorkbenchPanel {
	private static final int LX = INNER_X + 6, LY = FREE_TOP + 6, LW = 112, LIST_TOP = LY + 18, LIST_BOTTOM = FREE_BOTTOM - 8;
	private static final int SPLIT_X = INNER_X + 124, CRAFT_W = 54, CRAFT_H = 14, CRAFT_X = BENCH_X + 27 - CRAFT_W / 2, CRAFT_Y = BENCH_Y + 62;
	private static final int ROW = 11, HEADER = 12, SECTION_GAP = 4;

	private static volatile List<WorkbenchRecipes.Entry> recipes = List.of();
	/** QA: pretend to be on this level (levels don't exist yet). */
	public static @Nullable Integer levelOverride;

	private record Row(int y, @Nullable String header, @Nullable Recipe recipe) {}

	private record Recipe(String name, String key, RecipeDisplay display, boolean mod, int level) {}

	private final AbstractContainerMenu menu;
	private final Minecraft mc = Minecraft.getInstance();
	private String query = "";
	private boolean focused;
	private int scroll;
	private @Nullable Recipe pinned, hovered;
	private List<Recipe> resolved = List.of();
	private List<WorkbenchRecipes.Entry> resolvedFrom = List.of();

	WorkbenchPanel(AbstractContainerMenu menu) {
		this.menu = menu;
	}

	public static void registerReceiver() {
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(WorkbenchRecipes.Payload.TYPE,
				(payload, context) -> recipes = List.copyOf(payload.recipes()));
	}

	// ---------- recipes ----------
	private List<Recipe> all() {
		List<WorkbenchRecipes.Entry> src = recipes;
		if (src != resolvedFrom && mc.level != null) {
			ContextMap ctx = SlotDisplayContext.fromLevel(mc.level);
			List<Recipe> out = new ArrayList<>();
			for (WorkbenchRecipes.Entry e : src) {
				ItemStack result = result(e.display()).resolveForFirstStack(ctx);
				if (result.isEmpty()) continue;
				String name = result.getHoverName().getString();
				boolean mod = e.id().getNamespace().equals(Backrooms.MOD_ID);
				int level = -1;
				String path = e.id().getPath();
				if (mod && path.startsWith("level_") && path.indexOf('/') > 6) {
					try {
						level = Integer.parseInt(path.substring(6, path.indexOf('/')));
					} catch (NumberFormatException ignored) {}
				}
				out.add(new Recipe(name, name.toLowerCase(Locale.ROOT), e.display(), mod, level));
			}
			out.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
			resolved = out;
			resolvedFrom = src;
		}
		return resolved;
	}

	private static SlotDisplay result(RecipeDisplay d) {
		return d.result();
	}

	private int level() {
		return levelOverride != null ? levelOverride : LevelInfo.current().number();
	}

	private List<Row> rows() {
		List<Row> out = new ArrayList<>();
		int y = LIST_TOP - scroll;
		List<Recipe> all = all();
		if (!query.isEmpty()) {
			String q = query.toLowerCase(Locale.ROOT);
			List<Recipe> hits = new ArrayList<>();
			Set<String> seen = new HashSet<>();
			// names starting with the query first, then names with a word starting with it ("lan": Soul Lantern, not Planks)
			for (Recipe r : all) if (r.key.startsWith(q) && seen.add(r.key)) hits.add(r);
			for (Recipe r : all) if (wordStarts(r.key, q) && seen.add(r.key)) hits.add(r);
			for (Recipe r : hits) {
				out.add(new Row(y, null, r));
				y += ROW;
			}
			return out;
		}
		List<Recipe> general = new ArrayList<>(), here = new ArrayList<>();
		int level = level();
		for (Recipe r : all) {
			if (r.mod && r.level < 0) general.add(r);
			else if (r.mod && level >= 0 && r.level == level) here.add(r);
		}
		y = section(out, y, Component.translatable("menu.backrooms.workbench.general").getString(), general);
		section(out, y, Component.translatable("menu.backrooms.workbench.level", level).getString(), here);
		return out;
	}

	private static boolean wordStarts(String name, String q) {
		for (String word : name.split("[^\\p{L}\\p{N}]+")) if (word.startsWith(q)) return true;
		return false;
	}

	private static int section(List<Row> out, int y, String title, List<Recipe> list) {
		if (list.isEmpty()) return y;
		out.add(new Row(y, title, null));
		y += HEADER;
		for (Recipe r : list) {
			out.add(new Row(y, null, r));
			y += ROW;
		}
		return y + SECTION_GAP;
	}

	private int contentHeight() {
		List<Row> rows = rows();
		if (rows.isEmpty()) return 0;
		return rows.getLast().y + scroll + ROW - LIST_TOP;
	}

	// ---------- drawing ----------
	void draw(GuiGraphicsExtractor g, Font font, DollPalette p, int mx, int my) {
		// search bar
		g.fill(LX, LY, LX + LW, LY + 12, 0xFF010101);
		Draw.ring(g, LX, LY, LW, 12, p.edge());
		if (query.isEmpty() && !focused) Draw.text(g, font, Component.translatable("menu.backrooms.workbench.search").getString(), LX + 3, LY + 2, p.tanDark());
		else {
			Draw.text(g, font, query, LX + 3, LY + 2, p.value());
			if (focused && Util.getMillis() / 500 % 2 == 0) {
				int cx = LX + 4 + font.width(query);
				g.fill(cx, LY + 2, cx + 1, LY + 10, p.value());
			}
		}
		// recipe list
		hovered = null;
		g.enableScissor(LX - 2, LIST_TOP - 2, LX + LW + 4, LIST_BOTTOM);
		for (Row row : rows()) {
			if (row.y + ROW < LIST_TOP - 2 || row.y > LIST_BOTTOM) continue;
			if (row.header != null) {
				Draw.text(g, font, row.header, LX, row.y, p.tanDark());
				g.fill(LX + font.width(row.header) + 4, row.y + 4, LX + LW, row.y + 5, p.edge());
				continue;
			}
			Recipe r = row.recipe;
			boolean over = mx >= LX && mx < LX + LW && my >= row.y - 1 && my < row.y + ROW - 1 && my >= LIST_TOP - 2 && my < LIST_BOTTOM;
			if (over) hovered = r;
			if (over || r == pinned) {
				g.fill(LX, row.y + 3, LX + 4, row.y + 5, p.value());
				Draw.text(g, font, fit(font, r.name, LW - 8), LX + 8, row.y, p.value());
			} else {
				Draw.text(g, font, fit(font, r.name, LW), LX, row.y, p.tan());
			}
		}
		g.disableScissor();
		// quiet split between book and bench
		g.fill(SPLIT_X, FREE_TOP + 8, SPLIT_X + 1, FREE_BOTTOM - 8, p.edge());
		ghost(g, p);
		// Craft
		boolean ready = menu.slots.get(0).hasItem();
		g.fill(CRAFT_X, CRAFT_Y, CRAFT_X + CRAFT_W, CRAFT_Y + CRAFT_H, 0xFF030303);
		Draw.ring(g, CRAFT_X, CRAFT_Y, CRAFT_W, CRAFT_H, ready ? p.gold() : p.edge());
		Draw.ctext(g, font, Component.translatable("menu.backrooms.workbench.craft").getString(), BENCH_X + 27, CRAFT_Y + 3, ready ? p.value() : p.tanDark());
	}

	private static String fit(Font font, String s, int w) {
		if (font.width(s) <= w) return s;
		return font.plainSubstrByWidth(s, w - font.width("..")).stripTrailing() + "..";
	}

	/** The hovered (or kept) recipe, faint, in the grid's empty cells. Tags cycle through their items once a second. */
	private void ghost(GuiGraphicsExtractor g, DollPalette p) {
		Recipe r = hovered != null ? hovered : pinned;
		if (r == null || mc.level == null) return;
		ContextMap ctx = SlotDisplayContext.fromLevel(mc.level);
		List<SlotDisplay> cells = new ArrayList<>();
		for (int i = 0; i < 9; i++) cells.add(null);
		if (r.display instanceof ShapedCraftingRecipeDisplay shaped) {
			for (int y = 0; y < shaped.height(); y++) {
				for (int x = 0; x < shaped.width(); x++) cells.set(y * 3 + x + (3 - shaped.width()) / 2, shaped.ingredients().get(y * shaped.width() + x));
			}
		} else if (r.display instanceof ShapelessCraftingRecipeDisplay shapeless) {
			List<SlotDisplay> in = shapeless.ingredients();
			for (int i = 0; i < Math.min(9, in.size()); i++) cells.set(i, in.get(i));
		}
		long tick = Util.getMillis() / 1000;
		for (int i = 0; i < 9; i++) {
			SlotDisplay d = cells.get(i);
			Slot slot = menu.slots.get(1 + i);
			if (d == null || slot.hasItem()) continue;
			List<ItemStack> options = d.resolveForStacks(ctx);
			if (options.isEmpty()) continue;
			ItemStack stack = options.get((int) (tick % options.size()));
			g.item(stack, slot.x, slot.y);
			g.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, Draw.alpha(p.slotBg(), 175));
		}
	}

	// ---------- input ----------
	boolean mouseClicked(double mx, double my, int button) {
		boolean inSearch = mx >= LX && mx < LX + LW && my >= LY && my < LY + 12;
		if (inSearch) {
			setFocused(true);
			if (button == InputConstants.MOUSE_BUTTON_RIGHT) setQuery("");
			return true;
		}
		setFocused(false);
		if (mx >= CRAFT_X && mx < CRAFT_X + CRAFT_W && my >= CRAFT_Y && my < CRAFT_Y + CRAFT_H) {
			if (menu.slots.get(0).hasItem()) {
				mc.gameMode.handleInventoryButtonClick(menu.containerId, 0);
				click();
			}
			return true;
		}
		if (hovered != null && button == InputConstants.MOUSE_BUTTON_LEFT) {
			pinned = pinned == hovered ? null : hovered;
			click();
			return true;
		}
		return false;
	}

	boolean mouseScrolled(double mx, double my, double dy) {
		if (mx < LX || mx >= SPLIT_X || my < LIST_TOP || my >= LIST_BOTTOM) return false;
		int max = Math.max(0, contentHeight() - (LIST_BOTTOM - LIST_TOP));
		scroll = Math.max(0, Math.min(max, scroll - (int) Math.signum(dy) * ROW * 2));
		return true;
	}

	boolean keyPressed(KeyEvent event) {
		if (!focused) return false;
		if (event.isEscape()) {
			setFocused(false);
			return true;
		}
		if (event.input() == 42 && !query.isEmpty()) {
			setQuery(query.substring(0, query.length() - 1));
			com.yeyito.backrooms.client.sound.UiSounds.play(com.yeyito.backrooms.client.sound.UiSounds.TYPE);
		}
		return true; // typing must not trigger inventory keys
	}

	boolean charTyped(CharacterEvent event) {
		if (!focused) return false;
		String s = event.codepointAsString();
		if (!s.isBlank() || (s.equals(" ") && !query.isEmpty())) {
			if (query.length() < 24) {
				setQuery(query + s);
				com.yeyito.backrooms.client.sound.UiSounds.play(com.yeyito.backrooms.client.sound.UiSounds.TYPE);
			}
		}
		return true;
	}

	/** QA and tests. */
	public void setQuery(String q) {
		query = q;
		scroll = 0;
	}

	public void focus() {
		setFocused(true);
	}

	/** Focus with the game's text input on: in 26.3 (SDL) typed characters only arrive while it is started. */
	void setFocused(boolean f) {
		if (focused == f) return;
		focused = f;
		mc.textInputManager().onTextInputFocusChange(this, f);
	}

	/** Tests: centres of the search bar and the Craft button, panel-relative GUI pixels; focus and the pinned recipe. */
	public int[] searchCenter() {
		return new int[]{LX + LW / 2, LY + 6};
	}

	public int[] craftCenter() {
		return new int[]{CRAFT_X + CRAFT_W / 2, CRAFT_Y + CRAFT_H / 2};
	}

	/** Tests: centre of a recipe's row in the list, panel-relative GUI pixels. */
	public int[] recipeCenter(String name) {
		for (Row row : rows()) if (row.recipe != null && row.recipe.name.equals(name)) return new int[]{LX + LW / 2, row.y + 4};
		throw new IllegalArgumentException("no listed recipe " + name);
	}

	public boolean focused() {
		return focused;
	}

	public @Nullable String pinned() {
		return pinned == null ? null : pinned.name;
	}

	/** QA: keep the recipe with this name in the grid. */
	public boolean pin(String name) {
		for (Recipe r : all()) {
			if (r.name.equals(name)) {
				pinned = r;
				return true;
			}
		}
		return false;
	}

	/** QA: the names the list shows, top to bottom (section headers in brackets). */
	public List<String> shown() {
		List<String> out = new ArrayList<>();
		for (Row row : rows()) out.add(row.header != null ? "[" + row.header + "]" : row.recipe.name);
		return out;
	}

	private void click() {
		com.yeyito.backrooms.client.sound.UiSounds.play(com.yeyito.backrooms.client.sound.UiSounds.SELECT);
	}
}
