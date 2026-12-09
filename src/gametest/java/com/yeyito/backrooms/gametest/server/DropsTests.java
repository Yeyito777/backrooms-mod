package com.yeyito.backrooms.gametest.server;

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
import java.util.function.Function;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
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
 * Where things come from (moved from the client's DropsQa): every mod item has a source (a loot table, a recipe, or
 * code that hands it out), creatures drop their loot when a player kills them, the Level 0 container tables give their
 * rare finds at about the intended rates, and a box cutter works the peel off peeling wallpaper.
 */
public class DropsTests {
	/** Items handed out by code rather than data: the Level 2 boiler cage's key. */
	static final Set<Item> BY_CODE = Set.of(BackroomsItems.EXIT_KEY);

	private static <T> T compute(MinecraftServer server, Function<MinecraftServer, T> f) {
		return f.apply(server);
	}

	/** Every mod item shows up in some loot table or recipe result (or is handed out by code). */
	@GameTest
	public void sources(GameTestHelper helper) {
		Checks c = new Checks(helper);
		MinecraftServer server = Headless.server(helper);
		String missing = compute(server, s -> {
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
		c.check(missing.isEmpty(), "drops: every item can be found or made" + (missing.isEmpty() ? "" : " (no source: " + missing + ")"));
		c.done();
	}

	private record Drop(EntityType<? extends Mob> type, Item item, double min, double max) {}

	/** 100 of each creature killed by a player: the drops land, at about their chances. */
	@GameTest
	public void creatures(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer player = Headless.playerAtSpawn(helper);
		List<Drop> drops = List.of(
				new Drop(BackroomsEntities.TENANT, BackroomsItems.WALLPAPER_SCRAP, 200, 700),
				new Drop(BackroomsEntities.TENANT, BackroomsItems.NOTE, 15, 60),
				new Drop(BackroomsEntities.SOP, BackroomsItems.CLOTH_SCRAP, 100, 400),
				new Drop(BackroomsEntities.SOP, BackroomsItems.DIRTY_WATER, 20, 65),
				new Drop(BackroomsEntities.DANGLER, BackroomsItems.ROPE, 12, 50),
				new Drop(BackroomsEntities.DANGLER, BackroomsItems.KEYCARD, 3, 25),
				new Drop(BackroomsEntities.DANGLER, Level0Barriers.FALLEN_CEILING_TILE.asItem(), 100, 200),
				new Drop(BackroomsEntities.HUMMER, BackroomsItems.MOTH_JELLY, 15, 50),
				new Drop(BackroomsEntities.STOWAWAY, BackroomsItems.DUCT_TAPE, 4, 30),
				new Drop(BackroomsEntities.SHELF_CRAWLER, BackroomsItems.FUSE, 12, 40),
				new Drop(BackroomsEntities.CUSTODIAN, BackroomsItems.KEY_RING, 100, 100),
				new Drop(BackroomsEntities.VACANCY, BackroomsItems.VACANCY_HEART, 100, 100),
				new Drop(BackroomsEntities.NIGHT_WATCHMAN, BackroomsItems.WATCHMANS_LANTERN, 100, 100),
				new Drop(BackroomsEntities.HAULER, BackroomsItems.FUSE, 100, 100),
				new Drop(BackroomsEntities.LINESMAN, com.yeyito.backrooms.item.Level1Items.MASTER_FUSE, 100, 100),
				new Drop(BackroomsEntities.LINESMAN, BackroomsItems.FUSE, 100, 200),
				new Drop(BackroomsEntities.SHIPMENT, BackroomsItems.WAYBILL, 100, 100),
				new Drop(BackroomsEntities.PLUMBER, BackroomsItems.PLUMBERS_WRENCH, 100, 100),
				new Drop(BackroomsEntities.STOKER, BackroomsItems.VALVE_CHAIN, 100, 100),
				new Drop(BackroomsEntities.BOILERMAN, BackroomsItems.BOILERMANS_HEART, 100, 100),
				new Drop(BackroomsEntities.BELLOWS, BackroomsItems.AIR_BLADDER, 100, 100));
		Map<EntityType<?>, Map<Item, Integer>> counts = new HashMap<>();
		for (Drop d : drops) counts.putIfAbsent(d.type(), null);
		for (EntityType<?> type : counts.keySet()) counts.put(type, kill(player, type, 100));
		for (Drop d : drops) {
			int n = counts.get(d.type()).getOrDefault(d.item(), 0);
			c.check(n >= d.min() && n <= d.max(), "drops: 100 " + key(d.type()) + " killed by a player drop " + n + " "
					+ BuiltInRegistries.ITEM.getKey(d.item()).getPath() + " (" + (int) d.min() + "-" + (int) d.max() + ")");
		}
		Headless.leave(player);
		c.done();
	}

	private static Map<Item, Integer> kill(ServerPlayer player, EntityType<?> type, int n) {
		ServerLevel lvl = (ServerLevel) player.level();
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

	/** HummerQa drops: killed by a player, about a third drop Moth Jelly; killed any other way, none do. */
	@GameTest
	public void hummer(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer player = Headless.playerAtSpawn(helper);
		ServerLevel lvl = (ServerLevel) player.level();
		BlockPos light = null;
		BlockPos centre = player.blockPosition();
		for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-24, 0, -24), centre.offset(24, 12, 24))) {
			if (lvl.getBlockState(pos).is(BackroomsBlocks.FLUORESCENT_LIGHT) && com.yeyito.backrooms.entity.Hummer.isLit(lvl, pos)) {
				light = pos.immutable();
				break;
			}
		}
		c.check(light != null, "drops: a lit light near the spawn for the hummer drops");
		if (light != null) {
			Vec3 at = Vec3.atBottomCenterOf(light.below(2));
			AABB box = new AABB(BlockPos.containing(at)).inflate(4);
			int[] n = new int[2];
			for (int pass = 0; pass < 2; pass++) {
				for (var e : lvl.getEntitiesOfClass(ItemEntity.class, box)) e.discard();
				for (int i = 0; i < 100; i++) {
					var h = BackroomsEntities.HUMMER.create(lvl, EntitySpawnReason.COMMAND);
					h.setPos(at);
					lvl.addFreshEntity(h);
					h.hurtServer(lvl, pass == 0 ? lvl.damageSources().playerAttack(player) : lvl.damageSources().generic(), 10);
				}
				for (var e : lvl.getEntitiesOfClass(ItemEntity.class, box))
					if (e.getItem().is(BackroomsItems.MOTH_JELLY)) n[pass] += e.getItem().getCount();
			}
			for (var e : lvl.getEntitiesOfClass(ItemEntity.class, box)) e.discard();
			lvl.getEntities(BackroomsEntities.HUMMER, e -> true).forEach(net.minecraft.world.entity.Entity::discard);
			c.check(n[0] >= 15 && n[0] <= 50, "hummer: about a third killed by a player drop Moth Jelly (" + n[0] + " of 100)");
			c.check(n[1] == 0, "hummer: none killed otherwise drop it (" + n[1] + " of 100)");
		}
		Headless.leave(player);
		c.done();
	}

