package com.yeyito.backrooms.client.inventory;

import com.yeyito.backrooms.health.Body;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Health;
import com.yeyito.backrooms.health.Part;
import com.yeyito.backrooms.health.Treatment;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

import static com.yeyito.backrooms.client.inventory.Draw.*;
import static com.yeyito.backrooms.inventory.DollLayout.*;

/**
 * The Health tab's part card (design/health/1-limb.png, 3-torso.png) under the vitals, the part picking and injury
 * icons on the doll, and starting treatments. Coordinates are box-relative like the rest of the paper doll.
 */
final class HealthCard {
	static final int TITLE_Y = 151, BARS_Y = 165, TILES_Y = 184, TILE = 32, LINE_Y = 221, KIT_Y = 236;

	/** The part whose card shows; null = follow the worst part. */
	static @Nullable BodyPart selected;
	static int tile;
	private static @Nullable BodyPart tileOf;

	private HealthCard() {}

	/**
	 * Someone else being looked after (another player, or a body: design/health/CARE.md), or null for your own body. The
	 * card, doll and minigames then show theirs; the kit row is still what you carry.
	 */
	static net.minecraft.world.entity.@Nullable LivingEntity patient;

	/** The body the card shows: the patient's, else your own. */
	static Body body(Player p) {
		return patient != null ? bodyOf(patient) : own(p);
	}

	/** Your own body, whoever the card shows. */
	static Body own(Player p) {
		Body b = p.getAttached(Health.BODY);
		return b != null ? b : new Body();
	}

	static Body bodyOf(net.minecraft.world.entity.Entity e) {
		if (e instanceof Player p) return own(p);
		var d = com.yeyito.backrooms.health.Corpses.data(e);
		return d != null ? d.body : new Body();
	}

	static com.yeyito.backrooms.health.Patient who() {
		if (patient == null) return com.yeyito.backrooms.health.Patient.SELF;
		if (!(patient instanceof Player p)) return com.yeyito.backrooms.health.Patient.BODY;
		return com.yeyito.backrooms.health.Care.down(p) ? com.yeyito.backrooms.health.Patient.OUT : com.yeyito.backrooms.health.Patient.AWAKE;
	}

	/** Why not, for the card (the patient's body; your own hands' pain). */
	static @Nullable String refusal(Player player, Body b, BodyPart bp, int action, ItemStack stack) {
		return Treatment.refusal(b, bp, action, stack, who(), own(player).pain());
	}

	static BodyPart part(Player p) {
		return selected != null ? selected : body(p).worstPart();
	}

	// ---------- tiles ----------
	/** One thing shown on the card: an injury or organ. */
	record Tile(String sprite, String name, String line, int action) {}

