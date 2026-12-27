package com.yeyito.backrooms.entity;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.world.Level2;
import com.yeyito.backrooms.world.Level2Layout;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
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
 * Natural spawning in Level 2, on {@link Level1Spawner}'s model: each creature registers a {@link Rule} (from its own
 * registerSpawns(), called from {@link #init}), and every {@link Rule#period()} ticks per player the rule may place one
 * near that player while fewer than {@link Rule#cap()} of its kind are within {@link Rule#radius()} blocks, the player
 * has been down here {@link Rule#grace()} ticks and is at least {@link Rule#fromArrival()} blocks from where they came
 * down ({@link #fromArrival}).
 *
 * <p>Helpers for rules: {@link #floorY} (the walking height of a column), the region ({@link #region}) and the layout
 * ({@code Level2.layout(level)}).
 */
public final class Level2Spawner {
	/** Creatures counted against a rule's cap within this many blocks of the player, unless the rule says otherwise. */
	public static final int RADIUS = 64;

	public interface Rule {
		EntityType<?> type();

		/** At most this many of the type within {@link #radius()} of the player before the rule stops trying. */
		int cap();

		/** Ticks between tries, per player. */
		int period();

		/** Blocks around the player the cap counts. */
		default int radius() {
			return RADIUS;
		}

		/** Ticks the player must have been in Level 2 (this stay) before the rule tries. */
		default int grace() {
			return 0;
		}

		/** The player must be at least this far (blocks, horizontal) from where they arrived in Level 2. */
		default double fromArrival() {
			return 0;
		}

		/** Tries to place one near the player; returns whether one was placed. */
		boolean trySpawn(ServerLevel level, ServerPlayer player, RandomSource random);
	}

	/** Where the player last came down into Level 2 (x, y, z of their feet), kept with the player. */
	public static final AttachmentType<BlockPos> ARRIVAL = AttachmentRegistry.create(
			Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "level_2_arrival"), b -> b.persistent(BlockPos.CODEC));

	private static final List<Rule> RULES = new ArrayList<>();
	/** Per player: {first tick of this stay, last tick seen}. Away more than 100 ticks and back is a fresh stay. */
	private static final Map<UUID, long[]> STAY = new HashMap<>();

	private Level2Spawner() {}

	public static void register(Rule rule) {
		RULES.add(rule);
	}

	public static List<Rule> rules() {
		return List.copyOf(RULES);
	}

	static void init() {
		Knocker.registerSpawns();
		Lagger.registerSpawns();
		Plumber.registerSpawns();
		Undertow.registerSpawns();
		Stoker.registerSpawns();
		Boilerman.registerSpawns();
		Bellows.registerSpawns();
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, from, to) -> {
			if (to.dimension().equals(Level2.LEVEL)) player.setAttached(ARRIVAL, player.blockPosition());
		});
		ServerLevelEvents.UNLOAD.register((server, level) -> {
			if (level.dimension() == Level2.LEVEL) STAY.clear();
		});
		ServerTickEvents.END_LEVEL_TICK.register(Level2Spawner::tick);
	}

	/**
	 * Horizontal blocks from where the player came down into Level 2; if that was never recorded (an old world, a
	 * teleport), from the arrival spot of the landing in their own sector.
	 */
	public static double fromArrival(ServerPlayer player) {
		BlockPos a = player.getAttached(ARRIVAL);
		double ax, az;
		if (a != null) {
			ax = a.getX() + 0.5;
			az = a.getZ() + 0.5;
		} else {
			var landing = Level2.landing(player.level().getSeed(), player.getBlockX(), player.getBlockZ());
			ax = landing.feet().x;
			az = landing.feet().z;
		}
		double dx = player.getX() - ax, dz = player.getZ() - az;
		return Math.sqrt(dx * dx + dz * dz);
	}

	/** Ticks the player has been in Level 2 this stay (0 if not seen yet). */
	public static long stay(ServerLevel level, ServerPlayer player) {
		long[] s = STAY.get(player.getUUID());
		return s == null ? 0 : level.getGameTime() - s[0];
	}

	/** The y a creature stands at in column (x, z): one over the column's floor. */
	public static int floorY(ServerLevel level, int x, int z) {
		Level2Layout l = Level2.layout(level);
		return (l == null ? Level2Layout.FLOOR_Y : l.floorY(x, z)) + 1;
	}

	/** The column's region (Mains, Steam galleries, ...). */
	public static Level2Layout.Region region(ServerLevel level, int x, int z) {
		Level2Layout l = Level2.layout(level);
		return l == null ? Level2Layout.Region.MAINS : l.region(x, z);
	}

	private static void tick(ServerLevel level) {
		if (!level.dimension().equals(Level2.LEVEL)) return;
		long time = level.getGameTime();
		for (ServerPlayer player : level.players()) {
			long[] seen = STAY.computeIfAbsent(player.getUUID(), u -> new long[] {time, time});
			if (time - seen[1] > 100) seen[0] = time;
			seen[1] = time;
		}
		if (!level.getGameRules().get(GameRules.SPAWN_MOBS)) return;
		for (ServerPlayer player : level.players()) {
			if (player.isSpectator()) continue;
			long stay = time - STAY.get(player.getUUID())[0];
			for (int i = 0; i < RULES.size(); i++) {
				Rule rule = RULES.get(i);
				// Spread the rules and players over the period so they don't all try on the same tick.
				if ((time + i * 7L + player.getId() * 13L) % rule.period() != 0) continue;
				if (!allowed(level, rule.type())) continue;
				if (stay < rule.grace()) continue;
				if (rule.fromArrival() > 0 && fromArrival(player) < rule.fromArrival()) continue;
				AABB box = player.getBoundingBox().inflate(rule.radius());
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
