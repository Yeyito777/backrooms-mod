package com.yeyito.backrooms.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.yeyito.backrooms.Backrooms;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * The Level 1 districts anybody has set foot in, saved with the level. Stowaways nest only in districts nobody has
 * walked yet (entity/Stowaway), so a heap of boxes with eyes in it means new ground.
 */
public final class Level1Visits extends SavedData {
	private static final Codec<Level1Visits> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.LONG.listOf().fieldOf("visited").forGetter(v -> new ArrayList<>(v.visited))).apply(i, Level1Visits::new));
	public static final SavedDataType<Level1Visits> TYPE = new SavedDataType<>(
			Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "level_1_visits"), Level1Visits::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

	private final Set<Long> visited = new HashSet<>();

	private Level1Visits() {}

	private Level1Visits(List<Long> visited) {
		this.visited.addAll(visited);
	}

	public static Level1Visits get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(TYPE);
	}

	public boolean visited(int dx, int dz) {
		return visited.contains(Level1Layout.key(dx, dz));
	}

	/** Whether the district holding column (x, z) has been walked. */
	public boolean visitedAt(int x, int z) {
		return visited(Level1Layout.district(x), Level1Layout.district(z));
	}

	public void visit(int dx, int dz) {
		if (visited.add(Level1Layout.key(dx, dz))) setDirty();
	}

	/** Forgets a district (the QA's fresh ground). */
	public void forget(int dx, int dz) {
		if (visited.remove(Level1Layout.key(dx, dz))) setDirty();
	}

	public static void init() {
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (level.dimension() != Level1.LEVEL || level.getGameTime() % 20 != 0) return;
			Level1Visits v = null;
			for (ServerPlayer p : level.players()) {
				if (p.isSpectator()) continue;
				if (v == null) v = get(level);
				v.visit(Level1Layout.district(p.getBlockX()), Level1Layout.district(p.getBlockZ()));
			}
		});
	}
}
