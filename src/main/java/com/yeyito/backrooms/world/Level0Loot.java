package com.yeyito.backrooms.world;

import com.yeyito.backrooms.Backrooms;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.storage.loot.LootTable;
import org.jspecify.annotations.Nullable;

/**
 * What a generated Level 0 container holds: a theme picked per container from the layout's rolls, so a world always
 * fills the same crate the same way. The tables live in data/backrooms/loot_table/chests/level_0/ (written by
 * tools/level0loot/gen.py) and unpack the first time someone opens the container, like vanilla chests. A share of
 * every kind generates empty.
 */
public final class Level0Loot {
	public enum Table {
		COBWEBS, JUNK, OFFICE, SUPPLIES, MAINTENANCE, MEDICAL, FRIDGE, MINI_FRIDGE, WORKSHOP;

		public final ResourceKey<LootTable> key = ResourceKey.create(Registries.LOOT_TABLE,
				Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "chests/level_0/" + name().toLowerCase()));
	}

	private Level0Loot() {}

	/** The table for a container prop at (x, y, z), or null when it is empty (or not a container). */
	public static @Nullable Table table(Level0Layout l, Level0Props.Kind kind, int x, int y, int z) {
		double r = l.roll(60 + y, x, z);
		return switch (kind) {
			case CRATE -> pick(r, 0.30, Table.COBWEBS, 0.12, Table.SUPPLIES, 0.26, Table.MAINTENANCE, 0.16, Table.JUNK, 0.16);
			case BOX -> pick(r, 0.25, Table.COBWEBS, 0.10, Table.JUNK, 0.35, Table.MAINTENANCE, 0.14, Table.OFFICE, 0.10,
					Table.MEDICAL, 0.06);
			case FILING_CABINET -> pick(r, 0.18, Table.COBWEBS, 0.10, Table.OFFICE, 0.62, Table.MEDICAL, 0.10);
			case FRIDGE_LOWER -> pick(r, 0.20, Table.FRIDGE, 0.80);
			case MINI_FRIDGE -> pick(r, 0.25, Table.MINI_FRIDGE, 0.75);
			case TOOLBOX -> Table.WORKSHOP;   // never empty: what you need at the bench
			default -> null;
		};
	}

	/** A seed for the table's own rolls at this container. */
	public static long seed(Level0Layout l, int x, int y, int z) {
		return l.random(70 + y, x, z);
	}

	/** {@code empty} share first, then (table, share) pairs; shares add up to 1. */
	private static @Nullable Table pick(double r, double empty, Object... tables) {
		double at = empty;
		if (r < at) return null;
		for (int i = 0; i < tables.length; i += 2) {
			at += (Double) tables[i + 1];
			if (r < at) return (Table) tables[i];
		}
		return (Table) tables[tables.length - 2];
	}
}
