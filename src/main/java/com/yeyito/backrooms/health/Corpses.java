package com.yeyito.backrooms.health;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.player.Vitals;
import com.yeyito.backrooms.sleep.Sleep;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.GameType;
import org.jspecify.annotations.Nullable;

/**
 * Bodies (design/health/CARE.md). A player who dies leaves a body where they fell: a vanilla mannequin wearing their
 * skin, lying on its back, with their body (wounds, blood) and everything they carried. Others can carry it, search it,
 * dress its wounds, give it blood, and try CPR. For a few minutes after death (longer while someone keeps up CPR) the
 * right death can be undone: the heart starts, and the player comes back in that body, out cold, with what is left on it.
 * A head that took too much, sepsis, starving, burning and the void are not undone; a body that bled out needs blood
 * first. The body stays after that window; it is just a body then.
 */
public final class Corpses {
	/** How long after death a body can still be brought back, ticks of the brain's clock (CPR slows it to 1/5). */
	public static final int WINDOW = 6 * 60 * 20;
	/** A body that bled out needs at least this much blood back in it before the heart has anything to move. */
	public static final float BLOOD_TO_START = 2.6f;
	/** Compressions per cycle, then two breaths. */
	public static final int CYCLE = 30;

	/** What a body knows: whose it was, their body as it was at death, the brain's clock, and what the run had left in them. */
	public static final class Data {
		public UUID owner;
		public String name;
		public Body body;
		public int clock;
		/** Last game tick accounted for, or -1 for bodies from saves without this field. */
		private long lastTick;
		public String cause;
		public boolean gone;
		public int food;
		public float saturation;
		public int thirst;
		public float sanity;
		public float fatigue;

		public Data(UUID owner, String name, Body body, int clock, String cause, boolean gone, int food, float saturation, int thirst, float sanity, float fatigue, long lastTick) {
			this.owner = owner;
			this.name = name;
			this.body = body;
			this.clock = clock;
			this.cause = cause;
			this.gone = gone || finalInjury(body);
			this.food = food;
			this.saturation = saturation;
			this.thirst = thirst;
			this.sanity = sanity;
			this.fatigue = fatigue;
			this.lastTick = lastTick;
		}

		public Data copy() {
			return new Data(owner, name, body.copy(), clock, cause, gone, food, saturation, thirst, sanity, fatigue, lastTick);
		}

		/** Death causes that can't be undone (the damage type's path). */
		private static final Set<String> FINAL = Set.of("head", "sepsis", "starved", "burned", "thirst", "generic_kill", "out_of_world", "outside_border");

		/** A single death message (e.g. blood loss) can hide another fatal injury in the same tick. */
		private static boolean finalInjury(Body b) {
			if (b.sepsis >= 100 || Health.fatalBurns(b)) return true;
			for (int i = 0; i < b.organs.length; i++) {
				if (b.organs[i] <= 0 && FINAL.contains(Health.organCause(b, i).identifier().getPath())) return true;
			}
			return false;
		}

		/** Past bringing back: the window ran out, the death was final, or the brain is gone. */
		public boolean beyond() {
			return gone || FINAL.contains(cause) || body.organs[Body.BRAIN] <= 0;
		}

		public static final Codec<Data> CODEC = RecordCodecBuilder.create(i -> i.group(
				UUIDUtil.CODEC.fieldOf("owner").forGetter(d -> d.owner),
				Codec.STRING.fieldOf("name").forGetter(d -> d.name),
				Body.CODEC.fieldOf("body").forGetter(d -> d.body),
				Codec.INT.fieldOf("clock").forGetter(d -> d.clock),
				Codec.STRING.fieldOf("cause").forGetter(d -> d.cause),
				Codec.BOOL.fieldOf("gone").forGetter(d -> d.gone),
				Codec.INT.optionalFieldOf("food", 20).forGetter(d -> d.food),
				Codec.FLOAT.optionalFieldOf("saturation", 5f).forGetter(d -> d.saturation),
				Codec.INT.optionalFieldOf("thirst", 20).forGetter(d -> d.thirst),
				Codec.FLOAT.optionalFieldOf("sanity", 1f).forGetter(d -> d.sanity),
				Codec.FLOAT.optionalFieldOf("fatigue", 0f).forGetter(d -> d.fatigue),
				Codec.LONG.optionalFieldOf("last_tick", -1L).forGetter(d -> d.lastTick)
		).apply(i, Data::new));
	}

