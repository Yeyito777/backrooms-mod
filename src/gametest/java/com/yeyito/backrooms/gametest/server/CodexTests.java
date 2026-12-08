package com.yeyito.backrooms.gametest.server;

import com.yeyito.backrooms.codex.Codex;
import com.yeyito.backrooms.codex.LevelCatalog;
import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.item.LootRarity;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * The Codex's logic (moved from CodexQa where it needed no screen): what each level lists, every creature's rarity, and
 * how entries are found (scan) and carried between worlds (merge). The client QA keeps the toasts, the sync to the
 * client, the install file and the tab.
 */
public class CodexTests {
	/** Level 0's items come from its loot, recipes and leftovers (LevelCatalog, worked out when the server starts). */
	@GameTest
	public void levelItems(GameTestHelper helper) {
		Checks c = new Checks(helper);
		var l0 = LevelCatalog.items("level_0");
		System.out.println("[headless] codex level_0 items " + l0);
		c.check(l0 != null && l0.contains("items/almond_water") && l0.contains("items/empty_can") && l0.contains("items/keycard")
				&& l0.contains("items/rope") && l0.contains("items/bandage") && !l0.contains("items/exit_key"),
				"codex: Level 0's items come from its loot, recipes and leftovers");
		for (String level : Codex.LEVEL_IDS) c.check(LevelCatalog.items(level) != null && !LevelCatalog.items(level).isEmpty(), "codex: " + level + " has an item list");
		c.done();
	}

	/** The grids: Level 0's Entities and Notes are its own, its Items fewer than every item. */
	@GameTest
	public void grids(GameTestHelper helper) {
		Checks c = new Checks(helper);
		int[] counts = {Codex.catalog("items", "level_0").size(), Codex.catalog("entities", "level_0").size(),
				Codex.catalog("levels", null).size(), Codex.catalog("notes", "level_0").size()};
		c.check(counts[1] == Codex.CREATURES_BY_LEVEL.get("level_0").size() && counts[3] == Codex.NOTES_BY_LEVEL.get("level_0").size()
				&& counts[0] < BackroomsItems.ALL.size(), "codex: grids sized to Level 0 (" + Arrays.toString(counts) + ")");
		List<String> unlisted = new ArrayList<>();
		for (var t : Codex.CREATURES) if (Codex.CREATURES_BY_LEVEL.values().stream().noneMatch(l -> l.contains(t))) unlisted.add(t.toShortString());
		c.check(unlisted.isEmpty(), "codex: every creature belongs to a level's Entities grid" + (unlisted.isEmpty() ? "" : " (" + unlisted + ")"));
		c.done();
	}

	@GameTest
	public void rarity(GameTestHelper helper) {
		Checks c = new Checks(helper);
		c.check(Codex.CREATURES.stream().allMatch(Codex.CREATURE_RARITY::containsKey) && Codex.rarity(BackroomsEntities.TENANT) == LootRarity.RARE,
				"codex: every creature has a rarity");
		c.done();
	}

	/** A scan finds the level the player is in, the mod items they carry, and gives blank notes their text in story order. */
	@GameTest
	public void scan(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer p = Headless.playerAtSpawn(helper);
		Codex.clear(p);
		Codex.scan(p);
		c.check(Codex.has(p, "levels/level_0"), "codex: being in Level 0 finds it");
		p.getInventory().clearContent();
		for (var i : List.of(BackroomsItems.ALMOND_WATER, BackroomsItems.BANDAGE, BackroomsItems.CROWBAR, BackroomsItems.CANNED_FOOD,
				BackroomsItems.NOTE, BackroomsItems.NOTE)) p.getInventory().add(new ItemStack(i));
		Codex.scan(p);
		for (String k : List.of("items/almond_water", "items/bandage", "items/crowbar", "items/note", "notes/first_day", "notes/the_hum"))
			c.check(Codex.has(p, k), "codex: carrying it finds " + k);
		c.check(!Codex.has(p, "notes/doors"), "codex: two notes are the first two in story order");
		Headless.leave(p);
		c.done();
	}

	/** The join merge adds what the install knows, once each, and drops keys that aren't entries. */
	@GameTest
	public void merge(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer p = Headless.playerAtSpawn(helper);
		Codex.clear(p);
		Codex.unlock(p, "levels/level_0");
		List<String> install = List.of("levels/level_0", "entities/sop", "notes/the_hum", "items/crowbar", "items/no_such_thing", "bogus");
		Codex.merge(p, install);
		List<String> found = Codex.found(p);
		c.check(found.size() == 4 && found.containsAll(List.of("levels/level_0", "entities/sop", "notes/the_hum", "items/crowbar")),
				"codex: the join merge gives the world what the install knows, once each, and drops unknown keys (" + found + ")");
		Headless.leave(p);
		c.done();
	}
}
