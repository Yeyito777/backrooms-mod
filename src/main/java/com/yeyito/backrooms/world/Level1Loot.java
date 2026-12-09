package com.yeyito.backrooms.world;

import com.yeyito.backrooms.Backrooms;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.storage.loot.LootTable;
import org.jspecify.annotations.Nullable;

/**
 * What a generated Level 1 container holds (tables in data/backrooms/loot_table/chests/level_1/, written by
 * tools/level1loot/gen.py). Level 1 is where you catch your breath: more water and food than Level 0, and few fuses. The
 * landing camp's first pallet always holds a fuse; cages hold the best stores; stocked shelves hold parts.
 */
public final class Level1Loot {
	public enum Table {
		CAMP, STORES, CAGE, PARTS, EMPTIES, TOOL_CAGE, SAFETY, FIRST_AID, OFFICE,
		/** Region themes (tools/level1loot): a container deep in a region uses its region's table. */
		STORES_COLD, STORES_DRAINAGE, STORES_PARKING, STORES_OFFICES, PARTS_MACHINE, TOOL_CAGE_MACHINE;

		public final ResourceKey<LootTable> key = ResourceKey.create(Registries.LOOT_TABLE,
				Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "chests/level_1/" + name().toLowerCase()));
	}

	private Level1Loot() {}

	public static @Nullable Table table(Level1Layout l, Level1Props.Prop prop, int x, int y, int z) {
		double r = l.roll(300 + y, x, z);
		return switch (prop.stock()) {
			case CAMP -> {
				int lx = Level1Layout.local(x), lz = Level1Layout.local(z);
				yield lx == Level1Layout.CAMP[0][0] && lz == Level1Layout.CAMP[0][1] && y == 1 ? Table.CAMP : Table.STORES;
			}
			case CAGE -> r < 0.15 ? null : Table.CAGE;
			case SHELF -> r < 0.2 ? null : themed(l, Table.PARTS, x, y, z);
			case PALLET -> r < 0.3 ? null : r < 0.42 ? Table.EMPTIES : themed(l, Table.STORES, x, y, z);
			case TOOL_CAGE -> themed(l, Table.TOOL_CAGE, x, y, z);
			case SAFETY -> r < 0.2 ? null : Table.SAFETY;
			case MEDICAL -> r < 0.1 ? null : Table.FIRST_AID;
			case OFFICE -> r < 0.25 ? null : Table.OFFICE;
			case NONE -> null;
		};
	}

	/**
	 * A region's own version of a table, for a container that far inside the region (its weight, 0 at a border and 1
	 * well inside, is the chance): Cold storage stores keep food, Drainage's are wet, Parking's are road kit, the
	 * Offices' are paperwork and first aid; the Machine hall's shelves and tool cages are the richest in parts.
	 */
	static Table themed(Level1Layout l, Table base, int x, int y, int z) {
		if (l.roll(320 + y, x, z) >= l.regionWeight(x, z)) return base;
		return switch (l.region(x, z)) {
			case COLD_STORAGE -> base == Table.STORES ? Table.STORES_COLD : base;
			case DRAINAGE -> base == Table.STORES ? Table.STORES_DRAINAGE : base;
			case PARKING -> base == Table.STORES ? Table.STORES_PARKING : base;
			case OFFICES -> base == Table.STORES ? Table.STORES_OFFICES : base;
			case MACHINE_HALL -> base == Table.PARTS ? Table.PARTS_MACHINE : base == Table.TOOL_CAGE ? Table.TOOL_CAGE_MACHINE : base;
			case LOADING -> base;
		};
	}

	public static long seed(Level1Layout l, int x, int y, int z) {
		return l.random(310 + y, x, z);
	}
}