	public static final AttachmentType<Data> CORPSE = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "corpse"),
			b -> b.persistent(Data.CODEC).syncWith(ByteBufCodecs.fromCodec(Data.CODEC), AttachmentSyncPredicate.all()));

	/** The body belonging to this death. Chunk and player saves can be from different autosaves after a crash. */
	private static final AttachmentType<UUID> LAST_BODY = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "last_body"),
			b -> b.persistent(UUIDUtil.CODEC).copyOnDeath());

	/** An item on the body and the inventory slot it came from (so a body brought back gets its things where they were). */
	public record Kept(int slot, ItemStack stack) {
		public static final Codec<Kept> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.INT.fieldOf("slot").forGetter(Kept::slot),
				ItemStack.CODEC.fieldOf("stack").forGetter(Kept::stack)).apply(i, Kept::new));
	}

	/** Searchable stacks in order, including any beyond the six rows (slot -1 = put there by someone else). Not synced. */
	public static final AttachmentType<List<Kept>> ITEMS = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "corpse_items"),
			b -> b.persistent(Kept.CODEC.listOf()));

	/** Client asks to search the body with this entity id. */
	public record Search(int id) implements CustomPacketPayload {
		public static final Type<Search> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "search_body"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Search> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Search::id, Search::new);

		@Override
		public Type<Search> type() {
			return TYPE;
		}
	}

	private static final int SLOTS = 54;

	/** Server state per loaded body: its open search grid (shared by everyone searching), CPR going on. */
	private static final class Live {
		@Nullable SimpleContainer grid;
		int[] origin;
		final ArrayDeque<Kept> overflow = new ArrayDeque<>();
		boolean refill;
		long cprUntil;
	}

	/** Each rescuer plays a separate cycle. Only the last thirty pushes belong to the
	 * breaths that finish it, even if they backed out of an earlier attempt. */
	private static final class Compressions {
		final int target;
		final float[] quality = new float[CYCLE];
		int pumps;
		int batch;

		Compressions(int target) {
			this.target = target;
		}
	}

	private static final AttachmentType<Compressions> PUSHES = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "cpr_pushes"));
	// The open grid refers back to its body. Keep it on that entity: even a weak-key map
	// would hold every searched body (and its world) through the grid.
	private static final AttachmentType<Live> LIVE = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "corpse_live"),
			b -> b.initializer(Live::new));
	private static final Set<Mannequin> LOADED = java.util.Collections.newSetFromMap(new WeakHashMap<>());
	/** Players being brought back right now (NoRespawn leaves them in survival). */
	private static final Set<UUID> REVIVING = new HashSet<>();
	/** Bodies made during a death, for AFTER_DEATH to give them their cause. */
	private static final WeakHashMap<ServerPlayer, Mannequin> JUST_DIED = new WeakHashMap<>();

	private Corpses() {}

	static void init() {
		PayloadTypeRegistry.serverboundPlay().register(Search.TYPE, Search.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Search.TYPE, (m, ctx) -> search(ctx.player(), ctx.player().level().getEntity(m.id())));
		ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
			if (e instanceof Mannequin m && m.hasAttached(CORPSE)) {
				LOADED.add(m);
				tick(m);   // catch up before anyone can start CPR
			}
		});
		ServerEntityEvents.ENTITY_UNLOAD.register((e, level) -> {
			if (e instanceof Mannequin m) {
				LOADED.remove(m);
				m.removeAttached(LIVE);
			}
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((e, source) -> {
			if (!(e instanceof ServerPlayer p)) return;
			Mannequin m = JUST_DIED.remove(p);
			if (m == null) return;
			Data d = data(m);
			if (d == null) return;
			d.cause = cause(source);
			changed(m);
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (Mannequin m : List.copyOf(LOADED)) {
				if (m.isRemoved()) {
					LOADED.remove(m);
					continue;
				}
				refill(m);
				tick(m);
			}
		});
	}

	public static boolean is(@Nullable Entity e) {
		return e instanceof Mannequin && e.hasAttached(CORPSE);
	}

	public static @Nullable Data data(Entity e) {
		return e.getAttached(CORPSE);
	}

	public static Body body(Entity e) {
		Data d = data(e);
		return d != null ? d.body : new Body();
	}

	/** Push the body's data to everyone (it is changed in place). */
	public static void changed(Entity e) {
		Data d = data(e);
		if (d != null) e.setAttached(CORPSE, d.copy());
	}

	public static boolean reviving(UUID id) {
		return REVIVING.contains(id);
	}

	private static String cause(DamageSource s) {
		return s.typeHolder().unwrapKey().map(k -> k.identifier().getPath()).orElse("unknown");
	}

	// ---------- death ----------
	/**
	 * A player died (Player.dropEquipment, survival or adventure): the body lies down where they fell, holding everything
	 * they carried. Someone carrying them keeps carrying the body. Returns the body (null for creative/spectator).
	 */
	public static @Nullable Mannequin create(ServerPlayer p) {
		if (p.isCreative() || p.isSpectator()) return null;
		ServerLevel level = p.level();
		Mannequin m = net.minecraft.world.entity.EntityTypes.MANNEQUIN.create(level, EntitySpawnReason.TRIGGERED);
		if (m == null) return null;
		com.yeyito.backrooms.mixin.MannequinInvoker a = (com.yeyito.backrooms.mixin.MannequinInvoker) m;
		a.backrooms$setProfile(ResolvableProfile.createResolved(p.getGameProfile()));
		a.backrooms$setImmovable(true);
		a.backrooms$setHideDescription(true);
		m.setMainArm(p.getMainArm());
		m.setPermanentlyInvulnerable(true);
		m.setPose(Pose.SLEEPING);
		m.snapTo(p.getX(), p.getY(), p.getZ(), p.getYRot(), 0);
		m.yBodyRot = p.yBodyRot;
		m.yHeadRot = p.yBodyRot;
		Body b = Health.body(p).copy();
		b.unconscious = true;
		b.conscious = 0;
		b.organs[Body.HEART] = 0;
		Data d = new Data(p.getUUID(), p.getGameProfile().name(), b, 0, "unknown", false, p.getFoodData().getFoodLevel(),
				p.getFoodData().getSaturationLevel(), Vitals.thirst(p), Vitals.sanity(p), Sleep.rest(p).fatigue, level.getGameTime());
		m.setAttached(CORPSE, d);
		p.setAttached(LAST_BODY, m.getUUID());
		// everything they carried, in inventory order
		List<Kept> kept = new ArrayList<>();
		var inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.removeItemNoUpdate(i);
			if (s.isEmpty()) continue;
			kept.add(new Kept(i, s));
		}
		// Closing returns the cursor and temporary crafting inputs to the player. Make room first
		// (even a full pack cannot spill them), then collect them before a late close or logout.
		p.doCloseContainer();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.removeItemNoUpdate(i);
			if (!s.isEmpty()) kept.add(new Kept(-1, s));
		}
		m.setAttached(ITEMS, kept);
		dressFrom(m, kept);
		level.addFreshEntity(m);
		LOADED.add(m);
		JUST_DIED.put(p, m);
		if (p.getVehicle() instanceof ServerPlayer carrier) {
			p.stopRiding();
			Carry.mount(carrier, m);
			m.setPose(Pose.SLEEPING);
		}
		return m;
	}

	/** What the body is seen wearing: the armour still on it (or put back on it in the grid's armour order). */
	private static void dressFrom(Mannequin m, List<Kept> kept) {
		EquipmentSlot[] armour = {EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};
		for (EquipmentSlot s : armour) m.setItemSlot(s, ItemStack.EMPTY);
		for (Kept k : kept) {
			if (k.slot() >= 36 && k.slot() < 40) m.setItemSlot(armour[k.slot() - 36], k.stack().copy());
		}
	}

	// ---------- the clock ----------
	private static void tick(Mannequin m) {
		Data d = data(m);
		if (d == null || d.gone) return;
		long now = m.level().getGameTime();
		long elapsed = d.lastTick < 0 ? 0 : now - d.lastTick;
		d.lastTick = now;
		if (elapsed <= 0) return;
		// Game time counts even outside ticking chunks. Only active CPR slows the clock to one fifth.
		Live l = m.getAttached(LIVE);
		if (l != null && now < l.cprUntil && now % 5 != 0) elapsed--;
		d.clock += (int) Math.min(elapsed, WINDOW);
		if (d.clock >= WINDOW) {
			d.gone = true;
			changed(m);
		}
	}

	/** Set down from someone's shoulder: lie back down. */
	static void laidDown(Entity e) {
		e.setPose(Pose.SLEEPING);
		e.refreshDimensions();
	}

	// ---------- CPR ----------
	/**
	 * CPR on a body from Treatment: {@code count} > 0 is that many compressions of average quality {@code amount}; 0 is
	 * the two breaths that end a cycle, of quality {@code amount}. Each cycle may start the heart.
	 */
	static void cpr(ServerPlayer doer, Entity e, float amount, int count) {
		Data d = data(e);
		if (d == null || d.beyond()) return;
		Compressions pushes = doer.getAttached(PUSHES);
		if (pushes == null || pushes.target != e.getId()) {
			if (count <= 0) return;
			pushes = new Compressions(e.getId());
			doer.setAttached(PUSHES, pushes);
		}
		float q = Math.max(0, Math.min(1, amount));
		if (count > 0) {
			int n = Math.min(count, CYCLE);
			pushes.batch = n;
			for (int i = 0; i < n; i++) pushes.quality[pushes.pumps++ % CYCLE] = q;
			var rest = Sleep.rest(doer);
			rest.fatigue = Math.min(1, rest.fatigue + 0.0015f * n);   // it's hard work
			if (pushes.pumps % 10 < n) e.level().playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.WOOL_STEP, SoundSource.PLAYERS, 0.5f, 0.6f);
		}
		// Older clients send ten pushes together, about 5.5 seconds apart.
		Live l = e.getAttachedOrCreate(LIVE);
		l.cprUntil = Math.max(l.cprUntil, e.level().getGameTime() + (pushes.batch == 10 ? 120 : 60));
		if (count > 0) return;
		doer.removeAttached(PUSHES);
		if (pushes.pumps < CYCLE) return;
		float total = 0;
		for (float push : pushes.quality) total += push;
		float cycle = total / CYCLE * (0.5f + 0.5f * q);
		if (doer.getRandom().nextFloat() < chance(d, cycle)) revive(e);
	}

	/** Chance of the next cycle starting the heart at this quality, for tests and the guide. */
	public static float chance(Data d, float cycleQuality) {
		if (d.beyond()) return 0;
		Body b = d.body;
		float blood = b.blood < BLOOD_TO_START ? 0 : Math.min(1, 0.5f + (b.blood - BLOOD_TO_START) / 0.4f);
		return 0.45f * cycleQuality * (1 - 0.6f * d.clock / (float) WINDOW) * blood * (b.adrenaline > 0 ? 1.6f : 1);
	}

	/**
	 * The heart starts: the player comes back in this body, out cold where it lies, with its wounds and whatever is still
	 * on it. They must be in the game (on the death screen or spectating). Returns the player, or null.
	 */
	public static @Nullable ServerPlayer revive(Entity e) {
		Data d = data(e);
		if (d == null || e.isRemoved() || chance(d, 1) <= 0 || !(e.level() instanceof ServerLevel level)) return null;
		ServerPlayer p = level.getServer().getPlayerList().getPlayer(d.owner);
		if (p == null || p.hasDisconnected() || p.isAlive() && !p.isSpectator()) return null;
		// Pre-marker player saves can still be revived using the owner UUID.
		UUID last = p.getAttached(LAST_BODY);
		if (last != null && !e.getUUID().equals(last)) return null;
		if (!p.isAlive()) {
			REVIVING.add(d.owner);
			try {
				// PlayerList.respawn alone leaves the connection controlling the dead player and waiting
				// for a respawn. Use the same path as leaving the death screen to rebind it and reset loading.
				p.connection.handleClientCommand(new ServerboundClientCommandPacket(ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
				p = p.connection.getPlayer();
				if (!p.isAlive()) return null;
			} finally {
				REVIVING.remove(d.owner);
			}
		}
		Entity carrier = e.getVehicle();
		if (carrier != null) e.stopRiding();
		p.setGameMode(GameType.SURVIVAL);
		p.teleportTo(level, e.getX(), e.getY(), e.getZ(), Set.of(), e.getYRot(), 0, true);
		Body b = d.body.copy();
		float lost = d.clock / (float) WINDOW;
		b.organs[Body.BRAIN] = Math.max(5, Math.min(b.organs[Body.BRAIN], 100 - 70 * lost));
		b.organs[Body.HEART] = Math.max(b.organs[Body.HEART], 25);
		b.organs[Body.LUNGS] = Math.max(b.organs[Body.LUNGS], 20);
		b.conscious = 0;
		b.unconscious = true;
		p.setAttached(Health.BODY, b);
		p.getFoodData().setFoodLevel(d.food);
		p.getFoodData().setSaturation(d.saturation);
		Vitals.setThirst(p, d.thirst);
		Vitals.setSanity(p, Math.max(0, d.sanity - 0.1f));
		Sleep.rest(p).fatigue = d.fatigue;
		Health.markDirty(p);
		// their things back where they were (the slot taken by now, or put there by someone else: anywhere free)
		List<Kept> kept = takeItems(e);
		var inv = p.getInventory();
		List<ItemStack> loose = new ArrayList<>();
		for (Kept k : kept) {
			if (k.slot() < 0 || k.slot() >= inv.getContainerSize() || !inv.getItem(k.slot()).isEmpty()) {
				loose.add(k.stack());
				continue;
			}
			// A friend can top up e.g. a torch stack in Search, but the Light slot holds just one.
			int slot = p.inventoryMenu.findSlot(inv, k.slot()).orElse(-1);
			int max = slot < 0 ? k.stack().getMaxStackSize() : p.inventoryMenu.getSlot(slot).getMaxStackSize(k.stack());
			inv.setItem(k.slot(), k.stack().split(max));
			if (!k.stack().isEmpty()) loose.add(k.stack());
		}
		for (ItemStack stack : loose) inv.placeItemBackInInventory(stack, net.minecraft.util.Prediction.SERVER_ONLY);
		level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.PLAYER_BREATH, SoundSource.PLAYERS, 1f, 0.8f);
		e.removeAttached(LIVE);
		LOADED.remove(e);
		e.discard();
		if (carrier instanceof ServerPlayer c) Carry.mount(c, p);
		com.yeyito.backrooms.player.RunLog.revived(p);
		return p;
	}

	// ---------- searching ----------
	/** Opens the body's things as a 9 x 6 grid; everyone searching it sees the same grid. */
	public static void search(ServerPlayer p, @Nullable Entity e) {
		if (e == null || !is(e) || !canSearch(p, e)) return;
		Container grid = grid(e);
		Data d = data(e);
		p.openMenu(new SimpleMenuProvider((id, inv, pl) -> ChestMenu.sixRows(id, inv, grid), Component.literal(d != null ? d.name : "")));
	}

	private static boolean canSearch(Player p, Entity e) {
		return Health.active(p) && !Care.down(p) && Care.inReach(p, e);
	}

	private static SimpleContainer grid(Entity e) {
		Live l = e.getAttachedOrCreate(LIVE);
		if (l.grid != null) return l.grid;
		List<Kept> kept = e.getAttachedOrElse(ITEMS, List.of());
		int[] origin = new int[SLOTS];
		java.util.Arrays.fill(origin, -1);
		SimpleContainer grid = new SimpleContainer(SLOTS) {
			@Override
			public boolean stillValid(Player player) {
				return e.getAttached(LIVE) == l && canSearch(player, e);
			}

			@Override
			public void setChanged() {
				super.setChanged();
				if (e.getAttached(LIVE) == l && !e.isRemoved()) store(e, l);
			}
		};
		for (int i = 0; i < kept.size() && i < SLOTS; i++) {
			grid.setItem(i, kept.get(i).stack().copy());
			origin[i] = kept.get(i).slot();
		}
		if (kept.size() > SLOTS) l.overflow.addAll(kept.subList(SLOTS, kept.size()));
		l.origin = origin;
		l.grid = grid;
		return grid;
	}

	/** The doll can hold 56 stacks. Expose the rest in free search slots only after clicks finish:
	 * setting a slot during a transfer could overwrite the new stack or transfer it as well. */
	private static void refill(Entity e) {
		Live l = e.getAttached(LIVE);
		if (l == null || !l.refill || l.grid == null) return;
		l.refill = false;
		for (int i = 0; i < SLOTS && !l.overflow.isEmpty(); i++) {
			if (!l.grid.getItem(i).isEmpty()) continue;
			Kept next = l.overflow.removeFirst();
			l.origin[i] = next.slot();
			l.grid.setItem(i, next.stack().copy());
		}
	}

	/** The grid changed: write it back (an item moved or replaced loses its old slot). */
	private static void store(Entity e, Live l) {
		if (l.grid == null) return;
		List<Kept> kept = new ArrayList<>();
		List<Kept> before = e.getAttachedOrElse(ITEMS, List.of());
		for (int i = 0; i < SLOTS; i++) {
			ItemStack s = l.grid.getItem(i);
			if (s.isEmpty()) {
				l.origin[i] = -1;
				continue;
			}
			int slot = l.origin[i];
			// still the same thing that came off them in that slot?
			boolean same = false;
			for (Kept k : before) if (k.slot() == slot && slot >= 0 && ItemStack.isSameItem(k.stack(), s)) same = true;
			if (!same) l.origin[i] = slot = -1;
			kept.add(new Kept(slot, s.copy()));
		}
		l.refill = kept.size() < SLOTS && !l.overflow.isEmpty();
		kept.addAll(l.overflow);
		e.setAttached(ITEMS, kept);
		if (e instanceof Mannequin m) dressFrom(m, kept);
	}

	private static List<Kept> takeItems(Entity e) {
		Live l = e.getAttached(LIVE);
		if (l != null && l.grid != null) store(e, l);
		List<Kept> kept = e.getAttachedOrElse(ITEMS, List.of());
		if (l != null && l.grid != null) l.grid.clearContent();
		e.setAttached(ITEMS, List.of());
		return kept;
	}
}
