package com.yeyito.backrooms.codex;

import com.mojang.serialization.Codec;
import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.entity.Dangler;
import com.yeyito.backrooms.entity.Knocker;
import com.yeyito.backrooms.entity.Sop;
import com.yeyito.backrooms.item.BackroomsComponents;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.item.LootRarity;
import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level0Layout;
import com.yeyito.backrooms.world.Level0Props;
import com.yeyito.backrooms.world.Place;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * What the player has found, for the Codex tab (design/inventory/paper-doll/4-codex.png). Entries are keys
 * {@code category/id}: {@code items/almond_water}, {@code entities/tenant}, {@code levels/level_0},
 * {@code notes/first_day}.
 *
 * <p>The Codex is progress across runs: the client keeps it per game install (ClientCodex, in the game directory)
 * and sends it on joining ({@link Known}); the server merges that into {@link #FOUND}, finds new entries and sends
 * each one back ({@link Unlocked}). FOUND is saved with the player, so a world also remembers what was found in it.
 *
 * <ul>
 * <li>Items: any of the mod's items in the inventory.
 * <li>Entities: a creature in view and line of sight within {@link #SIGHT} blocks, lit (light above 3) or within
 * {@link #NEAR}; a dormant Sop, a Dangler up in the ceiling or a Knocker inside its pipe doesn't count. Hurting one or being hurt by one does.
 * <li>Places ({@link Place}): standing in one, or seeing it up close: a column of it within {@link #PLACE_SIGHT}
 * blocks, in view and in line of sight (a wall place counts when the line ends on its face).
 * <li>Levels: being in it.
 * <li>Notes: a note in the inventory. Notes from loot have no text until a player holds one; then it gets the first
 * of that level's notes ({@link #NOTES_BY_LEVEL}) they haven't read (a random one, once all are read).
 * </ul>
 */
public final class Codex {
	public static final String ITEMS = "items", ENTITIES = "entities", PLACES = "places", LEVELS = "levels", NOTES = "notes";
	public static final List<String> CATEGORIES = List.of(ITEMS, ENTITIES, PLACES, LEVELS, NOTES);

	public static final List<EntityType<?>> CREATURES = List.of(BackroomsEntities.TENANT, BackroomsEntities.SOP,
			BackroomsEntities.DANGLER, BackroomsEntities.HUMMER, BackroomsEntities.BURNOUT, BackroomsEntities.KNOCKER,
			BackroomsEntities.CUSTODIAN, BackroomsEntities.VACANCY, BackroomsEntities.LOOKALIKE, BackroomsEntities.NIGHT_WATCHMAN,
			BackroomsEntities.STOWAWAY,
			BackroomsEntities.HAULER,
			BackroomsEntities.LINESMAN,
			BackroomsEntities.SHIPMENT,
			BackroomsEntities.SHELF_CRAWLER,
			BackroomsEntities.LAGGER,
			BackroomsEntities.PLUMBER, BackroomsEntities.UNDERTOW,
			BackroomsEntities.STOKER,
			BackroomsEntities.BOILERMAN,
			BackroomsEntities.BELLOWS);
	/** The creatures each level holds (the Codex's per-level Entities grid). */
	public static final Map<String, List<EntityType<?>>> CREATURES_BY_LEVEL = Map.of(
			"level_0", List.of(BackroomsEntities.TENANT, BackroomsEntities.SOP, BackroomsEntities.DANGLER, BackroomsEntities.HUMMER,
					BackroomsEntities.CUSTODIAN, BackroomsEntities.VACANCY, BackroomsEntities.LOOKALIKE),
			"level_1", List.of(BackroomsEntities.BURNOUT, BackroomsEntities.NIGHT_WATCHMAN, BackroomsEntities.STOWAWAY,
					BackroomsEntities.HAULER,
					BackroomsEntities.LINESMAN, BackroomsEntities.SHIPMENT, BackroomsEntities.SHELF_CRAWLER),
			"level_2", List.of(BackroomsEntities.KNOCKER, BackroomsEntities.LAGGER,
					BackroomsEntities.PLUMBER, BackroomsEntities.UNDERTOW, BackroomsEntities.STOKER, BackroomsEntities.BOILERMAN,
					BackroomsEntities.BELLOWS));
	/**
	 * How seldom a creature turns up, on the items' tiers (LootRarity): from its spawn rule's try period, chance and
	 * cap. Hummer: a try every 4 s, up to 6 at the lights. Sop: a coin flip every 20 s, 2. Dangler: only under the
	 * rare missing ceiling tiles. Burnout: a coin flip every 20 s, 2. Knocker: one per stretch of Level 2 tunnel.
	 * Tenant: 35% a minute, one at a time.
	 * Lookalike (epic): a 5% roll every 60 s per player, only while they stand in a DEAD or OLD region (about 0.35 of
	 * Level 0, measured in LookalikeQa): 60 x 0.05 x 0.35 = about 1 encounter an hour of Level 0 play.
	 * Custodian (legendary): a try a minute per player at 1 in 200 (Custodian.PERIOD, CHANCE), only beyond 200 blocks
	 * of the spawn and only while none is in the level, so one per 200 minutes out there; placement (open floor 26-40
	 * blocks off, out of sight, a run of hall to push along) succeeds about 9 tries in 10: one per 3.5-4 hours of play
	 * away from the spawn, none near it.
	 * Vacancy (mythical): only beyond 400 blocks of the spawn, once per world per player. A try a minute, 1 in 200
	 * goes on, then it needs a plain room 16-40 blocks ahead and out of sight (about 4 tries in 10 find one, 2-5 in 10
	 * depending on the world, measured in SpawnTests.vacancy over seeds 0-11): 200 / 0.4 = ~500 minutes, one per ~8
	 * hours of play out there (4-17 hours by world), and never again once met.
	 * Night Watchman (legendary, Level 1): a try a minute per player at 1 in 200 (NightWatchman.PERIOD, CHANCE), only
	 * 200+ blocks from where the player came down into Level 1 and only while none is in the level: one per 200
	 * minutes out there; placement (open floor 36-56 blocks off, out of sight) finds a spot nearly every try
	 * (NightWatchmanTests.spawning: 30 of 30): one per ~3.3-3.5 hours of Level 1 play away from the arrival, none near it.
	 * Stowaway (common, Level 1): a try every 10 s per player for a nest of 2-4 by a heap in a dark district nobody
	 * has walked, up to 10 within 64 blocks: every new dark district with pallets or cages has some.
	 * Hauler (rare): a try a minute per player at 1 in 20 (Hauler.PERIOD, CHANCE), one at a time within 128 blocks,
	 * placed only at a breaker box with fuses in it 24-96 blocks off and out of sight; boxes lit from the start put one
	 * in reach at 0.72 of spots (HaulerTests.odds): 60 / 20 x 0.72 = about 2 an hour, more once the player has lit
	 * districts of their own behind them.
	 * Linesman (epic, Level 1): it comes only to a player standing in a lit district that is not a landing or a lift
	 * (light draws it): a try a minute at 1 in 6 (Linesman.PERIOD, CHANCE), one in the level at a time, and none for
	 * 30 minutes after the last for that player (Linesman.REST). So one comes every 30 + 6 / s minutes, s the share of
	 * play spent in such districts. Lit at the world's start they are 10% of Level 1 (LinesmanTests.odds): s = 0.1 gives
	 * one every 90 minutes; a player who works the breakers and keeps to districts they lit (s = 0.2-0.3) meets one
	 * every 50-60 minutes: about one an hour.
	 * Shipment (mythical, Level 1): once per world, never again (ShipmentData). Its one container stands in a yard whose
	 * middle is 450-1100 blocks from the origin (Level1Layout.shipmentSlot()); its knocking is heard within 20 blocks,
	 * so it is found by passing within ~20 of it: a sweep 40 blocks wide over a ring of pi (1100^2 - 450^2) = 3.2 million
	 * square blocks is ~79,000 blocks of walking, ~11 hours at 2 blocks a second, before reaching the ring at all. A
	 * player who goes looking among the yards (the "sealed" note) finds it sooner; most players 10+ hours in, many never.
	 * Shelf crawler (uncommon, Level 1): a try every 30 s per player at 35%, one within 64 blocks, only on a dark rack
	 * top in a racks district without power (about a third of districts are racks), 32+ blocks from the arrival: 30 / 0.35 = one about
	 * within some 86 s of walking a dark racks district, never two; none in open floors, cages or lit districts.
	 * Lagger (common, Level 2): a try every 5 s per player (Lagger.PERIOD) placing 1-3 on a live line's pipe 12-40
	 * blocks off and out of sight, up to 12 within 64 blocks: every live line near you carries some within a minute;
	 * a dead line never does (they drop off when it goes cold).
	 * Plumber (legendary, Level 2): a try a minute per player at 1 in 200 (Plumber.PERIOD, CHANCE), only 200+ blocks
	 * from where the player came down into Level 2 and only while none is in the level: one per 200 minutes out there;
	 * placement (under one of the sector's three lines, 32-60 blocks off, out of sight) finds a spot nearly every try
	 * (PlumberTests.spawning): one per ~3.3-3.5 hours of Level 2 play away from the arrival, none near it.
	 * Undertow (uncommon, Level 2): a try every 30 s per player standing in the flooded sumps (after their first 30 s
	 * in Level 2) at 40% (Undertow.PERIOD, CHANCE), one within 64 blocks, lying under the water 14-28 blocks off and out
	 * of sight: 30 / 0.4 = one within about 75 s of wading the sumps, never two at once, none outside them.
	 * Stoker (rare, Level 2): a try a minute per player at 1 in 20 (Stoker.PERIOD, CHANCE), one within 128 blocks, only
	 * while a line of the player's sector is not as the sector started (they have turned one; not chained, the boiler
	 * not yet open), placed on that line's route 20-64 blocks off and out of sight. Lines stand changed for about s =
	 * 0.6 of Level 2 play (from the first valve a player turns to the boiler opening) and a spot is found at 0.79 of
	 * tries (StokerTests.odds): 60 / 20 x 0.6 x 0.79 = about 1.4 an hour, none before the first valve.
	 * Boilerman (mythical, Level 2): one in the world, in the boiler room of one sector 450-900 blocks from where the
	 * first player came down into Level 2 (Boilerman.Data, picked from the seed). That ring is pi x (900^2 - 450^2) =
	 * 1.9M blocks^2, about 116 sectors; its heartbeat carries 200 blocks (about 8 sectors' worth of ground), so a player
	 * wandering out there first hears it after combing half the ring, ~7 such patches of ~8 sectors at ~7 min a
	 * sector: ~7 h, plus getting 450+ blocks out and filling that sector's three lines to open its boiler room: 10 h or
	 * more, and never again once it is dead.
	 * Bellows (epic, Level 2): a try a minute per player at 1 in 52 (Bellows.PERIOD, CHANCE) after their first 5 minutes
	 * down, while none is within 160 blocks, seated in a dead end with a straight run of 22+ blocks 24-80 blocks off,
	 * out of sight and with no one in its line; such an end is in reach at f = 0.87 of tries (BellowsTests.odds):
	 * 60 / 52 x 0.87 = about one an hour.
	 * A creature not listed is common.
	 */
	public static final Map<EntityType<?>, LootRarity> CREATURE_RARITY = Map.ofEntries(
			Map.entry(BackroomsEntities.HUMMER, LootRarity.COMMON),
			Map.entry(BackroomsEntities.STOWAWAY, LootRarity.COMMON),
			Map.entry(BackroomsEntities.LAGGER, LootRarity.COMMON),
			Map.entry(BackroomsEntities.SHELF_CRAWLER, LootRarity.UNCOMMON),
			Map.entry(BackroomsEntities.SOP, LootRarity.UNCOMMON),
			Map.entry(BackroomsEntities.DANGLER, LootRarity.UNCOMMON),
			Map.entry(BackroomsEntities.BURNOUT, LootRarity.UNCOMMON),
			Map.entry(BackroomsEntities.KNOCKER, LootRarity.UNCOMMON),
			Map.entry(BackroomsEntities.UNDERTOW, LootRarity.UNCOMMON),
			Map.entry(BackroomsEntities.TENANT, LootRarity.RARE),
			Map.entry(BackroomsEntities.CUSTODIAN, LootRarity.LEGENDARY),
			Map.entry(BackroomsEntities.VACANCY, LootRarity.MYTHICAL),
			Map.entry(BackroomsEntities.LOOKALIKE, LootRarity.EPIC),
			Map.entry(BackroomsEntities.NIGHT_WATCHMAN, LootRarity.LEGENDARY),
			Map.entry(BackroomsEntities.HAULER, LootRarity.RARE),
			Map.entry(BackroomsEntities.LINESMAN, LootRarity.EPIC),
			Map.entry(BackroomsEntities.SHIPMENT, LootRarity.MYTHICAL),
			Map.entry(BackroomsEntities.PLUMBER, LootRarity.LEGENDARY),
			Map.entry(BackroomsEntities.STOKER, LootRarity.RARE),
			Map.entry(BackroomsEntities.BOILERMAN, LootRarity.MYTHICAL),
			Map.entry(BackroomsEntities.BELLOWS, LootRarity.EPIC));

	public static LootRarity rarity(EntityType<?> type) {
		return CREATURE_RARITY.getOrDefault(type, LootRarity.COMMON);
	}

	/**
	 * What the Codex says of how often a creature is seen (lang codex.backrooms.sightings.TIER): a field guide's words,
	 * not the items' loot names and colours, which read as "a good find". Often seen, Sometimes seen, Seldom seen,
	 * Few accounts, Fewer still, One account.
	 */
	public static String sightingsKey(EntityType<?> type) {
		return sightingsKey(rarity(type));
	}

	public static String sightingsKey(LootRarity tier) {
		return "codex.backrooms.sightings." + tier.id();
	}

	public static String placeKey(Place place) {
		return PLACES + "/" + place.id();
	}

	/** The place an entry key names, or null. */
	public static @org.jspecify.annotations.Nullable Place place(String key) {
		if (!category(key).equals(PLACES)) return null;
		for (Place p : Place.values()) if (p.id().equals(id(key))) return p;
		return null;
	}

	public static final List<String> LEVEL_IDS = List.of("level_0", "level_1", "level_2");
	/**
	 * Notes per level, in the order a player finds them; text in the lang file (codex.backrooms.notes.ID and .title).
	 * Each level's set hints at its way out. A note picked up anywhere else is one of Level 0's.
	 */
	public static final Map<String, List<String>> NOTES_BY_LEVEL = Map.of(
			"level_0", List.of("first_day", "the_hum", "doors", "almond_water", "puddles", "bleeding", "wallpaper",
					"carpet", "ceiling", "moths", "dark", "stairwell", "count", "last"),
			"level_1", List.of("freight_lift", "breakers", "lamplight", "crackle", "amber_light", "cable_man", "spare_fuses", "top_shelves",
					"empty_box", "lamps_out", "floor_drains", "lantern", "control_room", "sealed", "daylight"),
			"level_2", List.of("three_lines", "valve_wheels", "heat", "hissing_joints", "knocks", "laggers", "boiler_cage", "turned_back",
					"bubbles", "outfall", "inhale", "overseer", "two_taps", "heartbeat", "hatch"));
	public static final List<String> NOTE_IDS = LEVEL_IDS.stream()
			.flatMap(l -> NOTES_BY_LEVEL.getOrDefault(l, List.of()).stream()).toList();

	public static final AttachmentType<List<String>> FOUND = AttachmentRegistry.create(
			Identifier.fromNamespaceAndPath("backrooms", "codex"), b -> b
					.initializer(List::of)
					.persistent(Codec.STRING.listOf()));

	public static final double SIGHT = 24, NEAR = 6;
	/** How close a place must be to count as seen. */
	public static final int PLACE_SIGHT = 6;
	/** Cosine of the half-angle of the cone a creature must be in to count as seen. */
	private static final double VIEW_COS = 0.6;
	private static final int EVERY = 10;

	/** Sent to the player when an entry is new to them (the client shows a toast). */
	public record Unlocked(String key) implements CustomPacketPayload {
		public static final Type<Unlocked> TYPE = new Type<>(Identifier.fromNamespaceAndPath("backrooms", "codex_unlocked"));
		public static final StreamCodec<ByteBuf, Unlocked> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Unlocked::key, Unlocked::new);

		@Override
		public Type<Unlocked> type() {
			return TYPE;
		}
	}

	/** From the client on joining: everything its install has found before. */
	public record Known(List<String> keys) implements CustomPacketPayload {
		public static final Type<Known> TYPE = new Type<>(Identifier.fromNamespaceAndPath("backrooms", "codex_known"));
		public static final StreamCodec<ByteBuf, Known> CODEC = StreamCodec.composite(
				ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(4096)), Known::keys, Known::new);

		@Override
		public Type<Known> type() {
			return TYPE;
		}
	}

	private Codex() {}

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(Unlocked.TYPE, Unlocked.CODEC);
		LevelCatalog.init();
		PayloadTypeRegistry.serverboundPlay().register(Known.TYPE, Known.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Known.TYPE, (known, ctx) -> merge(ctx.player(), known.keys()));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				if ((p.tickCount + p.getId()) % EVERY == 0) scan(p);
			}
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (entity instanceof ServerPlayer p && source.getEntity() != null) unlockCreature(p, source.getEntity());
			if (source.getEntity() instanceof ServerPlayer p) unlockCreature(p, entity);
		});
	}

	public static List<String> found(Player p) {
		return p.getAttachedOrCreate(FOUND);
	}

	public static boolean has(Player p, String key) {
		return found(p).contains(key);
	}

	/** Adds the entry if new; true when it was. */
	public static boolean unlock(Player p, String key) {
		List<String> now = found(p);
		if (now.contains(key)) return false;
		List<String> next = new ArrayList<>(now);
		next.add(key);
		p.setAttached(FOUND, List.copyOf(next));
		if (p instanceof ServerPlayer sp) com.yeyito.backrooms.player.RunLog.codex(sp, key);
		if (p instanceof ServerPlayer sp && ServerPlayNetworking.canSend(sp, Unlocked.TYPE)) ServerPlayNetworking.send(sp, new Unlocked(key));
		return true;
	}

	/** Adds entries the player's install already knows, quietly. Unknown keys are dropped. */
	public static void merge(Player p, List<String> keys) {
		List<String> next = new ArrayList<>(found(p));
		for (String k : keys) {
			if (!next.contains(k) && catalog(category(k)).contains(k)) next.add(k);
		}
		if (next.size() != found(p).size()) p.setAttached(FOUND, List.copyOf(next));
	}

	/** Forgets everything (QA). */
	public static void clear(Player p) {
		p.removeAttached(FOUND);
	}

	/** Every entry that exists, in catalog order: the "?" count per category comes from this. */
	public static List<String> catalog(String category) {
		return switch (category) {
			case ITEMS -> BackroomsItems.ALL.stream().map(Codex::itemKey).toList();
			case ENTITIES -> CREATURES.stream().map(t -> ENTITIES + "/" + BuiltInRegistries.ENTITY_TYPE.getKey(t).getPath()).toList();
			case PLACES -> LEVEL_IDS.stream().flatMap(l -> Place.of(l).stream()).map(Codex::placeKey).toList();
			case LEVELS -> LEVEL_IDS.stream().map(id -> LEVELS + "/" + id).toList();
			case NOTES -> NOTE_IDS.stream().map(id -> NOTES + "/" + id).toList();
			default -> List.of();
		};
	}

	/**
	 * What a level holds in a category, for the grid's "?" count: its items (LevelCatalog), creatures
	 * ({@link #CREATURES_BY_LEVEL}), places ({@link Place#of(String)}) and notes ({@link #NOTES_BY_LEVEL}). Levels, and any category outside a known
	 * level, list everything.
	 */
	public static List<String> catalog(String category, @org.jspecify.annotations.Nullable String level) {
		if (level == null || !LEVEL_IDS.contains(level)) return catalog(category);
		return switch (category) {
			case ITEMS -> {
				List<String> l = LevelCatalog.items(level);
				yield l == null ? catalog(ITEMS) : l;
			}
			case ENTITIES -> CREATURES_BY_LEVEL.getOrDefault(level, List.of()).stream()
					.map(t -> ENTITIES + "/" + BuiltInRegistries.ENTITY_TYPE.getKey(t).getPath()).toList();
			case PLACES -> Place.of(level).stream().map(Codex::placeKey).toList();
			case NOTES -> NOTES_BY_LEVEL.getOrDefault(level, List.of()).stream().map(id -> NOTES + "/" + id).toList();
			default -> catalog(category);
		};
	}

	public static String itemKey(Item item) {
		return ITEMS + "/" + BuiltInRegistries.ITEM.getKey(item).getPath();
	}

	public static String category(String key) {
		int slash = key.indexOf('/');
		return slash < 0 ? "" : key.substring(0, slash);
	}

	public static String id(String key) {
		return key.substring(key.indexOf('/') + 1);
	}

	/** One discovery pass for a player. Public so QA can run it without waiting. */
	public static void scan(ServerPlayer p) {
		if (!p.isAlive() || p.isSpectator()) return;
		Identifier dim = p.level().dimension().identifier();
		if (dim.getNamespace().equals("backrooms") && LEVEL_IDS.contains(dim.getPath())) unlock(p, LEVELS + "/" + dim.getPath());

		Inventory inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (s.isEmpty() || !BackroomsItems.ALL.contains(s.getItem())) continue;
			unlock(p, itemKey(s.getItem()));
			if (s.is(BackroomsItems.NOTE)) unlock(p, NOTES + "/" + noteOf(p, s));
		}

		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		if (p.level().dimension() == Level0.LEVEL) {
			Level0Props props0 = props(p.level().getSeed());
			places(p, eye, look, Level0.ID.getPath(), (x, z) -> Place.at(props0, x, z));
		} else if (p.level().dimension() == com.yeyito.backrooms.world.Level1.LEVEL) {
			com.yeyito.backrooms.world.Level1Props props1 = com.yeyito.backrooms.world.Level1.props(p.level().getSeed());
			places(p, eye, look, com.yeyito.backrooms.world.Level1.ID.getPath(), (x, z) -> Place.at(props1, x, z));
		} else if (p.level().dimension() == com.yeyito.backrooms.world.Level2.LEVEL) {
			com.yeyito.backrooms.world.Level2Layout l2 = com.yeyito.backrooms.world.Level2Pressure.layout(p.level());
			if (l2 != null) {
				com.yeyito.backrooms.world.Level2Landmarks marks2 = com.yeyito.backrooms.world.Level2Landmarks.of(l2);
				places(p, eye, look, com.yeyito.backrooms.world.Level2.ID.getPath(), (x, z) -> Place.at(marks2, x, z));
			}
		}
		for (Entity e : p.level().getEntities(p, p.getBoundingBox().inflate(SIGHT), e -> CREATURES.contains(e.getType()))) {
			if (has(p, creatureKey(e))) continue;
			if (e instanceof Sop sop && !sop.isRisen()) continue;
			if (e instanceof Dangler d && d.hidden()) continue;
			if (e instanceof Knocker k && k.inPipe()) continue;
			if (e instanceof com.yeyito.backrooms.entity.Undertow u && u.state() < com.yeyito.backrooms.entity.Undertow.GRAB) continue;
			if (e instanceof com.yeyito.backrooms.entity.Vacancy v && v.lurking()) continue;
			if (e instanceof com.yeyito.backrooms.entity.Lookalike l && l.away()) continue;
			Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
			double dist = to.length();
			if (dist > SIGHT || to.normalize().dot(look) < VIEW_COS) continue;
			if (dist > NEAR && p.level().getMaxLocalRawBrightness(BlockPos.containing(e.getBoundingBox().getCenter())) <= 3) continue;
			if (!p.hasLineOfSight(e)) continue;
			unlock(p, creatureKey(e));
		}
	}

	private static @org.jspecify.annotations.Nullable Level0Props props;

	private static Level0Props props(long seed) {
		Level0Props l = props;
		if (l == null || l.layout().seed() != seed) props = l = new Level0Props(new Level0Layout(seed));
		return l;
	}

	/**
	 * A level's places: the one the player stands in, then each not yet found within {@link #PLACE_SIGHT} blocks, in
	 * view (the column's middle at eye height inside the sight cone), whose line from the eye is clear or ends on that
	 * same column (walls, doors, windows are seen by their faces). Layout math per column; rays (up to three a column) only
	 * for columns of places not found yet, at most {@link #PLACE_RAYS} a pass, none once every place is found.
	 */
	private static void places(ServerPlayer p, Vec3 eye, Vec3 look, String level, java.util.function.BiFunction<Integer, Integer, Place> placeAt) {
		List<Place> all = Place.of(level);
		List<String> f = found(p);
		if (all.stream().allMatch(pl -> f.contains(placeKey(pl)))) return;
		int px = net.minecraft.util.Mth.floor(p.getX()), pz = net.minecraft.util.Mth.floor(p.getZ());
		Place here = placeAt.apply(px, pz);
		if (here != null) unlock(p, placeKey(here));
		int rays = 0;
		java.util.EnumSet<Place> seen = java.util.EnumSet.noneOf(Place.class);
		for (int dx = -PLACE_SIGHT; dx <= PLACE_SIGHT; dx++) {
			for (int dz = -PLACE_SIGHT; dz <= PLACE_SIGHT; dz++) {
				if (dx * dx + dz * dz > PLACE_SIGHT * PLACE_SIGHT || dx == 0 && dz == 0) continue;
				int x = px + dx, z = pz + dz;
				Vec3 target = new Vec3(x + 0.5, eye.y, z + 0.5);
				Vec3 to = target.subtract(eye);
				if (to.normalize().dot(look) < VIEW_COS) continue;
				Place at = placeAt.apply(x, z);
				if (at == null || seen.contains(at) || has(p, placeKey(at))) continue;
				// The column's middle, then its two faces toward the player (a wall seen at a slant can hide its middle
				// behind the next column's corner).
				double sx = Math.signum(eye.x - target.x) * 0.49, sz = Math.signum(eye.z - target.z) * 0.49;
				for (Vec3 aim : new Vec3[] {target, target.add(sx, 0, 0), target.add(0, 0, sz)}) {
					if (rays++ >= PLACE_RAYS) return;
					if (sees(p, eye, aim, x, z)) {
						seen.add(at);
						unlock(p, placeKey(at));
						break;
					}
				}
			}
		}
	}

	/**
	 * The line from the eye to {@code aim} is clear, or ends on column (x, z). Glass, bars and fences (chain link, the
	 * interior windows) are seen through.
	 */
	private static boolean sees(ServerPlayer p, Vec3 eye, Vec3 aim, int x, int z) {
		Vec3 from = eye;
		for (int hop = 0; hop < 4; hop++) {
			net.minecraft.world.phys.BlockHitResult hit = p.level().clip(new net.minecraft.world.level.ClipContext(from, aim,
					net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
			if (hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS) return true;
			BlockPos b = hit.getBlockPos();
			if (b.getX() == x && b.getZ() == z) return true;
			net.minecraft.world.level.block.Block block = p.level().getBlockState(b).getBlock();
			if (!(block instanceof net.minecraft.world.level.block.IronBarsBlock || block instanceof net.minecraft.world.level.block.TransparentBlock
					|| block instanceof com.yeyito.backrooms.block.level0.InteriorWindowBlock)) return false;
			// Past it: on from where the line leaves that block.
			Vec3 dir = aim.subtract(from).normalize();
			net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(b);
			java.util.Optional<Vec3> out = box.clip(aim, from);   // backwards: where the line enters it from the far side
			if (out.isEmpty()) return false;
			from = out.get().add(dir.scale(0.01));
		}
		return false;
	}

	private static final int PLACE_RAYS = 48;

	private static String creatureKey(Entity e) {
		return ENTITIES + "/" + BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath();
	}

	private static void unlockCreature(ServerPlayer p, Entity e) {
		if (CREATURES.contains(e.getType())) unlock(p, creatureKey(e));
	}

	/** The note's id, giving a blank note the next one of this level's this player hasn't read (any, once all are). */
	public static String noteOf(Player p, ItemStack stack) {
		String id = stack.get(BackroomsComponents.NOTE);
		if (id != null && NOTE_IDS.contains(id)) return id;
		List<String> here = NOTES_BY_LEVEL.getOrDefault(p.level().dimension().identifier().getPath(), NOTES_BY_LEVEL.get("level_0"));
		id = here.stream().filter(n -> !has(p, NOTES + "/" + n)).findFirst()
				.orElseGet(() -> here.get(p.getRandom().nextInt(here.size())));
		stack.set(BackroomsComponents.NOTE, id);
		return id;
	}
}
