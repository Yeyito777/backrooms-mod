package com.yeyito.backrooms.client.inventory;

import com.yeyito.backrooms.block.BackroomsBlocks;
import com.yeyito.backrooms.client.rarity.RarityRender;
import com.yeyito.backrooms.codex.Codex;
import com.yeyito.backrooms.entity.Dangler;
import com.yeyito.backrooms.entity.Hummer;
import com.yeyito.backrooms.entity.Knocker;
import com.yeyito.backrooms.entity.Sop;
import com.yeyito.backrooms.entity.Tenant;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.item.LootRarity;
import com.yeyito.backrooms.world.Place;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import static com.yeyito.backrooms.client.inventory.Draw.*;
import static com.yeyito.backrooms.inventory.DollLayout.*;

/**
 * The Codex tab (design/inventory/paper-doll/4-codex.png): Items / Entities / Places / Levels / Notes, a grid of what
 * the player's install has found in any run (ClientCodex; in the order found, then a "?" for each one left; Items,
 * Entities, Places and Notes list what the current level holds, Levels lists every level), and the selected entry:
 * portrait (a picture for places), name, rarity (items, in their tier colour, which also tints their grid slots as in
 * the inventory), how often it is seen (creatures and places, plain words: Codex.sightingsKey), danger (creatures and
 * levels), description.
 */
public final class CodexTab {
	static final String[] CATEGORIES = {"Items", "Entities", "Places", "Levels", "Notes"};
	static final int COLS = 13, STEP = 18;
	private static final int DESC = 0xFFB8B0A0, UNKNOWN = 0xFF2C2A28;

	/** Selected entry per category (a key), kept while the game runs. */
	private static final String[] selected = new String[CATEGORIES.length];

	/** How dangerous each creature and level is, 0-5 skulls. */
	private static final Map<String, Integer> DANGER = Map.ofEntries(
			Map.entry("entities/tenant", 4),
			Map.entry("entities/sop", 3),
			Map.entry("entities/dangler", 4),
			Map.entry("entities/hummer", 0),
			Map.entry("entities/stowaway", 0),
			Map.entry("entities/shelf_crawler", 3),
			Map.entry("entities/burnout", 3),
			Map.entry("entities/knocker", 3),
			Map.entry("entities/lagger", 0),
			Map.entry("entities/undertow", 3),
			Map.entry("entities/custodian", 4),
			Map.entry("entities/vacancy", 5),
			Map.entry("entities/lookalike", 3),
			Map.entry("entities/night_watchman", 4),
			Map.entry("entities/hauler", 2),
			Map.entry("entities/linesman", 4),
			Map.entry("entities/shipment", 4),
			Map.entry("entities/plumber", 4),
			Map.entry("entities/stoker", 3),
			Map.entry("entities/boilerman", 5),
			Map.entry("entities/bellows", 4),
			Map.entry("levels/level_0", 1),
			Map.entry("levels/level_1", 2),
			Map.entry("levels/level_2", 3));

	/** Framing per creature: model scale (GUI pixels per block), the height (blocks) put at the box's centre, body yaw. */
	private record Framing(float scale, float focus, float yaw) {}

