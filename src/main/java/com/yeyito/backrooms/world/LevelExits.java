package com.yeyito.backrooms.world;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Where a level's ways out are, for things that point at them (the Noclip Compass). A level registers a
 * {@link Finder} for its dimension; levels without one have no known exit and the compass spins there.
 */
public final class LevelExits {
	/**
	 * Finds the nearest way out of a level. Runs OFF the server thread (the compass searches in the background), so it
	 * must not touch the world: read the level's layout, which is a pure function of the seed.
	 */
	public interface Finder {
		/** The nearest exit to {@code from} within {@code radius} blocks across, or null when there is none that close. */
		@Nullable BlockPos nearest(long seed, BlockPos from, int radius);
	}

	private static final Map<ResourceKey<Level>, Finder> FINDERS = new ConcurrentHashMap<>();

	private LevelExits() {}

	public static void register(ResourceKey<Level> level, Finder finder) {
		FINDERS.put(level, finder);
	}

	public static @Nullable Finder get(ResourceKey<Level> level) {
		return FINDERS.get(level);
	}

	/** The nearest exit of {@code level} to {@code from}, searched on the calling thread; null when unknown. */
	public static @Nullable BlockPos nearest(ServerLevel level, BlockPos from, int radius) {
		Finder f = FINDERS.get(level.dimension());
		return f == null ? null : f.nearest(level.getSeed(), from, radius);
	}
}