	private record Rate(Level0Loot.Table table, Item item, double lo, double hi) {}

	/** Each Level 0 table rolled 4000 times: the newly placed finds turn up at about the intended rate. */
	@GameTest
	public void containers(GameTestHelper helper) {
		Checks c = new Checks(helper);
		MinecraftServer server = Headless.server(helper);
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
		Map<String, Double> got = compute(server, s -> {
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
			c.check(v >= r.lo() && v <= r.hi(), String.format("drops: %s in %.1f%% of %s containers (%.1f-%.1f%%)",
					BuiltInRegistries.ITEM.getKey(r.item()).getPath(), v * 100, r.table().name().toLowerCase(), r.lo() * 100, r.hi() * 100));
		}
		c.done();
	}

	/** A box cutter used on peeling wallpaper: the wall turns plain and scraps fall out on the player's side. */
	@GameTest
	public void peeling(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer player = Headless.playerAtSpawn(helper);
		String result = compute(Headless.server(helper), s -> {
			ServerLevel lvl = s.getLevel(Level0.LEVEL);
			BlockPos centre = player.blockPosition();
			for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-40, -2, -40), centre.offset(40, 4, 40))) {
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
		c.check(!result.equals("none"), "drops: found peeling wallpaper near the spawn");
		if (result.equals("none")) {
			Headless.leave(player);
			c.done();
			return;
		}
		String[] r = result.split(" ");
		c.check(Boolean.parseBoolean(r[0]), "drops: a box cutter leaves plain wallpaper where the peel was");
		c.check(Integer.parseInt(r[1]) >= 1, "drops: the peel comes off as wallpaper scraps (" + r[1] + ")");
		c.check(Integer.parseInt(r[2]) == 1, "drops: it wears the box cutter by one (" + r[2] + ")");
		Headless.leave(player);
		c.done();
	}

	private static String key(EntityType<?> t) {
		return BuiltInRegistries.ENTITY_TYPE.getKey(t).getPath();
	}

	private static JsonElement read(net.minecraft.server.packs.resources.Resource r) {
		try (Reader reader = r.openAsReader()) {
			return JsonParser.parseReader(reader);
		} catch (Exception e) {
			Backrooms.LOGGER.warn("DropsTests: could not read {}: {}", r.sourcePackId(), e.toString());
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
