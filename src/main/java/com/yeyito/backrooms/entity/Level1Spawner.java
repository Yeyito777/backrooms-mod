package com.yeyito.backrooms.entity;

import com.mojang.serialization.Codec;
import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Layout;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;

/**
 * Natural spawning in Level 1, on {@link Level0Spawner}'s model: each creature registers a {@link Rule} (from its own
 * registerSpawns(), called from {@link #init}), and every {@link Rule#period()} ticks per player the rule may place one
 * near that player while fewer than {@link Rule#cap()} of its kind are within {@link #RADIUS} blocks and the player is
 * at least {@link Rule#fromArrival()} blocks from where they came down ({@link #fromArrival}).
 *
 * <p>Helpers for rules: {@link #floorY} (the walking height of a column: Level 1's floors are not all at one height)
 * and the region through {@code Level1.layout(level).region(x, z)}.
 */
public final class Level1Spawner {
	/** Creatures counted against a rule's cap within this many blocks of the player. */
	public static final int RADIUS = 64;

	public interface Rule {
		EntityType<?> type();

		/** At most this many of the type within RADIUS of the player before the rule stops trying. */
		int cap();

		/** Ticks between tries, per player. */
		int period();

		/** The player must be at least this far (blocks, horizontal) from where they arrived in Level 1. */
		default double fromArrival() {
			return 0;
		}

		/** Tries to place one near the player; returns whether one was placed. */
		boolean trySpawn(ServerLevel level, ServerPlayer player, RandomSource random);
	}

	/** Where the player last came down into Level 1 (x, y, z of their feet), kept with the player. */
	public static final AttachmentType<BlockPos> ARRIVAL = AttachmentRegistry.create(
			Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "level_1_arrival"), b -> b.persistent(BlockPos.CODEC));

	private static final List<Rule> RULES = new ArrayList<>();

	private Level1Spawner() {}

	public static void register(Rule rule) {
		RULES.add(rule);
	}

	public static List<Rule> rules() {
		return List.copyOf(RULES);
	}

	static void init() {
		Burnout.registerSpawns();
		NightWatchman.registerSpawns();
		Stowaway.registerSpawns();
		Hauler.registerSpawns();
		Linesman.registerSpawns();
		ShelfCrawler.registerSpawns();
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, from, to) -> {
			if (to.dimension().equals(Level1.LEVEL)) player.setAttached(ARRIVAL, player.blockPosition());
		});
		ServerTickEvents.END_LEVEL_TICK.register(Level1Spawner::tick);
	}

	/**
	 * Horizontal blocks from where the player came down into Level 1; if that was never recorded (an old world, a
	 * teleport), from the arrival point of the landing in their own sector.
	 */
	public static double fromArrival(ServerPlayer player) {
		BlockPos a = player.getAttached(ARRIVAL);
		double ax, az;
		if (a != null) {
			ax = a.getX() + 0.5;
			az = a.getZ() + 0.5;
		} else {
			var landing = Level1.arrival(player.level().getSeed(), player.getBlockX(), player.getBlockZ());
			ax = landing.feet().x;
			az = landing.feet().z;
		}
		double dx = player.getX() - ax, dz = player.getZ() - az;
		return Math.sqrt(dx * dx + dz * dz);
	}

	/** The y a creature stands at in column (x, z): one over the column's floor. */
	public static int floorY(ServerLevel level, int x, int z) {
		return Level1.layout(level).floorY(x, z) + 1;
	}

	/** The column's region (Loading, Cold storage, ...). */
	public static Level1Layout.Region region(ServerLevel level, int x, int z) {
		return Level1.layout(level).region(x, z);
	}

	private static void tick(ServerLevel level) {
		if (!level.dimension().equals(Level1.LEVEL) || !level.getGameRules().get(GameRules.SPAWN_MOBS)) return;
		long time = level.getGameTime();
		for (ServerPlayer player : level.players()) {
			if (player.isSpectator()) continue;
			for (int i = 0; i < RULES.size(); i++) {
				Rule rule = RULES.get(i);
				// Spread the rules and players over the period so they don't all try on the same tick.
				if ((time + i * 7L + player.getId() * 13L) % rule.period() != 0) continue;
				if (!allowed(level, rule.type())) continue;
				if (rule.fromArrival() > 0 && fromArrival(player) < rule.fromArrival()) continue;
				AABB box = player.getBoundingBox().inflate(RADIUS);
				if (level.getEntities(rule.type(), box, e -> true).size() >= rule.cap()) continue;
				rule.trySpawn(level, player, level.getRandom());
			}
		}
	}

	private static boolean allowed(ServerLevel level, EntityType<?> type) {
		if (type.getCategory() != MobCategory.MONSTER) return true;
		return level.getDifficulty() != Difficulty.PEACEFUL && level.getGameRules().get(GameRules.SPAWN_MONSTERS);
	}
}