	static List<Tile> tiles(Body b, BodyPart bp) {
		Part t = b.part(bp);
		List<Tile> out = new ArrayList<>();
		if (t.lost()) out.add(t.peg ? new Tile("peg", "Peg Leg", "Stands in for the leg.", Treatment.NONE)
				: new Tile("stump", "Lost", t.bleed > 0 ? "Tie it off or dress it." : "Gone.", Treatment.NONE));
		if (t.bleed > 0) {
			int s = Math.max(1, stage(t.bleed));
			String name = s >= 4 ? "Hemorrhaging" : s == 3 ? "Bleeding Heavily" : s == 2 ? "Bleeding" : "Grazed";
			String how = t.tourniquet > 0 ? "Tied off." : t.stitched ? "Stitched shut." : bp.limb() ? "Dress, stitch or tie off." : "Dress or stitch it.";
			out.add(new Tile("bleed_" + s + (t.dressed() && t.dressing > 0.3f ? "_dressed" : ""), name, String.format("%.2f L/min. %s", t.effectiveBleed(), how), Treatment.NONE));
		}
		if (t.internal > 0) out.add(new Tile("internal", "Bleeding inside", "No dressing reaches it.", Treatment.NONE));
		if (t.bone == Part.BROKEN) out.add(new Tile(t.boneHeal > 0.5f ? "fracture_healing" : "fracture", "Broken",
				!t.splint ? "Splint it, or it sets crooked." : t.splintQ < 0.35f ? "Splinted badly. It may set crooked." : "Splinted. It knits faster.", Treatment.NONE));
		if (t.soiled()) out.add(new Tile("dressed_soiled", "Soiled Dressing", "Take it off before it festers.", Treatment.UNDRESS));
		if (t.splintStiff()) out.add(new Tile("splinted", "Knit", "The splint stiffens it now. Take it off.", Treatment.UNSPLINT));
		if (t.crooked) out.add(new Tile("crooked", "Set Crooked", "It knit out of line. Weaker for good.", Treatment.NONE));
		if (t.bone == Part.DISLOCATED) out.add(new Tile("dislocation", "Dislocated", "Set it by hand.", Treatment.SET));
		for (int i = 0; i < t.shards; i++) out.add(new Tile("shard", "Shard", "Pull it out, or use tweezers.", Treatment.PULL));
		if (t.rotting()) out.add(new Tile("rot", "Rotting", bp.limb() ? "Cut it off before it spreads." : "It spreads into the blood.", Treatment.NONE));
		else if (t.revealedInfection()) {
			int lv = t.infection < 50 ? 1 : t.infection < 80 ? 2 : 3;
			out.add(new Tile("infection_" + lv, "Infected", t.disinfected > 0 ? "Clean. It is going down." : "Won't heal until disinfected.", Treatment.NONE));
		}
		if (t.bitten > 0) out.add(new Tile("bite", "Bitten", "Bites go bad. Disinfect it.", Treatment.NONE));
		if (t.burn > 8) out.add(new Tile("burn", "Burned", "Dress it and keep it clean.", Treatment.NONE));
		if (t.frost > 8) out.add(new Tile("frostbite", "Frostbite", "Get warm.", Treatment.NONE));
		if (!t.lost() && t.muscle < 60) out.add(new Tile("bruise", "Bruised", "Weak until it heals.", Treatment.NONE));
		if (t.concussion > 0) out.add(new Tile("concussion", "Concussion", "Rest. The world swims for a while.", Treatment.NONE));
		if (bp == BodyPart.HEAD) organ(out, b, Body.BRAIN, "Brain");
		if (bp == BodyPart.TORSO) {
			var dead = patient != null && !(patient instanceof Player) ? com.yeyito.backrooms.health.Corpses.data(patient) : null;
			if (dead != null) out.add(new Tile("organ_heart_stopped", "Heart", dead.beyond() ? "Gone." : "Stopped. Push on the chest.",
					dead.beyond() ? Treatment.NONE : Treatment.CPR));
			else organ(out, b, Body.HEART, "Heart");
			organ(out, b, Body.LUNGS, "Lungs");
			organ(out, b, Body.STOMACH, "Stomach");
		}
		return out;
	}

	private static void organ(List<Tile> out, Body b, int i, String name) {
		String st = Body.organState(b.organs[i]);
		String line = switch (st) {
			case "ok" -> "Fine.";
			case "strained" -> "Strained. It recovers with rest.";
			case "failing" -> switch (i) {
				case Body.HEART -> "Failing. It stumbles and skips.";
				case Body.LUNGS -> "Failing. You can't get your breath.";
				case Body.STOMACH -> "Failing. Nothing sits right.";
				default -> "Failing. Thoughts slip.";
			};
			default -> "Stopped.";
		};
		out.add(new Tile("organ_" + Body.ORGAN_NAMES[i] + "_" + st, name, line, Treatment.NONE));
	}

	static int stage(float bleed) {
		return bleed < 0.004f ? 0 : bleed < 0.05f ? 1 : bleed < 0.15f ? 2 : bleed < 0.4f ? 3 : 4;
	}

