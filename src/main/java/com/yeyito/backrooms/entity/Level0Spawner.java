package com.yeyito.backrooms.entity;

import com.yeyito.backrooms.world.Level0;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;

/**
 * Natural spawning in Level 0. The biome spawns nothing by itself: each creature registers a {@link Rule} here
 * (from its own registerSpawns()), and every {@link Rule#period()} ticks per player the rule may place one
 * near that player while fewer than {@link Rule#cap()} of its kind are within {@link #RADIUS} blocks.
 */
public final class Level0Spawner {
	/** Creatures counted against a rule's cap within this many blocks of the player. */
	public static final int RADIUS = 64;

	public interface Rule {
		EntityType<?> type();

		/** At most this many of the type within RADIUS of the player before the rule stops trying. */
		int cap();

		/** Ticks between tries, per player. */
		int period();

		/** Tries to place one near the player; returns whether one was placed. */
		boolean trySpawn(ServerLevel level, ServerPlayer player, RandomSource random);
	}

	private static final List<Rule> RULES = new ArrayList<>();

	private Level0Spawner() {}

	public static void register(Rule rule) {
		RULES.add(rule);
	}

	public static List<Rule> rules() {
		return List.copyOf(RULES);
	}

	static void init() {
		Tenant.registerSpawns();
		Sop.registerSpawns();
		Dangler.registerSpawns();
		Hummer.registerSpawns();
		Custodian.registerSpawns();
		Vacancy.registerSpawns();
		Lookalike.registerSpawns();
		ServerTickEvents.END_LEVEL_TICK.register(Level0Spawner::tick);
	}

	private static void tick(ServerLevel level) {
		if (!level.dimension().equals(Level0.LEVEL) || !level.getGameRules().get(GameRules.SPAWN_MOBS)) return;
		long time = level.getGameTime();
		for (ServerPlayer player : level.players()) {
			if (player.isSpectator()) continue;
			for (int i = 0; i < RULES.size(); i++) {
				Rule rule = RULES.get(i);
				// Spread the rules and players over the period so they don't all try on the same tick.
				if ((time + i * 7L + player.getId() * 13L) % rule.period() != 0) continue;
				if (!allowed(level, rule.type())) continue;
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
