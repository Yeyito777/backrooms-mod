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
 *
 * <p>Fuses are found out in the dark: no container in a landing's district or the eight around it holds one (besides
 * the camp's), and further out a table's odds ({@link Table#fuse}) grow with the distance ({@link #fuseChance}).
 */
public final class Level1Loot {
	public enum Table {
		CAMP(0), STORES(0.015), CAGE(0.04), PARTS(0.035), EMPTIES(0), TOOL_CAGE(0.04), SAFETY(0), FIRST_AID(0), OFFICE(0.03),
		/** A trailer camp's crates: the camp's supplies without its sure fuse. */
		CAMP_SUPPLIES(0.015),
		/** Region themes (tools/level1loot): a container deep in a region uses its region's table. */
		STORES_COLD(0.018), STORES_DRAINAGE(0.018), STORES_PARKING(0.018), STORES_OFFICES(0.018), PARTS_MACHINE(0.1), TOOL_CAGE_MACHINE(0.11);

		public final ResourceKey<LootTable> key = key(name().toLowerCase());
		/** The same table with one fuse more ("_fuse"), or null for a table that never holds one. */
		public final @Nullable ResourceKey<LootTable> withFuse;
		/** The chance of a fuse two districts from a landing (the first ring that has any). */
		public final double fuse;

		Table(double fuse) {
			this.fuse = fuse;
			this.withFuse = fuse > 0 ? key(name().toLowerCase() + "_fuse") : null;
		}

		private static ResourceKey<LootTable> key(String path) {
			return ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "chests/level_1/" + path));
		}
	}

	/** How much likelier a fuse is in each ring of districts out from the nearest landing (0 its own, 1 its neighbours). */
	private static final double[] REACH = {0, 0, 1.3, 2};

	private Level1Loot() {}

	/** The chance a container with table {@code t} in district (dx, dz) holds a fuse. */
	public static double fuseChance(Level1Layout l, Table t, int dx, int dz) {
		if (t.fuse == 0) return 0;
		return t.fuse * REACH[Math.min(l.landingRing(dx, dz), REACH.length - 1)];
	}

	/** The loot table of the container at (x, y, z) with table {@code t}: its "_fuse" copy when this one holds a fuse. */
	public static @Nullable ResourceKey<LootTable> key(Level1Layout l, @Nullable Table t, int x, int y, int z) {
		if (t == null) return null;
		if (t.withFuse == null || l.roll(400 + y, x, z) >= fuseChance(l, t, Level1Layout.district(x), Level1Layout.district(z))) return t.key;
		return t.withFuse;
	}

	/** {@link #key} of {@link #table}: what generation puts in a Level 1 container, or null. */
	public static @Nullable ResourceKey<LootTable> key(Level1Layout l, Level1Props.Prop prop, int x, int y, int z) {
		return key(l, table(l, prop, x, y, z), x, y, z);
	}

	/** Whether a container with this table holds a fuse for sure: the camp's, or a "_fuse" copy. */
	public static boolean fuse(ResourceKey<LootTable> key) {
		return key.equals(Table.CAMP.key) || key.identifier().getPath().endsWith("_fuse");
	}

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
