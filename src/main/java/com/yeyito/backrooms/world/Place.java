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
	RECEPTION("level_0", LootRarity.MYTHICAL);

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
