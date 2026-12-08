package com.yeyito.backrooms.player;

import com.yeyito.backrooms.codex.Codex;
import com.yeyito.backrooms.health.Body;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Health;
import com.yeyito.backrooms.health.Part;
import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level0Layout;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Playtest record: one JSON line per event in {@code <world>/backrooms/runlog.jsonl}, so a real run can be read back
 * afterwards (tools/runlog/summary.py). Every 30 s a snapshot of where the player is and how they are (vitals, blood,
 * injuries, items gained and lost since the last one, environmental damage); between snapshots the events: joins and
 * quits, level changes, hits from creatures, containers opened, Codex finds, death and getting out. Times are the
 * player's play time in seconds (vanilla's play-time stat, so it survives relogs) plus the wall clock.
 */
public final class RunLog {
	private static final int EVERY = 600;

	private static final class Track {
		Map<Item, Integer> items;
		final Map<String, Float> envDamage = new TreeMap<>();
		double walked;
		double lastX = Double.NaN, lastZ;
		/** Where distances on this level are measured from: Level 0's spawn, or where the player came into the level. */
		double originX = Double.NaN, originZ;
	}

	private static final Map<UUID, Track> TRACKS = new HashMap<>();
	private static final Map<Long, Level0Layout> LAYOUTS = new HashMap<>();

	private RunLog() {}

