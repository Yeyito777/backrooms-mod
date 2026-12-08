package com.yeyito.backrooms.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.block.BackroomsBlocks;
import com.yeyito.backrooms.block.level0.Level0Barriers;
import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level0Loot;
import java.io.Reader;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Where things come from (BACKROOMS_QA=drops): every mod item has a source (a loot table, a recipe, or code that
 * hands it out), creatures drop their loot when a player kills them, the Level 0 container tables give their rare
 * finds at about the intended rates, and a box cutter works the peel off peeling wallpaper.
 */
final class DropsQa {
	private DropsQa() {}

	/** Items handed out by code rather than data: the Level 2 boiler cage's key. */
	private static final Set<Item> BY_CODE = Set.of(BackroomsItems.EXIT_KEY);

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runCommand("gamerule spawn_mobs false");
		sources(world);
		creatures(ctx, world);
		containers(world);
		peeling(ctx, world);
	}

	/** Every mod item shows up in some loot table or recipe result (or is handed out by code). */
	private static void sources(TestSingleplayerContext world) {
		String missing = world.getServer().computeOnServer(s -> {
			Set<String> found = new HashSet<>();
			var rm = s.getResourceManager();
			for (var r : rm.listResources("loot_table", id -> id.getPath().endsWith(".json")).values()) strings(read(r), found);
			for (var r : rm.listResources("recipe", id -> id.getPath().endsWith(".json")).values()) {
				JsonElement j = read(r);
				if (j != null && j.isJsonObject() && j.getAsJsonObject().get("result") instanceof com.google.gson.JsonObject res && res.get("id") != null)
					found.add(res.get("id").getAsString());
			}
			StringBuilder b = new StringBuilder();
			for (Item i : BackroomsItems.ALL) {
				if (BY_CODE.contains(i) || i instanceof net.minecraft.world.item.SpawnEggItem) continue;
				if (!found.contains(BuiltInRegistries.ITEM.getKey(i).toString())) b.append(BuiltInRegistries.ITEM.getKey(i).getPath()).append(' ');
			}
			return b.toString().trim();
		});
		ClickQa.check(missing.isEmpty(), "drops: every item can be found or made" + (missing.isEmpty() ? "" : " (no source: " + missing + ")"));
	}

	private record Drop(EntityType<? extends Mob> type, Item item, double min, double max) {}

	/** 100 of each creature killed by a player: the drops land, at about their chances. */
	private static void creatures(ClientGameTestContext ctx, TestSingleplayerContext world) {
		List<Drop> drops = List.of(
				new Drop(BackroomsEntities.TENANT, BackroomsItems.WALLPAPER_SCRAP, 200, 700),
				new Drop(BackroomsEntities.TENANT, BackroomsItems.NOTE, 15, 60),
				new Drop(BackroomsEntities.SOP, BackroomsItems.CLOTH_SCRAP, 100, 400),
				new Drop(BackroomsEntities.SOP, BackroomsItems.DIRTY_WATER, 20, 65),
				new Drop(BackroomsEntities.DANGLER, BackroomsItems.ROPE, 12, 50),
				new Drop(BackroomsEntities.DANGLER, BackroomsItems.KEYCARD, 3, 25),
				new Drop(BackroomsEntities.DANGLER, Level0Barriers.FALLEN_CEILING_TILE.asItem(), 100, 200),
				new Drop(BackroomsEntities.HUMMER, BackroomsItems.MOTH_JELLY, 15, 50),
				new Drop(BackroomsEntities.CUSTODIAN, BackroomsItems.KEY_RING, 100, 100),
				new Drop(BackroomsEntities.VACANCY, BackroomsItems.VACANCY_HEART, 100, 100));
		Map<EntityType<?>, Map<Item, Integer>> counts = new HashMap<>();
		for (Drop d : drops) counts.putIfAbsent(d.type(), null);
		for (EntityType<?> type : counts.keySet()) {
			counts.put(type, world.getServer().computeOnServer(s -> kill(s, type, 100)));
			ctx.waitTicks(2);
		}
		for (Drop d : drops) {
			int n = counts.get(d.type()).getOrDefault(d.item(), 0);
			ClickQa.check(n >= d.min() && n <= d.max(), "drops: 100 " + key(d.type()) + " killed by a player drop " + n + " "
					+ BuiltInRegistries.ITEM.getKey(d.item()).getPath() + " (" + (int) d.min() + "-" + (int) d.max() + ")");
		}
	}

	private static Map<Item, Integer> kill(MinecraftServer s, EntityType<?> type, int n) {
		ServerLevel lvl = s.getLevel(Level0.LEVEL);
		ServerPlayer player = s.getPlayerList().getPlayers().get(0);
		Vec3 at = player.position().add(0, 0.5, 0);
		AABB box = new AABB(BlockPos.containing(at)).inflate(6);
		for (var e : lvl.getEntitiesOfClass(ItemEntity.class, box)) e.discard();
		for (int i = 0; i < n; i++) {
			var e = type.create(lvl, EntitySpawnReason.COMMAND);
			if (!(e instanceof Mob m)) continue;
			m.setPos(at);
			lvl.addFreshEntity(m);
			// kill damage bypasses a hidden Dangler's cover; caused by the player, so it counts as their kill
			m.hurtServer(lvl, lvl.damageSources().source(DamageTypes.GENERIC_KILL, player), 1000f);
			if (m.isAlive()) m.discard();
		}
		Map<Item, Integer> out = new HashMap<>();
		for (var e : lvl.getEntitiesOfClass(ItemEntity.class, box)) {
			out.merge(e.getItem().getItem(), e.getItem().getCount(), Integer::sum);
			e.discard();
		}
		return out;
	}

	private record Rate(Level0Loot.Table table, Item item, double lo, double hi) {}

	/** Each Level 0 table rolled 4000 times: the newly placed finds turn up at about the intended rate. */
	private static void containers(TestSingleplayerContext world) {
		List<Rate> rates = List.of(
				new Rate(Level0Loot.Table.OFFICE, BackroomsItems.STOPPED_CLOCK, 0.002, 0.012),
				new Rate(Level0Loot.Table.OFFICE, BackroomsItems.NOCLIP_COMPASS, 0.015, 0.04),
				new Rate(Level0Loot.Table.OFFICE, BackroomsItems.WALKIE_TALKIE, 0.01, 0.12),
				new Rate(Level0Loot.Table.SUPPLIES, BackroomsItems.BACKPACK, 0.025, 0.06),
				new Rate(Level0Loot.Table.SUPPLIES, BackroomsItems.THERMOS, 0.02, 0.15),
				new Rate(Level0Loot.Table.MEDICAL, BackroomsItems.SEDATIVES, 0.05, 0.4),
				new Rate(Level0Loot.Table.MEDICAL, BackroomsItems.ADRENALINE, 0.03, 0.3),
				new Rate(Level0Loot.Table.MEDICAL, BackroomsItems.BLOOD_BAG, 0.01, 0.2),
				new Rate(Level0Loot.Table.MAINTENANCE, BackroomsItems.NOCLIP_COMPASS, 0.004, 0.02));
		Map<String, Double> got = world.getServer().computeOnServer(s -> {
			ServerLevel lvl = s.getLevel(Level0.LEVEL);
			Map<String, Double> out = new HashMap<>();
			int n = 4000;
			for (Level0Loot.Table t : Level0Loot.Table.values()) {
				var table = s.reloadableRegistries().getLootTable(t.key);
				Map<Item, Integer> hits = new HashMap<>();
				for (int i = 0; i < n; i++) {
					LootParams p = new LootParams.Builder(lvl).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).create(LootContextParamSets.CHEST);
					Set<Item> seen = new HashSet<>();
					for (ItemStack st : table.getRandomItems(p, 1000L * t.ordinal() + i)) seen.add(st.getItem());
					for (Item it : seen) hits.merge(it, 1, Integer::sum);
				}
				for (var e : hits.entrySet()) out.put(t.name() + "/" + BuiltInRegistries.ITEM.getKey(e.getKey()).getPath(), e.getValue() / (double) n);
			}
			return out;
		});
		for (Rate r : rates) {
			String k = r.table().name() + "/" + BuiltInRegistries.ITEM.getKey(r.item()).getPath();
			double v = got.getOrDefault(k, 0.0);
			ClickQa.check(v >= r.lo() && v <= r.hi(), String.format("drops: %s in %.1f%% of %s containers (%.1f-%.1f%%)",
					BuiltInRegistries.ITEM.getKey(r.item()).getPath(), v * 100, r.table().name().toLowerCase(), r.lo() * 100, r.hi() * 100));
		}
	}

	/** A box cutter used on peeling wallpaper: the wall turns plain and scraps fall out on the player's side. */
	private static void peeling(ClientGameTestContext ctx, TestSingleplayerContext world) {
		String result = world.getServer().computeOnServer(s -> {
			ServerLevel lvl = s.getLevel(Level0.LEVEL);
			ServerPlayer player = s.getPlayerList().getPlayers().get(0);
			BlockPos c = player.blockPosition();
			for (BlockPos pos : BlockPos.betweenClosed(c.offset(-40, -2, -40), c.offset(40, 4, 40))) {
				if (!lvl.getBlockState(pos).is(Level0Barriers.PEELING_WALLPAPER)) continue;
				for (Direction d : Direction.Plane.HORIZONTAL) {
					BlockPos front = pos.relative(d);
					if (!lvl.getBlockState(front).isAir()) continue;
					BlockPos at = pos.immutable();
					player.teleportTo(front.getX() + 0.5, player.getY(), front.getZ() + 0.5);
					player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BackroomsItems.BOX_CUTTER));
					for (var e : lvl.getEntitiesOfClass(ItemEntity.class, new AABB(front).inflate(3))) e.discard();
					var hit = new BlockHitResult(Vec3.atCenterOf(at).relative(d, 0.5), d, at, false);
					BackroomsItems.BOX_CUTTER.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
					boolean plain = lvl.getBlockState(at).is(BackroomsBlocks.WALLPAPER);
					int scraps = 0;
					for (var e : lvl.getEntitiesOfClass(ItemEntity.class, new AABB(front).inflate(3)))
						if (e.getItem().is(BackroomsItems.WALLPAPER_SCRAP)) scraps += e.getItem().getCount();
					int wear = player.getMainHandItem().getDamageValue();
					return plain + " " + scraps + " " + wear;
				}
			}
			return "none";
		});
		ClickQa.check(!result.equals("none"), "drops: found peeling wallpaper near the spawn");
		if (result.equals("none")) return;
		String[] r = result.split(" ");
		ClickQa.check(Boolean.parseBoolean(r[0]), "drops: a box cutter leaves plain wallpaper where the peel was");
		ClickQa.check(Integer.parseInt(r[1]) >= 1, "drops: the peel comes off as wallpaper scraps (" + r[1] + ")");
		ClickQa.check(Integer.parseInt(r[2]) == 1, "drops: it wears the box cutter by one (" + r[2] + ")");
	}

	private static String key(EntityType<?> t) {
		return BuiltInRegistries.ENTITY_TYPE.getKey(t).getPath();
	}

	private static JsonElement read(net.minecraft.server.packs.resources.Resource r) {
		try (Reader reader = r.openAsReader()) {
			return JsonParser.parseReader(reader);
		} catch (Exception e) {
			Backrooms.LOGGER.warn("DropsQa: could not read {}: {}", r.sourcePackId(), e.toString());
			return null;
		}
	}

	private static void strings(JsonElement e, Set<String> into) {
		if (e == null) return;
		if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isString()) into.add(e.getAsString());
		else if (e.isJsonArray()) for (JsonElement c : e.getAsJsonArray()) strings(c, into);
		else if (e.isJsonObject()) for (var c : e.getAsJsonObject().entrySet()) strings(c.getValue(), into);
	}
}
