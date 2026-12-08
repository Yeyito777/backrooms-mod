package com.yeyito.backrooms.gametest.server;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.yeyito.backrooms.item.BackroomsItems;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;

/**
 * The mod's recipes (data/backrooms/recipe): every file loads, names real items, crafts from its own ingredients, and
 * whatever only a recipe makes can really be made from things a player can find.
 */
public class RecipeTests {
	/** Every recipe file under data/backrooms/recipe, by id (backrooms:level_0/rope), with its JSON. */
	private static Map<Identifier, JsonObject> files(MinecraftServer s) {
		Map<Identifier, JsonObject> out = new TreeMap<>();
		for (var e : s.getResourceManager().listResources("recipe", id -> id.getNamespace().equals("backrooms") && id.getPath().endsWith(".json")).entrySet()) {
			String path = e.getKey().getPath();
			Identifier id = Identifier.fromNamespaceAndPath("backrooms", path.substring("recipe/".length(), path.length() - ".json".length()));
			JsonObject j = null;
			try (Reader r = e.getValue().openAsReader()) {
				JsonElement el = JsonParser.parseReader(r);
				if (el.isJsonObject()) j = el.getAsJsonObject();
			} catch (Exception ex) {
				// left null: reported as not parsing
			}
			out.put(id, j);
		}
		return out;
	}