	private static final Map<String, Framing> PORTRAIT = Map.ofEntries(
			Map.entry("tenant", new Framing(30, 2.0f, 200)),
			Map.entry("sop", new Framing(24, 0.5f, 215)),
			Map.entry("dangler", new Framing(13.5f, 2.2f, 200)),
			Map.entry("hummer", new Framing(48, 0.2f, 215)),
			Map.entry("stowaway", new Framing(26, 0.45f, 215)),
			Map.entry("shelf_crawler", new Framing(14, 0.6f, 215)),
			Map.entry("burnout", new Framing(30, 1.9f, 200)),
			Map.entry("knocker", new Framing(15, 2.0f, 250)),
			Map.entry("lagger", new Framing(40, 0.2f, 215)),
			Map.entry("undertow", new Framing(24, 0.35f, 210)),
			Map.entry("custodian", new Framing(14, 1.55f, 215)),
			Map.entry("vacancy", new Framing(30, 1.0f, 200)),
			Map.entry("lookalike", new Framing(32, 1.4f, 200)),
			Map.entry("night_watchman", new Framing(15, 1.35f, 205)),
			Map.entry("hauler", new Framing(34, 0.8f, 215)),
			Map.entry("linesman", new Framing(15, 1.6f, 215)),
			Map.entry("shipment", new Framing(20, 1.0f, 205)),
			Map.entry("plumber", new Framing(16, 1.25f, 205)),
			Map.entry("stoker", new Framing(16, 1.4f, 205)),
			Map.entry("boilerman", new Framing(12.5f, 1.6f, 205)),
			Map.entry("bellows", new Framing(14, 1.1f, 200)));
	private static final Map<String, Framing> ICON = Map.ofEntries(
			Map.entry("tenant", new Framing(12, 2.1f, 200)),
			Map.entry("sop", new Framing(9, 0.45f, 215)),
			Map.entry("dangler", new Framing(5, 2.0f, 200)),
			Map.entry("hummer", new Framing(28, 0.2f, 215)),
			Map.entry("stowaway", new Framing(11, 0.45f, 215)),
			Map.entry("shelf_crawler", new Framing(6, 0.6f, 215)),
			Map.entry("burnout", new Framing(12, 2.0f, 200)),
			Map.entry("knocker", new Framing(5.5f, 2.0f, 250)),
			Map.entry("lagger", new Framing(20, 0.2f, 215)),
			Map.entry("undertow", new Framing(9, 0.35f, 210)),
			Map.entry("custodian", new Framing(5.5f, 1.5f, 215)),
			Map.entry("vacancy", new Framing(11, 1.0f, 200)),
			Map.entry("lookalike", new Framing(13, 1.5f, 200)),
			Map.entry("night_watchman", new Framing(7, 1.45f, 205)),
			Map.entry("hauler", new Framing(15, 0.8f, 215)),
			Map.entry("linesman", new Framing(6, 1.6f, 215)),
			Map.entry("shipment", new Framing(9, 1.0f, 205)),
			Map.entry("plumber", new Framing(7, 1.35f, 205)),
			Map.entry("stoker", new Framing(7, 1.5f, 205)),
			Map.entry("boilerman", new Framing(5.5f, 1.6f, 205)),
			Map.entry("bellows", new Framing(6, 1.1f, 200)));

	private CodexTab() {}

	/** An entry as drawn: name, icon (item) or creature, and the lines under the name. */
	record Entry(String key, Component name, ItemStack icon, @Nullable EntityType<?> creature, int danger,
			@Nullable LootRarity rarity, @Nullable String subtitle, Component body) {
		/** The place this entry is, or null. */
		@Nullable Place place() {
			return Codex.place(key);
		}
	}

