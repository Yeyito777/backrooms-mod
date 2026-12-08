package com.yeyito.backrooms.world;

import com.yeyito.backrooms.player.Run;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The Backrooms levels and the one way through them (design/LOOP.md): every level has its own way out, and leaving
 * always goes one level deeper. A level registers its number, its dimension and where people arrive in it; an exit
 * calls {@link #travel} or {@link #descend}. The client plays the Waking entry on the dimension change by itself.
 */
public final class Levels {
	/** Where someone arrives in a level, coming out of the column {@code from} of the level above (feet position, yaw). */
	public interface Arrival {
		Landing find(ServerLevel level, long seed, BlockPos from);
	}

	public record Landing(Vec3 feet, float yaw) {}

	public record Entry(int number, ResourceKey<Level> key, Arrival arrival) {}

	private static final Map<Integer, Entry> LEVELS = new TreeMap<>();
	/** Ticks a player can't take another exit after taking one (an exit block may touch them again on arrival). */
	private static final int COOLDOWN = 60;

	private Levels() {}

	public static void register(int number, ResourceKey<Level> key, Arrival arrival) {
		LEVELS.put(number, new Entry(number, key, arrival));
	}

	public static @Nullable Entry get(int number) {
		return LEVELS.get(number);
	}

	/** The level number of a dimension, or -1 when it is not a Backrooms level. */
	public static int number(ResourceKey<Level> key) {
		for (Entry e : LEVELS.values()) if (e.key == key) return e.number;
		return -1;
	}

	/** The deepest level that exists in this build. */
	public static int deepest() {
		return LEVELS.isEmpty() ? -1 : ((TreeMap<Integer, Entry>) LEVELS).lastKey();
	}

	/** Takes the player one level deeper than the one they are in. False when there is no deeper level (yet). */
	public static boolean descend(ServerPlayer player) {
		int here = number(player.level().dimension());
		return here >= 0 && travel(player, here + 1);
	}

	/**
	 * Takes the player into level {@code number}, arriving where that level says people come out of the column they
	 * left from. False when the level doesn't exist, the player is in spectator or dead, or just took an exit.
	 */
	public static boolean travel(ServerPlayer player, int number) {
		Entry to = LEVELS.get(number);
		if (to == null || !player.isAlive() || player.isSpectator() || player.isOnPortalCooldown()) return false;
		ServerLevel level = player.level().getServer().getLevel(to.key);
		if (level == null) return false;
		Landing landing = to.arrival.find(level, level.getSeed(), player.blockPosition());
		player.setPortalCooldown(COOLDOWN);
		player.stopRiding();
		Run.reached(player, number);
		player.teleport(new TeleportTransition(level, landing.feet(), Vec3.ZERO, landing.yaw(), 0, TeleportTransition.DO_NOTHING));
		player.setPortalCooldown(COOLDOWN);
		return true;
	}
}