	// ---------- the kit row ----------
	/** Medical items carried (one entry per item, with the count) plus the best cutting tool carried (sword, axe, box cutter). */
	static List<ItemStack> kit(Player p) {
		Map<Item, Integer> counts = new LinkedHashMap<>();
		ItemStack sword = ItemStack.EMPTY;
		var inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			int a = Treatment.action(s);
			if (a == Treatment.NONE) continue;
			if (a == Treatment.SAW) {
				if (sword.isEmpty() || Treatment.sawSpeed(s) > Treatment.sawSpeed(sword)) sword = s;   // the best cutting tool
				continue;
			}
			counts.merge(s.getItem(), s.getCount(), Integer::sum);
		}
		List<ItemStack> out = new ArrayList<>();
		for (var e : counts.entrySet()) {
			ItemStack shown = new ItemStack(e.getKey(), Math.max(1, e.getValue()));
			out.add(shown);
		}
		if (!sword.isEmpty()) out.add(sword.copyWithCount(1));
		return out;
	}

	static int kitX(int n) {
		return INNER_X + (INNER_W - n * 18) / 2;
	}

	// ---------- drawing ----------
	static void draw(GuiGraphicsExtractor g, Font f, DollPalette p, Player player, int mx, int my) {
		Body b = body(player);
		BodyPart bp = part(player);
		Part t = b.part(bp);
		if (tileOf != bp) {
			tileOf = bp;
			tile = 0;
		}
		int ix = INNER_X, iw = INNER_W;
		g.text(f, bold(bp.title()), ix, TITLE_Y, p.gold(), true);
		// treatments on it
		int ax = ix + f.width(bold(bp.title())) + 8;
		for (String s : applied(t)) {
			int w = icon(g, s, ax, TITLE_Y - 1, 1);
			int[] sz = HealthSprites.SIZE.getOrDefault(s, new int[]{16, 16});
			if (mx >= ax && mx < ax + w && my >= TITLE_Y - 1 && my < TITLE_Y - 1 + sz[1]) {
				String name = switch (s.replaceAll("_\\d$", "")) {
					case "dressed" -> "Dressed. Click to take it off.";
					case "dressed_soiled" -> "Dressing soiled. Click to take it off.";
					case "splinted" -> t.bone == Part.OK ? "Splinted, knit. Click to take it off."
							: t.splintQ >= 0.75f ? "Splinted well" : t.splintQ >= 0.35f ? "Splinted" : "Splinted badly";
					case "tourniquet" -> {
						int left = Math.max(0, Health.TOURNIQUET_SAFE - t.tourniquet) / 20;
						yield left > 0 ? String.format("Tourniquet, %d:%02d left", left / 60, left % 60) : "Tourniquet, on too long";
					}
					case "sutured" -> "Stitched";
					case "pegged" -> "Peg leg. Click to take it off.";
					default -> "Disinfected";
				};
				Draw.tooltip(g, f, net.minecraft.network.chat.Component.literal(name), mx, my);
			}
			ax += w + 3;
		}
		int hw = (iw - 14) / 2;
		if (t.lost()) {
			text(g, f, "Skin", ix, BARS_Y, p.tanDark());
			text(g, f, "Muscle", ix + hw + 14, BARS_Y, p.tanDark());
			bar(g, p, ix, BARS_Y + 10, hw, 0, DollPalette.BAD, 3);
			bar(g, p, ix + hw + 14, BARS_Y + 10, hw, 0, DollPalette.WARN, 3);
		} else {
			text(g, f, "Skin", ix, BARS_Y, p.tan());
			rtext(g, f, Math.round(t.skin) + "%", ix + hw, BARS_Y, p.value());
			text(g, f, "Muscle", ix + hw + 14, BARS_Y, p.tan());
			rtext(g, f, Math.round(t.muscle) + "%", ix + iw, BARS_Y, p.value());
			bar(g, p, ix, BARS_Y + 10, hw, t.skin / 100f, DollPalette.BAD, 3);
			bar(g, p, ix + hw + 14, BARS_Y + 10, hw, t.muscle / 100f, DollPalette.WARN, 3);
		}
		List<Tile> tiles = tiles(b, bp);
		int max = iw / (TILE + 4);
		if (tile >= tiles.size()) tile = 0;
		for (int i = 0; i < Math.min(max, tiles.size()); i++) {
			int x = ix + i * (TILE + 4);
			boolean sel = i == tile;
			g.fill(x, TILES_Y, x + TILE, TILES_Y + TILE, 0xFF0B0A09);
			ring(g, x, TILES_Y, TILE, TILE, sel ? p.gold() : p.edge());
			String s = tiles.get(i).sprite();
			int[] sz = HealthSprites.SIZE.getOrDefault(s, new int[]{16, 16});
			int k = sz[0] * 2 <= TILE - 4 && sz[1] * 2 <= TILE - 4 ? 2 : 1;
			icon(g, s, x + (TILE - sz[0] * k) / 2, TILES_Y + (TILE - sz[1] * k) / 2, k);
		}
		if (tiles.isEmpty()) {
			PegFit.cancel();
			text(g, f, "Nothing wrong.", ix, LINE_Y - 22, p.tanDark());
		} else if (PegFit.busy(bp)) {
			PegFit.draw(g, f, p);
		} else {
			Tile sel = tiles.get(tile);
			g.text(f, bold(sel.name()), ix, LINE_Y, p.value(), true);
			int lx = ix + f.width(bold(sel.name())) + 5;
			String line = sel.line();
			if (f.width(line) > ix + iw - lx) line = f.plainSubstrByWidth(line, ix + iw - lx - f.width("...")) + "...";
			text(g, f, line, lx, LINE_Y, p.tan());
		}
		// kit row
		List<ItemStack> kit = kit(player);
		int kx = kitX(kit.size());
		ItemStack hovered = ItemStack.EMPTY;
		String why = null;
		for (int i = 0; i < kit.size(); i++) {
			ItemStack s = kit.get(i);
			int x = kx + i * 18;
			slot(g, p, x + 1, KIT_Y + 1);
			int action = Treatment.action(s);
			String no = action == Treatment.NONE ? "" : Treatment.bodyWide(action) && patient == null ? null
					: refusal(player, b, bp, action, s);
			g.item(s, x + 1, KIT_Y + 1);
			if (s.getCount() > 1) g.itemDecorations(f, s, x + 1, KIT_Y + 1);
			if (no != null) g.fill(x + 1, KIT_Y + 1, x + 17, KIT_Y + 17, 0xA0000000);
			if (mx >= x && mx < x + 18 && my >= KIT_Y && my < KIT_Y + 18) {
				g.fill(x + 1, KIT_Y + 1, x + 17, KIT_Y + 17, 0x40FFFFFF);
				hovered = s;
				why = no;
			}
		}
		if (!hovered.isEmpty()) {
			List<net.minecraft.network.chat.Component> lines = new ArrayList<>();
			lines.add(hovered.getHoverName());
			if (why != null && !why.isEmpty()) lines.add(net.minecraft.network.chat.Component.literal(why).withColor(0x9A8F7A));
			g.setComponentTooltipForNextFrame(f, lines, mx, my);
		}
	}

	static List<String> applied(Part t) {
		List<String> out = new ArrayList<>();
		if (t.dressed()) out.add(t.soiled() ? "dressed_soiled" : "dressed");
		if (t.splint) out.add("splinted");
		if (t.tourniquet > 0) {
			float left = Math.max(0, 1 - t.tourniquet / (float) Health.TOURNIQUET_SAFE);
			out.add("tourniquet_" + Math.round(left * 4));
		}
		if (t.stitched) out.add("sutured");
		if (t.disinfected > 0) out.add("disinfected");
		if (t.peg) out.add("pegged");
		return out;
	}

	/** Draws a health sprite at k GUI px per icon px; returns its width. */
	static int icon(GuiGraphicsExtractor g, String sprite, int x, int y, int k) {
		int[] sz = HealthSprites.SIZE.getOrDefault(sprite, new int[]{16, 16});
		g.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.fromNamespaceAndPath("backrooms", "health/" + sprite), x, y, sz[0] * k, sz[1] * k);
		return sz[0] * k;
	}

	// ---------- the doll ----------
	/** Model pixel in GUI px for the doll (scale DOLL_H / 1.8 per block, the player model at 15/16). */
	private static final float PX = DOLL_H / 1.8f * 0.9375f / 16f;

	/** Box-relative rectangle {x0, y0, x1, y1} of a part on the doll. */
	static int[] box(BodyPart bp) {
		int cx = DOLL_X, feet = DOLL_FEET;
		float w = 0.94f * PX;   // the doll is turned 20 degrees
		return switch (bp) {
			case HEAD -> new int[]{Math.round(cx - 4 * w - 2), Math.round(feet - 32 * PX - 2), Math.round(cx + 4 * w + 2), Math.round(feet - 24 * PX)};
			case TORSO -> new int[]{Math.round(cx - 4 * w), Math.round(feet - 24 * PX), Math.round(cx + 4 * w), Math.round(feet - 12 * PX)};
			case RIGHT_ARM -> new int[]{Math.round(cx - 8 * w - 1), Math.round(feet - 24 * PX), Math.round(cx - 4 * w), Math.round(feet - 12 * PX)};
			case LEFT_ARM -> new int[]{Math.round(cx + 4 * w), Math.round(feet - 24 * PX), Math.round(cx + 8 * w + 1), Math.round(feet - 12 * PX)};
			case RIGHT_LEG -> new int[]{Math.round(cx - 4 * w), Math.round(feet - 12 * PX), cx, feet};
			case LEFT_LEG -> new int[]{cx, Math.round(feet - 12 * PX), Math.round(cx + 4 * w), feet};
		};
	}

	static @Nullable BodyPart partAt(double mx, double my) {
		for (BodyPart bp : BodyPart.ALL) {
			int[] r = box(bp);
			if (mx >= r[0] && mx < r[2] && my >= r[1] && my < r[3]) return bp;
		}
		return null;
	}

	/** Over the doll: the gold rim on the shown part, a faint one under the cursor, and each part's worst injury. */
	static void drawDoll(GuiGraphicsExtractor g, DollPalette p, Player player, int mx, int my) {
		Body b = body(player);
		BodyPart shown = part(player), hover = partAt(mx, my);
		if (hover != null && hover != shown) {
			int[] r = box(hover);
			ring(g, r[0], r[1], r[2] - r[0], r[3] - r[1], alpha(p.gold(), 90));
		}
		int[] r = box(shown);
		ring(g, r[0] - 1, r[1] - 1, r[2] - r[0] + 2, r[3] - r[1] + 2, p.gold());
		for (BodyPart bp : BodyPart.ALL) {
			Part t = b.part(bp);
			List<String> icons = new ArrayList<>();
			if (t.lost()) {
				if (!t.peg) icons.add("stump");
			} else if (t.rotting()) icons.add("rot");
			else if (t.bone == Part.BROKEN) icons.add("fracture");
			else if (t.bone == Part.DISLOCATED) icons.add("dislocation");
			if (t.bleed > 0.004f) icons.add("bleed_" + Math.max(1, stage(t.bleed)) + (t.dressing > 0.3f ? "_dressed" : ""));
			if (!t.rotting() && t.revealedInfection()) icons.add("infection_" + (t.infection < 50 ? 1 : t.infection < 80 ? 2 : 3));
			if (t.shards > 0 && icons.size() < 2) icons.add("shard");
			if (t.burn > 8 && icons.size() < 2) icons.add("burn");
			int[] q = box(bp);
			int cx = (q[0] + q[2]) / 2, cy = (q[1] + q[3]) / 2;
			if (bp == BodyPart.HEAD && t.concussion > 0) {
				int[] sz = HealthSprites.SIZE.get("concussion");
				float bob = (float) Math.sin(Util.getMillis() / 300.0) * 1.5f;
				icon(g, "concussion", cx - sz[0], Math.round(q[1] - sz[1] * 2 - 2 + bob), 2);
			}
			for (int i = 0; i < Math.min(2, icons.size()); i++) {
				int[] sz = HealthSprites.SIZE.getOrDefault(icons.get(i), new int[]{12, 12});
				int x = cx - sz[0] + (i == 0 ? (icons.size() > 1 ? -5 : 0) : 7), y = cy - sz[1] + i * 10;
				icon(g, icons.get(i), x, y, 2);
			}
		}
	}

	// ---------- clicks ----------
	/** Health tab clicks (box-relative); true when used. */
	static boolean click(PaperDollScreen screen, Player player, double mx, double my, int button, ItemStack carried) {
		BodyPart onDoll = partAt(mx, my);
		boolean onCard = mx >= PANEL_X && mx < PANEL_X + PANEL_W && my >= TITLE_Y - 4 && my < KIT_Y - 2;
		if (!carried.isEmpty() && Treatment.action(carried) != Treatment.NONE && (onDoll != null || onCard)) {
			if (onDoll != null) selected = onDoll;
			start(screen, player, part(player), carried);
			return true;
		}
		if (button != com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) return false;
		// the treatment icons by the part's name: click to take one off (tourniquet, dressing, a knit bone's splint, a peg)
		{
			BodyPart bp = part(player);
			net.minecraft.client.gui.Font f = net.minecraft.client.Minecraft.getInstance().font;
			int ax = INNER_X + f.width(bold(bp.title())) + 8;
			for (String s : applied(body(player).part(bp))) {
				int[] sz = HealthSprites.SIZE.getOrDefault(s, new int[]{16, 16});
				if (mx >= ax && mx < ax + sz[0] && my >= TITLE_Y - 1 && my < TITLE_Y - 1 + sz[1]) {
					if (s.startsWith("tourniquet")) {
						send(bp, Treatment.TOURNIQUET, new ItemStack(com.yeyito.backrooms.item.BackroomsItems.TOURNIQUET), 1, -1);
						click();
						return true;
					}
					if (s.equals("pegged")) {   // the peg comes off whole, back into the bag
						send(bp, Treatment.FIT, new ItemStack(com.yeyito.backrooms.item.BackroomsItems.PEG_LEG), 1, -1);
						click();
						return true;
					}
					int off = s.startsWith("dressed") ? Treatment.UNDRESS : s.equals("splinted") ? Treatment.UNSPLINT : Treatment.NONE;
					if (off != Treatment.NONE) {
						start(screen, player, bp, ItemStack.EMPTY, off);
						click();
						return true;
					}
				}
				ax += sz[0] + 3;
			}
		}
		if (onDoll != null) {
			selected = onDoll;
			click();
			return true;
		}
		Body b = body(player);
		BodyPart bp = part(player);
		List<Tile> tiles = tiles(b, bp);
		for (int i = 0; i < tiles.size(); i++) {
			int x = INNER_X + i * (TILE + 4);
			if (mx >= x && mx < x + TILE && my >= TILES_Y && my < TILES_Y + TILE) {
				if (i == tile && tiles.get(i).action() != Treatment.NONE) start(screen, player, bp, ItemStack.EMPTY, tiles.get(i).action());
				else click();
				tile = i;
				return true;
			}
		}
		List<ItemStack> kit = kit(player);
		int kx = kitX(kit.size());
		for (int i = 0; i < kit.size(); i++) {
			int x = kx + i * 18;
			if (mx >= x && mx < x + 18 && my >= KIT_Y && my < KIT_Y + 18) {
				start(screen, player, bp, kit.get(i));
				return true;
			}
		}
		return false;
	}

	private static void click() {
		com.yeyito.backrooms.client.sound.UiSounds.play(com.yeyito.backrooms.client.sound.UiSounds.TAB);
	}

	static void useFromHand(PaperDollScreen screen, Player player, ItemStack stack) {
		Body b = body(player);
		int action = Treatment.action(stack);
		BodyPart best = null;
		float worst = -1;
		for (BodyPart bp : BodyPart.ALL) {
			float sev = b.part(bp).severity();
			if (refusal(player, b, bp, action, stack) == null && sev > worst) {
				worst = sev;
				best = bp;
			}
		}
		selected = best != null ? best : b.worstPart();
		if (best != null) start(screen, player, best, stack);
	}

	static void start(PaperDollScreen screen, Player player, BodyPart bp, ItemStack stack) {
		start(screen, player, bp, stack, Treatment.action(stack));
	}

	/** Use this item (or bare hands) on the part: a minigame for hand treatments, straight away for the rest. */
	static void start(PaperDollScreen screen, Player player, BodyPart bp, ItemStack stack, int action) {
		if (action == Treatment.NONE) return;
		Body b = body(player);
		if (!Treatment.bodyWide(action) || patient != null) {
			String no = refusal(player, b, bp, action, stack);
			if (no != null && !(action == Treatment.TOURNIQUET && b.part(bp).tourniquet > 0)) {
				player.sendOverlayMessage(net.minecraft.network.chat.Component.literal(no));
				return;
			}
		}
		switch (action) {
			case Treatment.WRAP, Treatment.STITCH, Treatment.SET, Treatment.PULL, Treatment.SAW, Treatment.SPLINT, Treatment.CPR ->
					screen.startMinigame(new Minigame(action, bp, stack, player, patient));
			case Treatment.FIT -> PegFit.begin(bp, stack);
			case Treatment.TOURNIQUET -> send(bp, action, stack, 1, b.part(bp).tourniquet > 0 ? -1 : 1);
			default -> send(bp, action, stack, 1, 0);
		}
	}

	static void send(BodyPart bp, int action, ItemStack stack, float amount, int count) {
		Identifier id = stack.isEmpty() ? BuiltInRegistries.ITEM.getKey(Items.AIR) : BuiltInRegistries.ITEM.getKey(stack.getItem());
		ClientPlayNetworking.send(new Treatment.Treat(bp.ordinal(), action, id, amount, count, patient != null ? patient.getId() : -1));
	}
}
