package com.yeyito.backrooms.world;

import com.yeyito.backrooms.item.LootRarity;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * The places a level generates that are worth a Codex entry: its landmarks, its sub-biomes and its ways out, each with
 * a rarity tier on the items' scale (design/rarity/WORLD.md: tiers come from how far apart they generate, measured by
 * tools/level0census; the Codex words them as sightings, never as loot).
 *
 * <p>{@link #at} says which place a Level 0 column belongs to: a landmark's room and walls (a LAMP's dark circle too), a
 * pillar field's floor, a thin wall's column, an exit door's doorway, a windowed room's walls and inside.
 */
public enum Place {
	THIN_WALL("level_0", LootRarity.RARE),
	EXIT_DOOR("level_0", LootRarity.RARE),
	WINDOWED_ROOM("level_0", LootRarity.EPIC),
	PILLAR_FIELD("level_0", LootRarity.EPIC),
	CAMP("level_0", LootRarity.EPIC),
	HALL_OF_DOORS("level_0", LootRarity.EPIC),
	STAIRS("level_0", LootRarity.EPIC),
	AUDIENCE("level_0", LootRarity.EPIC),
	LAMP("level_0", LootRarity.EPIC),
	SUNKEN_OFFICE("level_0", LootRarity.EPIC),
	WALLED_UP_ROOM("level_0", LootRarity.LEGENDARY),
	STAIRWELL("level_0", LootRarity.LEGENDARY),
	RECEPTION("level_0", LootRarity.MYTHICAL),
	SUMP("level_1", LootRarity.RARE),
	LIT_DISTRICT("level_1", LootRarity.RARE),
	CONTAINER_YARD("level_1", LootRarity.EPIC),
	BREAK_ROOM("level_1", LootRarity.EPIC),
	COLLAPSED_AISLE("level_1", LootRarity.EPIC),
	TRAILER_CAMP("level_1", LootRarity.EPIC),
	SORTING_LINE("level_1", LootRarity.EPIC),
	OVERFLOW("level_1", LootRarity.EPIC),
	CONTROL_ROOM("level_1", LootRarity.LEGENDARY),
	DISPATCH_BAY("level_1", LootRarity.MYTHICAL),
	PUMP_ROOM("level_2", LootRarity.RARE),
	FLOODED_JUNCTION("level_2", LootRarity.RARE),
	OUTFALL("level_2", LootRarity.RARE),
	MANIFOLD("level_2", LootRarity.EPIC),
	LOCKER_ROOM("level_2", LootRarity.EPIC),
	GAUGE_HALL("level_2", LootRarity.EPIC),
	CISTERN("level_2", LootRarity.EPIC),
	COLLAPSED_TUNNEL("level_2", LootRarity.EPIC),
	FURNACE("level_2", LootRarity.EPIC),
	OVERSEER_OFFICE("level_2", LootRarity.LEGENDARY),
	SURFACE_HATCH("level_2", LootRarity.MYTHICAL);

	public final String level;
	public final LootRarity tier;

	Place(String level, LootRarity tier) {
		this.level = level;
		this.tier = tier;
	}

	/** Lower-case id: the Codex key is {@code places/<id>}, lang {@code codex.backrooms.place.<id>} (+ {@code .desc}). */
	public String id() {
		return name().toLowerCase();
	}

	public static List<Place> of(String level) {
		return java.util.Arrays.stream(values()).filter(p -> p.level.equals(level)).toList();
	}

	/** The place a landmark kind is. */
	public static Place of(Level0Landmarks.Kind kind) {
		return switch (kind) {
			case CHAIRS -> AUDIENCE;
			case LAMP -> LAMP;
			case STAIRWELL -> STAIRWELL;
			case FLOODED -> SUNKEN_OFFICE;
			case SEALED -> WALLED_UP_ROOM;
			case CAMP -> CAMP;
			case DOORS -> HALL_OF_DOORS;
			case STAIRS -> STAIRS;
			case RECEPTION -> RECEPTION;
		};
	}

	/** The place a Level 1 landmark kind is. */
	public static Place of(Level1Landmarks.Kind kind) {
		return switch (kind) {
			case SUMP -> SUMP;
			case BREAK_ROOM -> BREAK_ROOM;
			case COLLAPSED_AISLE -> COLLAPSED_AISLE;
			case TRAILER_CAMP -> TRAILER_CAMP;
			case SORTING_LINE -> SORTING_LINE;
			case OVERFLOW -> OVERFLOW;
			case CONTROL_ROOM -> CONTROL_ROOM;
			case DISPATCH_BAY -> DISPATCH_BAY;
		};
	}

	/** The place a Level 2 landmark kind is. */
	public static Place of(Level2Landmarks.Kind kind) {
		return switch (kind) {
			case PUMP_ROOM -> PUMP_ROOM;
			case FLOODED_JUNCTION -> FLOODED_JUNCTION;
			case OUTFALL -> OUTFALL;
			case LOCKER_ROOM -> LOCKER_ROOM;
			case GAUGE_HALL -> GAUGE_HALL;
			case CISTERN -> CISTERN;
			case COLLAPSED_TUNNEL -> COLLAPSED_TUNNEL;
			case FURNACE -> FURNACE;
			case OVERSEER_OFFICE -> OVERSEER_OFFICE;
			case SURFACE_HATCH -> SURFACE_HATCH;
		};
	}

	/**
	 * The Level 2 place column (x, z) belongs to, or null: a landmark's footprint (of an outfall, only its dead end: the
	 * tunnels over its culvert are ordinary ones), or the manifold.
	 */
	public static @Nullable Place at(Level2Landmarks marks, int x, int z) {
		Level2Landmarks.Site s = marks.at(x, z);
		if (s != null) {
			if (s.kind() != Level2Landmarks.Kind.OUTFALL) return of(s.kind());
			int[] d = s.deadEnd();
			if (Math.floorDiv(x, Level2Layout.GRID) == d[0] && Math.floorDiv(z, Level2Layout.GRID) == d[1]) return OUTFALL;
		}
		return marks.layout().manifold(x, z) ? MANIFOLD : null;
	}

	/**
	 * The Level 1 place column (x, z) belongs to, or null: a landmark's footprint, the container yard, or a district that
	 * was left powered (lit when the world was made; not a landing, whose light is where everyone arrives).
	 */
	public static @Nullable Place at(Level1Props props, int x, int z) {
		Level1Landmarks.Site s = props.landmarks().at(x, z);
		if (s != null) return of(s.kind());
		Level1Layout l = props.layout();
		if (l.containerYard(x, z)) return CONTAINER_YARD;
		int dx = Level1Layout.district(x), dz = Level1Layout.district(z);
		if (l.litAtStart(dx, dz) && !l.landing(dx, dz) && !l.onWallLine(x, z)) return LIT_DISTRICT;
		return null;
	}

	/** The Level 0 place column (x, z) belongs to, or null. Pure layout reads (safe off-thread). */
	public static @Nullable Place at(Level0Props props, int x, int z) {
		Level0Landmarks.Site s = props.landmarks().at(x, z);
		if (s != null) return of(s.kind());
		Level0Layout l = props.layout();
		if (l.pillarField(x, z)) return PILLAR_FIELD;
		if (l.wall(x, z)) {
			if (props.thin(x, z)) return THIN_WALL;
			int[] w = l.window(x, z);
			if (w != null && w[2] >= 0) return WINDOWED_ROOM;
			return null;
		}
		if (l.doorway(x, z) != null && Level0ExitFinder.exitDoor(props, x, z)) return EXIT_DOOR;
		return null;
	}
}