	static Entry entry(String key) {
		String cat = Codex.category(key), id = Codex.id(key);
		Component body = Component.translatableWithFallback("codex.backrooms." + cat + "." + id, "");
		int danger = DANGER.getOrDefault(key, -1);
		switch (cat) {
			case Codex.ITEMS -> {
				Item item = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("backrooms", id));
				ItemStack s = new ItemStack(item);
				return new Entry(key, s.getHoverName(), s, null, -1, LootRarity.of(s), null, body);
			}
			case Codex.ENTITIES -> {
				EntityType<?> t = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.fromNamespaceAndPath("backrooms", id));
				return new Entry(key, t.getDescription(), ItemStack.EMPTY, t, danger, null, Component.translatable(Codex.sightingsKey(t)).getString(), body);
			}
			case Codex.PLACES -> {
				Place pl = Codex.place(key);
				Component name = Component.translatableWithFallback("codex.backrooms.place." + id, id);
				Component desc = Component.translatableWithFallback("codex.backrooms.place." + id + ".desc", "");
				String sightings = pl == null ? null : Component.translatable(Codex.sightingsKey(pl.tier)).getString();
				return new Entry(key, name, new ItemStack(BackroomsBlocks.WALLPAPER), null, -1, null, sightings, desc);
			}
			case Codex.LEVELS -> {
				String n = id.replace("level_", "");
				String name = Component.translatableWithFallback("level.backrooms." + id, "").getString();
				return new Entry(key, Component.literal("Level " + n), new ItemStack(BackroomsBlocks.WALLPAPER), null, danger, null, name, body);
			}
			default -> {
				Component title = Component.translatableWithFallback("codex.backrooms.notes." + id + ".title", id);
				return new Entry(key, title, new ItemStack(BackroomsItems.NOTE), null, -1, null, null, body);
			}
		}
	}

	static List<String> found(Player player, int category) {
		List<String> catalog = catalog(category);
		List<String> out = new ArrayList<>();
		for (String k : ClientCodex.found()) if (catalog.contains(k)) out.add(k);
		return out;
	}

	/** The level the player is in (level_N), or null outside the Backrooms levels. */
	static @Nullable String level() {
		ClientLevel l = Minecraft.getInstance().level;
		if (l == null) return null;
		Identifier dim = l.dimension().identifier();
		return dim.getNamespace().equals("backrooms") && Codex.LEVEL_IDS.contains(dim.getPath()) ? dim.getPath() : null;
	}

	/** What the grid lists: the current level's items, creatures and notes; every level. */
	static List<String> catalog(int category) {
		String cat = Codex.CATEGORIES.get(category);
		return Codex.catalog(cat, cat.equals(Codex.LEVELS) ? null : level());
	}

	/** Grid slots: one per entry the level holds; Levels keeps two full rows of "?" at least. */
	static int slots(int category) {
		int n = catalog(category).size();
		return Codex.CATEGORIES.get(category).equals(Codex.LEVELS) ? Math.max(2 * COLS, (n + COLS - 1) / COLS * COLS) : n;
	}

	static int rows(int category) {
		return (slots(category) + COLS - 1) / COLS;
	}

	static int gridX() {
		return INNER_X + (INNER_W - COLS * STEP) / 2 + 1;
	}

	static int gridY() {
		return INNER_Y + 20;
	}

	/** The selected entry of a category: the one picked, else the first found; null if nothing is found. */
	static @Nullable String selected(Player player, int category) {
		List<String> f = found(player, category);
		String s = selected[category];
		if (s != null && f.contains(s)) return s;
		return f.isEmpty() ? null : f.get(0);
	}

	public static void select(int category, String key) {
		selected[category] = key;
	}

	/** Tests: forget the picks. */
	public static void reset() {
		java.util.Arrays.fill(selected, null);
	}

	// ---------- drawing (box-relative; left/top place the creature models, which draw in screen space) ----------
	static void draw(GuiGraphicsExtractor g, Font f, DollPalette p, Player player, int category, int left, int top, int mx, int my) {
		int ix = INNER_X, iy = INNER_Y, x = ix;
		for (int i = 0; i < CATEGORIES.length; i++) {
			String c = CATEGORIES[i];
			if (i == category) {
				g.text(f, bold(c), x, iy, p.gold(), true);
				g.fill(x, iy + 10, x + f.width(bold(c)), iy + 11, p.gold());
				x += f.width(bold(c)) + 12;
			} else {
				text(g, f, c, x, iy, p.tanDark());
				x += f.width(c) + 12;
			}
		}
		List<String> found = found(player, category);
		String sel = selected(player, category);
		int gx0 = gridX(), gy = gridY(), rows = rows(category), slots = slots(category);
		@Nullable Entry hovered = null;
		for (int k = 0; k < slots; k++) {
			int sx = gx0 + (k % COLS) * STEP, sy = gy + (k / COLS) * STEP;
			Draw.slot(g, p, sx, sy);
			if (k < found.size()) {
				Entry e = entry(found.get(k));
				if (e.rarity() != null) RarityRender.slotTint(g, sx, sy, e.rarity());
				icon(g, e, sx, sy, left, top);
				if (found.get(k).equals(sel)) ring(g, sx - 1, sy - 1, 18, 18, p.gold());
				if (mx >= sx - 1 && mx < sx + 17 && my >= sy - 1 && my < sy + 17) hovered = e;
			} else {
				ctext(g, f, "?", sx + 8, sy + 4, UNKNOWN);
			}
		}
		if (sel != null) detail(g, f, p, entry(sel), gy + rows * STEP + 10, left, top);
		if (hovered != null) g.setTooltipForNextFrame(f, hovered.name(), mx + left, my + top);
	}

	private static void icon(GuiGraphicsExtractor g, Entry e, int sx, int sy, int left, int top) {
		Place pl = e.place();
		if (pl != null && PlacePictures.has(PlacePictures.icon(pl))) PlacePictures.draw(g, PlacePictures.icon(pl), sx, sy, 16, 16);
		else if (e.creature() != null) model(g, e.creature(), ICON, left + sx, top + sy, 16, 16);
		else g.item(e.icon(), sx, sy);
	}

	private static void detail(GuiGraphicsExtractor g, Font f, DollPalette p, Entry e, int y, int left, int top) {
		int ix = INNER_X, iw = INNER_W, pw = 52;
		Place pl = e.place();
		if (pl != null && PlacePictures.has(PlacePictures.picture(pl))) {
			// A place's picture is wider than a portrait: the same height, 5:3.
			pw = PlacePictures.W + 4;
			Draw.frame(g, p, ix, y, pw, 52, 0xFF030303);
			PlacePictures.draw(g, PlacePictures.picture(pl), ix + 2, y + 2, PlacePictures.W, PlacePictures.H);
		} else {
			Draw.frame(g, p, ix, y, 52, 52, 0xFF030303);
			glow(g, ix + 8, y + 10, 36, 32, 0x28FFFFE6);
			if (e.creature() != null) {
				model(g, e.creature(), PORTRAIT, left + ix + 3, top + y + 3, 46, 46);
			} else {
				g.pose().pushMatrix();
				g.pose().translate(ix + 2, y + 2);
				g.pose().scale(3, 3);
				g.item(e.icon(), 0, 0);
				g.pose().popMatrix();
			}
		}
		int tx = ix + pw + 8, room = ix + iw - tx;
		String name = e.name().getString();
		if (f.width(bold(name)) * 2 <= room) big(g, f, name, tx, y + 6, p.value());
		else g.text(f, bold(name), tx, y + 10, p.value(), true);
		int line = y + 28;
		if (e.subtitle() != null) {
			text(g, f, e.subtitle(), tx, line, p.tan());
			line += 12;
		}
		if (e.rarity() != null) {
			text(g, f, e.rarity().label(), tx, line, 0xFF000000 | e.rarity().rgb());
			line += 12;
		}
		if (e.danger() >= 0) {
			for (int i = 0; i < 5; i++) skull(g, tx + 1 + i * 7, line + 3, i < e.danger());
		}
		int by = y + 62, bottom = PANEL_Y + PANEL_H - 6;
		for (FormattedCharSequence l : f.split(e.body(), iw)) {
			if (by + 9 > bottom) break;
			g.text(f, l, ix, by, DESC, true);
			by += 10;
		}
	}

	private static void skull(GuiGraphicsExtractor g, int x, int y, boolean on) {
		int c = on ? DollPalette.BAD : UNKNOWN;
		String[] rows = {".ooo.", "ooooo", "o.o.o", "ooooo", ".o.o."};
		for (int j = 0; j < rows.length; j++)
			for (int i = 0; i < 5; i++) if (rows[j].charAt(i) == 'o') g.fill(x + i, y + j, x + i + 1, y + j + 1, c);
	}

	// ---------- creature models ----------
	private static final Map<EntityType<?>, Entity> MODELS = new HashMap<>();
	private static @Nullable ClientLevel modelsLevel;

	/** The previews are real entities and keep their client level alive. */
	public static void clearModels() {
		MODELS.clear();
		modelsLevel = null;
	}

	/** A client-only copy of the creature, posed in its looping animation (risen for the Sop, lowered for the Dangler). */
	private static @Nullable Entity modelOf(EntityType<?> type) {
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null) return null;
		if (level != modelsLevel) {
			MODELS.clear();
			modelsLevel = level;
		}
		return MODELS.computeIfAbsent(type, t -> {
			Entity e = t.create(level, EntitySpawnReason.LOAD);
			if (e == null) return null;
			e.setId(-1000 - MODELS.size());   // client-only, never in the level
			switch (e) {
				case Tenant tn -> tn.idleAnimationState.start(0);
				case Sop s -> s.crawlAnimationState.start(0);
				case Dangler d -> d.idleAnimationState.start(0);
				case Hummer h -> h.hoverAnimationState.start(0);
				case Knocker k -> k.showInCodex();
				case com.yeyito.backrooms.entity.Custodian cu -> cu.showInCodex();
				case com.yeyito.backrooms.entity.Vacancy v -> v.showInCodex();
				case com.yeyito.backrooms.entity.Lookalike l -> l.idleAnimationState.start(0);
				case com.yeyito.backrooms.entity.NightWatchman w -> w.showInCodex();
				case com.yeyito.backrooms.entity.Hauler ha -> ha.idleAnimationState.start(0);
				case com.yeyito.backrooms.entity.Linesman ln -> ln.idleAnimationState.start(0);
				case com.yeyito.backrooms.entity.Shipment s -> s.showInCodex();
				case com.yeyito.backrooms.entity.Lagger lg -> lg.clingAnimationState.start(0);
				case com.yeyito.backrooms.entity.Plumber pl -> pl.showInCodex();
				case com.yeyito.backrooms.entity.Undertow ut -> ut.showInCodex();
				case com.yeyito.backrooms.entity.Boilerman bm -> bm.showInCodex();
				default -> {}
			}
			return e;
		});
	}

	private static void model(GuiGraphicsExtractor g, EntityType<?> type, Map<String, Framing> framings, int x0, int y0, int w, int h) {
		Entity e = modelOf(type);
		if (e == null) return;
		Framing fr = framings.get(BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath());
		if (fr == null) return;
		Minecraft mc = Minecraft.getInstance();
		@SuppressWarnings("unchecked")
		EntityRenderer<Entity, EntityRenderState> r = (EntityRenderer<Entity, EntityRenderState>) mc.getEntityRenderDispatcher().getRenderer(e);
		EntityRenderState s = r.createRenderState(e, 1.0f);
		s.shadowPieces.clear();
		s.outlineColor = 0;
		s.ageInTicks = (Util.getMillis() % 1_000_000L) / 50f;
		if (s instanceof LivingEntityRenderState l) {
			l.bodyRot = fr.yaw();
			l.yRot = 0;
			l.xRot = 0;
		}
		Quaternionf camera = new Quaternionf().rotateX((float) Math.toRadians(8));
		Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI).mul(camera);
		// g.entity centres the box on (translation) in model space; shift so `focus` blocks up sits at the box centre.
		Vector3f translation = new Vector3f(0, fr.focus(), 0);
		g.entity(s, fr.scale(), translation, rotation, camera, x0, y0, x0 + w, y0 + h);
	}

	// ---------- clicks ----------
	/** A click in the tab (box-relative): picks a category or a found entry. True when handled. */
	static boolean click(Font f, Player player, int[] category, double mx, double my) {
		for (int i = 0; i < CATEGORIES.length; i++) {
			int[] b = categoryBox(f, i, category[0]);
			if (mx >= b[0] && mx < b[2] && my >= b[1] && my < b[3]) {
				if (i != category[0]) {
					category[0] = i;
					return true;
				}
				return false;
			}
		}
		List<String> found = found(player, category[0]);
		for (int k = 0; k < found.size(); k++) {
			int sx = gridX() + (k % COLS) * STEP, sy = gridY() + (k / COLS) * STEP;
			if (mx >= sx - 1 && mx < sx + 17 && my >= sy - 1 && my < sy + 17) {
				if (found.get(k).equals(selected(player, category[0]))) return false;
				selected[category[0]] = found.get(k);
				return true;
			}
		}
		return false;
	}

	/** Centre of found entry k's slot (box-relative), for tests. */
	static int[] slotCenter(int k) {
		return new int[]{gridX() + (k % COLS) * STEP + 8, gridY() + (k / COLS) * STEP + 8};
	}

	/** Hit box of category i (box-relative). */
	static int[] categoryBox(Font f, int i, int selected) {
		int x = INNER_X;
		for (int j = 0; j < i; j++) x += width(f, j, selected) + 12;
		return new int[]{x, INNER_Y - 1, x + width(f, i, selected), INNER_Y + 11};
	}

	private static int width(Font f, int i, int selected) {
		return i == selected ? f.width(bold(CATEGORIES[i])) : f.width(CATEGORIES[i]);
	}
}
