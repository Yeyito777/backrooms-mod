package com.yeyito.backrooms.world;

import com.yeyito.backrooms.Backrooms;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.storage.loot.LootTable;
import org.jspecify.annotations.Nullable;

/**
 * What a generated Level 1 container holds (tables in data/backrooms/loot_table/chests/level_1/, written by
 * tools/level1loot/gen.py). Level 1 is where you catch your breath: more water, food and fuses than Level 0. The
 * landing camp's first pallet always holds a fuse; cages hold the best stores; stocked shelves hold parts.
 */
public final class Level1Loot {
	public enum Table {
		CAMP, STORES, CAGE, PARTS, EMPTIES;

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
			case SHELF -> r < 0.2 ? null : Table.PARTS;
			case PALLET -> r < 0.3 ? null : r < 0.42 ? Table.EMPTIES : Table.STORES;
			case NONE -> null;
		};
	}

	public static long seed(Level1Layout l, int x, int y, int z) {
		return l.random(310 + y, x, z);
	}
}