	public static void init() {
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			ServerPlayer p = handler.getPlayer();
			Track t = track(p);
			t.items = items(p);
			event(p, "join", Map.of("seed", server.overworld().getSeed(), "gamemode", p.gameMode().getName(), "deepest", Run.deepest(p)));
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> server.execute(() -> {
			snapshot(handler.player);
			event(handler.player, "quit", Map.of());
			TRACKS.remove(handler.player.getUUID());
		}));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				Track t = track(p);
				if (Double.isNaN(t.originX)) {
					if (p.level().dimension() == Level0.LEVEL) {
						int[] xz = Level0.spawnColumn(((ServerLevel) p.level()).getSeed());
						t.originX = xz[0];
						t.originZ = xz[1];
					} else {
						t.originX = p.getX();
						t.originZ = p.getZ();
					}
				}
				if (!p.isSpectator()) {
					if (!Double.isNaN(t.lastX)) {
						double dx = p.getX() - t.lastX, dz = p.getZ() - t.lastZ;
						double d = Math.sqrt(dx * dx + dz * dz);
						if (d < 8) t.walked += d;
					}
					t.lastX = p.getX();
					t.lastZ = p.getZ();
				}
				if ((p.tickCount + p.getId()) % EVERY == 0) snapshot(p);
			}
		});
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((p, from, to) -> {
			track(p).lastX = Double.NaN;
			track(p).originX = Double.NaN;
			event(p, "level", Map.of("from", from.dimension().identifier().getPath(), "to", to.dimension().identifier().getPath()));
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			// the health system turns a hit into a wound, so the health taken can read 0: count the hit before armour too
			if (!(entity instanceof ServerPlayer p) || Math.max(base, taken) <= 0) return;
			Entity by = source.getEntity();
			if (by == null) {
				track(p).envDamage.merge(cause(source), Math.max(base, taken), Float::sum);
				return;
			}
			Map<String, Object> f = new LinkedHashMap<>();
			f.put("by", BuiltInRegistries.ENTITY_TYPE.getKey(by.getType()).getPath());
			f.put("cause", cause(source));
			f.put("amount", round(base));
			f.put("health", round(p.getHealth()));
			f.put("blood", round(Health.body(p).blood));
			f.put("dist", round(p.distanceTo(by)));
			event(p, "hit", f);
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (!(entity instanceof ServerPlayer p)) return;
			Map<String, Object> f = new LinkedHashMap<>();
			f.put("cause", cause(source));
			if (source.getEntity() != null) f.put("by", BuiltInRegistries.ENTITY_TYPE.getKey(source.getEntity().getType()).getPath());
			f.put("message", source.getLocalizedDeathMessage(p).getString());
			snapshot(p);
			event(p, "death", f);
		});
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (player instanceof ServerPlayer p && !p.isSpectator() && hand == net.minecraft.world.InteractionHand.MAIN_HAND
					&& level.getBlockEntity(hit.getBlockPos()) instanceof Container c) {
				int stacks = 0;
				for (int i = 0; i < c.getContainerSize(); i++) if (!c.getItem(i).isEmpty()) stacks++;
				event(p, "open", Map.of("block", BuiltInRegistries.BLOCK.getKey(level.getBlockState(hit.getBlockPos()).getBlock()).getPath(),
						"pos", pos(hit.getBlockPos()), "stacks", stacks));
			}
			return InteractionResult.PASS;
		});
	}

	/** A Codex entry found for the first time in this install. */
	public static void codex(ServerPlayer p, String key) {
		event(p, "codex", Map.of("key", key));
	}

	/** Brought back by CPR (health/Corpses). */
	public static void revived(ServerPlayer p) {
		snapshot(p);
		event(p, "revived", Map.of());
	}

	/** The Key to the Exit took this player out. */
	public static void escaped(ServerPlayer p) {
		snapshot(p);
		event(p, "escaped", Map.of());
	}

	private static void snapshot(ServerPlayer p) {
		Track t = track(p);
		Map<String, Object> f = new LinkedHashMap<>();
		f.put("pos", pos(p.blockPosition()));
		if (!Double.isNaN(t.originX)) f.put("fromStart", Math.round(Math.hypot(p.getX() - t.originX, p.getZ() - t.originZ)));
		f.put("walked", Math.round(t.walked));
		if (p.level().dimension() == Level0.LEVEL) {
			long seed = ((ServerLevel) p.level()).getSeed();
			f.put("region", LAYOUTS.computeIfAbsent(seed, Level0Layout::new).region(p.getBlockX(), p.getBlockZ()).name().toLowerCase());
		}
		f.put("light", p.level().getMaxLocalRawBrightness(BlockPos.containing(p.getEyePosition())));
		f.put("health", round(p.getHealth()));
		f.put("food", p.getFoodData().getFoodLevel());
		f.put("thirst", p.getAttachedOrElse(Vitals.THIRST, 20));
		f.put("sanity", round(p.getAttachedOrElse(Vitals.SANITY, 1f)));
		Body b = Health.body(p);
		f.put("blood", round(b.blood));
		if (b.unconscious) f.put("unconscious", true);
		Map<String, String> hurt = new TreeMap<>();
		for (BodyPart bp : BodyPart.ALL) {
			String h = injuries(b.part(bp));
			if (!h.isEmpty()) hurt.put(bp.name().toLowerCase(), h);
		}
		if (!hurt.isEmpty()) f.put("injuries", hurt);
		if (!t.envDamage.isEmpty()) {
			Map<String, Float> d = new TreeMap<>();
			t.envDamage.forEach((k, v) -> d.put(k, round(v)));
			f.put("envDamage", d);
			t.envDamage.clear();
		}
		Map<Item, Integer> now = items(p);
		if (t.items != null) {
			Map<String, Integer> diff = new TreeMap<>();
			for (Map.Entry<Item, Integer> e : now.entrySet()) {
				int d = e.getValue() - t.items.getOrDefault(e.getKey(), 0);
				if (d != 0) diff.put(itemId(e.getKey()), d);
			}
			for (Map.Entry<Item, Integer> e : t.items.entrySet()) if (!now.containsKey(e.getKey())) diff.put(itemId(e.getKey()), -e.getValue());
			if (!diff.isEmpty()) f.put("items", diff);
		}
		t.items = now;
		event(p, "snap", f);
	}

	private static String injuries(Part part) {
		StringBuilder s = new StringBuilder();
		if (part.lost()) return "lost";
		if (part.bone == Part.BROKEN) s.append("broken ");
		if (part.bone == Part.DISLOCATED) s.append("dislocated ");
		if (part.bleed > 0) s.append("bleed").append(round(part.bleed)).append(' ');
		if (part.infection > 0.05f) s.append("infected").append(round(part.infection)).append(' ');
		if (part.skin < 90) s.append("skin").append(Math.round(part.skin)).append(' ');
		if (part.muscle < 90) s.append("muscle").append(Math.round(part.muscle)).append(' ');
		if (part.dressed()) s.append("dressed ");
		if (part.splint) s.append("splint ");
		if (part.peg) s.append("peg ");
		return s.toString().trim();
	}

	private static Map<Item, Integer> items(ServerPlayer p) {
		Map<Item, Integer> m = new HashMap<>();
		var inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (!s.isEmpty()) m.merge(s.getItem(), s.getCount(), Integer::sum);
		}
		return m;
	}

	private static void event(ServerPlayer p, String kind, Map<String, ?> fields) {
		MinecraftServer server = p.level().getServer();
		if (server == null) return;
		StringBuilder s = new StringBuilder(256);
		s.append("{\"t\":").append(p.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME)) / 20)
				.append(",\"wall\":\"").append(Instant.now().toString(), 0, 19).append('"')
				.append(",\"player\":").append(json(p.getGameProfile().name()))
				.append(",\"level\":").append(json(p.level().dimension().identifier().getPath()))
				.append(",\"event\":").append(json(kind));
		for (Map.Entry<String, ?> e : fields.entrySet()) s.append(',').append(json(e.getKey())).append(':').append(value(e.getValue()));
		s.append("}\n");
		try {
			Path dir = server.getWorldPath(LevelResource.ROOT).resolve("backrooms");
			Files.createDirectories(dir);
			Files.writeString(dir.resolve("runlog.jsonl"), s, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
		} catch (IOException ignored) {
			// A playtest record must never get in the way of the game.
		}
	}

	private static String value(Object v) {
		if (v instanceof Number || v instanceof Boolean) return v.toString();
		if (v instanceof Map<?, ?> m) {
			StringBuilder s = new StringBuilder("{");
			for (Map.Entry<?, ?> e : m.entrySet()) {
				if (s.length() > 1) s.append(',');
				s.append(json(String.valueOf(e.getKey()))).append(':').append(value(e.getValue()));
			}
			return s.append('}').toString();
		}
		return json(String.valueOf(v));
	}

	private static String json(String s) {
		StringBuilder o = new StringBuilder("\"");
		for (char c : s.toCharArray()) {
			if (c == '"' || c == '\\') o.append('\\').append(c);
			else if (c < 0x20) o.append(String.format("\\u%04x", (int) c));
			else o.append(c);
		}
		return o.append('"').toString();
	}

	private static Track track(ServerPlayer p) {
		return TRACKS.computeIfAbsent(p.getUUID(), u -> new Track());
	}

	private static String cause(DamageSource s) {
		return s.typeHolder().unwrapKey().map(k -> k.identifier().getPath()).orElse("unknown");
	}

	private static String pos(BlockPos p) {
		return p.getX() + " " + p.getY() + " " + p.getZ();
	}

	private static String itemId(Item item) {
		return BuiltInRegistries.ITEM.getKey(item).getPath();
	}

	private static float round(float v) {
		return Math.round(v * 100) / 100f;
	}

	private static float round(double v) {
		return round((float) v);
	}
}
