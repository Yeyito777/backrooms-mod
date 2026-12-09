package com.yeyito.backrooms.codex;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.item.BackroomsItems;
import io.netty.buffer.ByteBuf;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Which of the mod's items each level holds, for the Codex's per-level Items grid: everything its container loot
 * tables ({@code loot_table/chests/level_N/}) can drop, what its recipes ({@code recipe/level_N/}) and the general
 * recipes ({@code recipe/*.json}) make, {@link #EXTRA} (items placed by code), and what those leave behind when used
 * (an empty can). Worked out from the loaded data on start and reload, then sent to each player.
 */
public final class LevelCatalog {
	/** Items a level holds that no loot table or recipe shows (placed or handed out by code). */
	public static final Map<String, List<Item>> EXTRA = Map.of(
			"level_2", List.of(BackroomsItems.EXIT_KEY, BackroomsItems.VALVE_CHAIN, BackroomsItems.AIR_BLADDER));

	/** Level id -> item keys (items/ID), in BackroomsItems order. Filled on the server, received on the client. */
	private static volatile Map<String, List<String>> items = Map.of();

	public record Payload(Map<String, List<String>> items) implements CustomPacketPayload {
		public static final Type<Payload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "codex_level_items"));
		public static final StreamCodec<ByteBuf, Payload> CODEC = StreamCodec.composite(
				ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list())),
				Payload::items, Payload::new);

		@Override
		public Type<Payload> type() {
			return TYPE;
		}
	}

	private LevelCatalog() {}

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(Payload.TYPE, Payload.CODEC);
		ServerLifecycleEvents.SERVER_STARTED.register(LevelCatalog::compute);
		ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, ok) -> {
			compute(server);
			for (ServerPlayer p : server.getPlayerList().getPlayers()) send(p);
		});
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> send(handler.getPlayer()));
	}

	/** The item keys of a level; null when unknown (no such level, or nothing received yet). */
	public static List<String> items(String level) {
		return items.get(level);
	}

	public static void set(Map<String, List<String>> received) {
		items = Map.copyOf(received);
	}

	private static void send(ServerPlayer p) {
		if (ServerPlayNetworking.canSend(p, Payload.TYPE)) ServerPlayNetworking.send(p, new Payload(new HashMap<>(items)));
	}

	static void compute(MinecraftServer server) {
		ResourceManager rm = server.getResourceManager();
		Set<String> general = new LinkedHashSet<>();
		for (var e : rm.listResources("recipe", id -> id.getNamespace().equals(Backrooms.MOD_ID) && id.getPath().endsWith(".json")).entrySet()) {
			if (e.getKey().getPath().indexOf('/', "recipe/".length()) < 0) result(e.getValue(), general);
		}
		Map<String, List<String>> out = new HashMap<>();
		for (String level : Codex.LEVEL_IDS) {
			Set<String> ids = new LinkedHashSet<>(general);
			for (Resource r : rm.listResources("loot_table/chests/" + level, id -> id.getNamespace().equals(Backrooms.MOD_ID)).values()) {
				JsonElement json = read(r);
				if (json != null) strings(json, ids);
			}
			for (Resource r : rm.listResources("recipe/" + level, id -> id.getNamespace().equals(Backrooms.MOD_ID)).values()) result(r, ids);
			for (Item i : EXTRA.getOrDefault(level, List.of())) ids.add(BuiltInRegistries.ITEM.getKey(i).toString());
			if (!Codex.NOTES_BY_LEVEL.getOrDefault(level, List.of()).isEmpty()) ids.add(BuiltInRegistries.ITEM.getKey(BackroomsItems.NOTE).toString());
			List<String> keys = new ArrayList<>();
			// in BackroomsItems order; what an item leaves behind when used counts too (one step is enough)
			Set<Item> held = new LinkedHashSet<>();
			for (Item i : BackroomsItems.ALL) if (ids.contains(BuiltInRegistries.ITEM.getKey(i).toString())) held.add(i);
			for (Item i : List.copyOf(held)) {
				var rem = new ItemStack(i).get(DataComponents.USE_REMAINDER);
				if (rem != null) held.add(rem.convertInto().item().value());
			}
			for (Item i : BackroomsItems.ALL) if (held.contains(i)) keys.add(Codex.itemKey(i));
			out.put(level, List.copyOf(keys));
		}
		items = Map.copyOf(out);
	}

	private static JsonElement read(Resource r) {
		try (Reader reader = r.openAsReader()) {
			return JsonParser.parseReader(reader);
		} catch (Exception e) {
			Backrooms.LOGGER.warn("Codex: could not read {}: {}", r.sourcePackId(), e.toString());
			return null;
		}
	}

	private static void result(Resource r, Set<String> into) {
		JsonElement json = read(r);
		if (json instanceof JsonObject o && o.get("result") instanceof JsonObject res && res.get("id") != null) into.add(res.get("id").getAsString());
	}

	/** Every string in the JSON tree (item names in loot entries; others are filtered out later). */
	private static void strings(JsonElement e, Set<String> into) {
		if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isString()) into.add(e.getAsString());
		else if (e.isJsonArray()) for (JsonElement c : e.getAsJsonArray()) strings(c, into);
		else if (e.isJsonObject()) for (var c : e.getAsJsonObject().entrySet()) strings(c.getValue(), into);
	}
}