	private static Optional<RecipeHolder<?>> loaded(MinecraftServer s, Identifier id) {
		return s.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, id));
	}

	/** Every recipe file is valid JSON and loads (a recipe naming an unknown item, or malformed, is dropped at load). */
	@GameTest
	public void load(GameTestHelper helper) {
		Checks c = new Checks(helper);
		MinecraftServer s = Headless.server(helper);
		Map<Identifier, JsonObject> files = files(s);
		List<String> broken = new ArrayList<>(), dropped = new ArrayList<>();
		for (var e : files.entrySet()) {
			if (e.getValue() == null) broken.add(e.getKey().getPath());
			else if (loaded(s, e.getKey()).isEmpty()) dropped.add(e.getKey().getPath());
		}
		int mod = 0;
		for (RecipeHolder<?> h : s.getRecipeManager().getRecipes()) if (h.id().identifier().getNamespace().equals("backrooms")) mod++;
		c.check(!files.isEmpty() && broken.isEmpty(), "recipes: all " + files.size() + " recipe files are JSON" + (broken.isEmpty() ? "" : " (not: " + broken + ")"));
		c.check(dropped.isEmpty(), "recipes: every recipe file loads" + (dropped.isEmpty() ? "" : " (dropped at load: " + dropped + ")"));
		c.check(mod == files.size(), "recipes: the game has exactly the recipes in the files (" + mod + " loaded, " + files.size() + " files)");
		c.done();
	}

	/** Every result and ingredient in the files is a real item (or a non-empty item tag); shaped patterns fit 3 x 3 and use every key. */
	@GameTest
	public void names(GameTestHelper helper) {
		Checks c = new Checks(helper);
		MinecraftServer s = Headless.server(helper);
		List<String> bad = new ArrayList<>();
		for (var e : files(s).entrySet()) {
			JsonObject j = e.getValue();
			String id = e.getKey().getPath();
			if (j == null) continue;
			JsonObject result = j.has("result") && j.get("result").isJsonObject() ? j.getAsJsonObject("result") : null;
			if (result == null || !result.has("id") || !isItem(result.get("id").getAsString())) bad.add(id + ": result " + (result == null ? "missing" : result.get("id")));
			List<JsonElement> ings = new ArrayList<>();
			String type = j.has("type") ? j.get("type").getAsString() : "";
			if (type.equals("minecraft:crafting_shaped")) {
				var pattern = j.getAsJsonArray("pattern");
				var key = j.getAsJsonObject("key");
				Set<String> used = new HashSet<>();
				int w = 0;
				for (JsonElement row : pattern) {
					String r = row.getAsString();
					w = Math.max(w, r.length());
					for (char ch : r.toCharArray()) if (ch != ' ') {
						used.add(String.valueOf(ch));
						if (!key.has(String.valueOf(ch))) bad.add(id + ": pattern uses '" + ch + "' with no key");
					}
				}
				if (pattern.size() > 3 || w > 3) bad.add(id + ": pattern bigger than 3 x 3");
				for (var k : key.entrySet()) {
					if (!used.contains(k.getKey())) bad.add(id + ": key '" + k.getKey() + "' not in the pattern");
					ings.add(k.getValue());
				}
			} else if (type.equals("minecraft:crafting_shapeless")) {
				for (JsonElement i : j.getAsJsonArray("ingredients")) ings.add(i);
				if (ings.isEmpty() || ings.size() > 9) bad.add(id + ": " + ings.size() + " ingredients");
			} else bad.add(id + ": type " + type + " (not a crafting recipe: this test doesn't know it)");
			for (JsonElement i : ings) {
				List<String> names = new ArrayList<>();
				names(i, names);
				if (names.isEmpty()) bad.add(id + ": an empty ingredient");
				for (String n : names) if (!(n.startsWith("#") ? isTag(s, n.substring(1)) : isItem(n))) bad.add(id + ": ingredient " + n);
			}
		}
		c.check(bad.isEmpty(), "recipes: every result and ingredient is a real item or tag, shaped patterns fit 3 x 3" + (bad.isEmpty() ? "" : " (" + String.join("; ", bad) + ")"));
		c.done();
	}

	/** The item ids and #tags an ingredient names: a string, a list, or a Fabric custom ingredient (its base or its parts). */
	private static void names(JsonElement i, List<String> into) {
		if (i.isJsonPrimitive()) into.add(i.getAsString());
		else if (i.isJsonArray()) for (JsonElement x : i.getAsJsonArray()) names(x, into);
		else if (i.isJsonObject()) {
			JsonObject o = i.getAsJsonObject();
			for (String k : List.of("base", "ingredient", "ingredients")) if (o.has(k)) names(o.get(k), into);
			if (!o.has("base") && !o.has("ingredient") && !o.has("ingredients")) into.add(o.toString());
		}
	}

	private static boolean isItem(String id) {
		Identifier i = Identifier.tryParse(id);
		return i != null && BuiltInRegistries.ITEM.containsKey(i) && BuiltInRegistries.ITEM.getValue(i) != Items.AIR;
	}

	private static boolean isTag(MinecraftServer s, String id) {
		Identifier i = Identifier.tryParse(id);
		if (i == null) return false;
		return s.registryAccess().lookupOrThrow(Registries.ITEM).get(TagKey.create(Registries.ITEM, i)).map(t -> t.size() > 0).orElse(false);
	}

	/**
	 * Every mod recipe crafts: one of each ingredient laid out as the recipe asks (a shaped one at the grid's top left)
	 * finds that recipe in a crafting grid (no other recipe takes the same layout) and makes its result.
	 */
	@GameTest
	public void craft(GameTestHelper helper) {
		Checks c = new Checks(helper);
		MinecraftServer s = Headless.server(helper);
		ServerLevel level = Headless.level0(helper);
		List<String> bad = new ArrayList<>();
		int n = 0;
		for (Identifier id : files(s).keySet()) {
			Optional<RecipeHolder<?>> h = loaded(s, id);
			if (h.isEmpty()) continue;   // reported by load
			n++;
			CraftingInput input = layout(h.get().value());
			if (input == null) {
				bad.add(id.getPath() + ": not a shaped or shapeless crafting recipe");
				continue;
			}
			var found = s.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
			if (found.isEmpty()) bad.add(id.getPath() + ": its own ingredients make nothing");
			else if (!found.get().id().identifier().equals(id)) bad.add(id.getPath() + ": its ingredients make " + found.get().id().identifier().getPath() + " instead");
			else {
				ItemStack out = found.get().value().assemble(input);
				ItemStack want = ((Recipe<CraftingInput>) h.get().value()).assemble(input);
				if (out.isEmpty() || !ItemStack.isSameItemSameComponents(out, want) || out.getCount() != want.getCount()) bad.add(id.getPath() + ": makes " + out);
			}
		}
		c.check(n > 0 && bad.isEmpty(), "recipes: all " + n + " craft from their own ingredients in a crafting grid" + (bad.isEmpty() ? "" : " (" + String.join("; ", bad) + ")"));
		c.done();
	}

	/** One of each ingredient (its first choice) as the recipe lays them out; null for a recipe that isn't crafting. */
	private static CraftingInput layout(Recipe<?> r) {
		List<ItemStack> grid = new ArrayList<>();
		for (int i = 0; i < 9; i++) grid.add(ItemStack.EMPTY);
		if (r instanceof ShapedRecipe sr) {
			int w = sr.getWidth(), h = sr.getHeight();
			List<Optional<Ingredient>> ings = sr.getIngredients();
			for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) grid.set(y * 3 + x, first(ings.get(y * w + x).orElse(null)));
		} else if (r instanceof ShapelessRecipe sl) {
			List<Ingredient> ings = sl.placementInfo().ingredients();
			for (int i = 0; i < ings.size() && i < 9; i++) grid.set(i, first(ings.get(i)));
		} else return null;
		return CraftingInput.of(3, 3, grid);
	}

	private static ItemStack first(Ingredient i) {
		return i == null ? ItemStack.EMPTY : new ItemStack(i.items().findFirst().orElseThrow());
	}

	/**
	 * What a player can get: anything in a backrooms loot table (containers, creatures, blocks), what code hands out,
	 * then anything a recipe makes from those, over and over. Every mod item only a recipe makes must be in it, and
	 * every recipe must be makeable from it.
	 */
	@GameTest
	public void obtainable(GameTestHelper helper) {
		Checks c = new Checks(helper);
		MinecraftServer s = Headless.server(helper);
		Set<String> loot = new HashSet<>();
		for (var r : s.getResourceManager().listResources("loot_table", id -> id.getNamespace().equals("backrooms") && id.getPath().endsWith(".json")).values()) {
			try (Reader reader = r.openAsReader()) {
				strings(JsonParser.parseReader(reader), loot);
			} catch (Exception e) {
				// a broken loot table adds nothing
			}
		}
		Set<Item> have = new HashSet<>();
		for (String str : loot) {
			Identifier i = Identifier.tryParse(str);
			if (i != null && BuiltInRegistries.ITEM.containsKey(i)) have.add(BuiltInRegistries.ITEM.getValue(i));
		}
		have.addAll(DropsTests.BY_CODE);
		Set<Item> lootOnly = new HashSet<>(have);
		// recipes as (ingredients, result): grow what the player has until nothing new can be made
		Map<Identifier, List<Ingredient>> ins = new HashMap<>();
		Map<Identifier, Item> outs = new HashMap<>();
		for (Identifier id : files(s).keySet()) {
			Optional<RecipeHolder<?>> h = loaded(s, id);
			if (h.isEmpty()) continue;
			Recipe<?> r = h.get().value();
			CraftingInput in = layout(r);
			if (in == null) continue;
			List<Ingredient> ings = new ArrayList<>(r.placementInfo().ingredients());
			ins.put(id, ings);
			outs.put(id, ((Recipe<CraftingInput>) r).assemble(in).getItem());
		}
		Set<Identifier> makeable = new HashSet<>();
		for (boolean grew = true; grew; ) {
			grew = false;
			for (var e : ins.entrySet()) {
				if (makeable.contains(e.getKey())) continue;
				if (e.getValue().stream().allMatch(i -> i.items().anyMatch(it -> have.contains(it.value())))) {
					makeable.add(e.getKey());
					have.add(outs.get(e.getKey()));
					grew = true;
				}
			}
		}
		List<String> stuck = new ArrayList<>();
		for (Identifier id : ins.keySet()) if (!makeable.contains(id)) {
			List<String> need = new ArrayList<>();
			for (Ingredient i : ins.get(id)) if (i.items().noneMatch(it -> have.contains(it.value()))) need.add(i.items().findFirst().map(it -> BuiltInRegistries.ITEM.getKey(it.value()).toString()).orElse("?"));
			stuck.add(id.getPath() + " (needs " + String.join(", ", need) + ")");
		}
		c.check(stuck.isEmpty(), "recipes: every recipe can be made from things a player can find" + (stuck.isEmpty() ? "" : ": " + String.join("; ", stuck)));
		List<String> recipeOnly = new ArrayList<>(), unmade = new ArrayList<>();
		for (Item i : BackroomsItems.ALL) {
			if (lootOnly.contains(i) || i instanceof net.minecraft.world.item.SpawnEggItem) continue;
			String key = BuiltInRegistries.ITEM.getKey(i).getPath();
			if (!outs.containsValue(i)) continue;   // no recipe either: DropsTests.sources reports it
			recipeOnly.add(key);
			if (!have.contains(i)) unmade.add(key);
		}
		c.check(!recipeOnly.isEmpty() && unmade.isEmpty(), "recipes: all " + recipeOnly.size() + " items only a recipe makes can really be crafted" + (unmade.isEmpty() ? "" : " (not: " + unmade + ")"));
		c.done();
	}

	private static void strings(JsonElement e, Set<String> into) {
		if (e == null) return;
		if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isString()) into.add(e.getAsString());
		else if (e.isJsonArray()) for (JsonElement x : e.getAsJsonArray()) strings(x, into);
		else if (e.isJsonObject()) for (var x : e.getAsJsonObject().entrySet()) strings(x.getValue(), into);
	}
}
