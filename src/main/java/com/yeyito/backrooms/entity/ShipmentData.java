package com.yeyito.backrooms.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.block.level1.BoltSealBlock;
import com.yeyito.backrooms.block.level1.Level1WorldBlocks;
import com.yeyito.backrooms.block.level1.AxisBlock;
import com.yeyito.backrooms.world.Level1;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The Shipment's side of Level 1's save (design/creatures/shipment/): once per world. Its container is stamped into the
 * container yard's empty slot ({@code Level1Layout.shipmentSlot()}) the first time a player comes within
 * {@link #STAMP_NEAR}; while it is sealed something inside knocks when anyone walks by; when its seal is snapped the
 * doors open and the Shipment is inside. From then on this keeps who it is for (the consignee) and the Shipment's
 * id, health and next redelivery, so that it keeps coming for them even when it has been left behind in chunks no one
 * has loaded (it is redelivered near them) and so that only one is ever about. Killed, it is done for this world.
 */
public final class ShipmentData extends SavedData {
	/** Nothing placed yet; the container sealed in its slot; opened (the Shipment out); delivered (killed). */
	public static final int NONE = 0, SEALED = 1, OPEN = 2, DONE = 3;
	/** The container is stamped when a player comes this close to its slot (it is dark: no one sees it appear). */
	public static final double STAMP_NEAR = 112;
	/** Knocking from inside when a player is this close to the doors. */
	public static final double KNOCK_NEAR = 20;
	/** The container's colour (rust) as Level1WorldBlocks.COLOR. */
	static final int RUST = 3;

	private static final Codec<ShipmentData> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.fieldOf("stage").forGetter(d -> d.stage),
			Codec.INT.listOf().optionalFieldOf("slot", List.of()).forGetter(d -> d.slot == null ? List.of() : java.util.Arrays.stream(d.slot).boxed().toList()),
			UUIDUtil.CODEC.optionalFieldOf("entity").forGetter(d -> Optional.ofNullable(d.entity)),
			UUIDUtil.CODEC.optionalFieldOf("consignee").forGetter(d -> Optional.ofNullable(d.consignee)),
			Codec.FLOAT.optionalFieldOf("health", 0F).forGetter(d -> d.health),
			Codec.LONG.optionalFieldOf("next", 0L).forGetter(d -> d.nextRedeliver),
			Codec.INT.optionalFieldOf("tugs", 0).forGetter(d -> d.tugs)).apply(i, ShipmentData::new));
	public static final SavedDataType<ShipmentData> TYPE = new SavedDataType<>(
			Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "shipment"), ShipmentData::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

	private int stage;
	private int @Nullable [] slot;
	private @Nullable UUID entity, consignee;
	private float health;
	private long nextRedeliver;
	private int tugs;
	private long knockAt;

	private ShipmentData() {}

	private ShipmentData(int stage, List<Integer> slot, Optional<UUID> entity, Optional<UUID> consignee, float health, long next, int tugs) {
		this.stage = stage;
		this.slot = slot.size() == 5 ? slot.stream().mapToInt(Integer::intValue).toArray() : null;
		this.entity = entity.orElse(null);
		this.consignee = consignee.orElse(null);
		this.health = health;
		this.nextRedeliver = next;
		this.tugs = tugs;
	}

	public static ShipmentData get(ServerLevel level) {
		ServerLevel l1 = level.getServer().getLevel(Level1.LEVEL);
		return (l1 != null ? l1 : level).getDataStorage().computeIfAbsent(TYPE);
	}

	public int stage() {
		return stage;
	}

	public int @Nullable [] slot() {
		return slot == null ? null : slot.clone();
	}

	public @Nullable UUID entity() {
		return entity;
	}

	public @Nullable UUID consignee() {
		return consignee;
	}

	void consignee(@Nullable UUID c) {
		if (!java.util.Objects.equals(consignee, c)) {
			consignee = c;
			setDirty();
		}
	}

	/** Whether this Shipment is the one: a stale copy (a chunk saved before it was redelivered) is not. */
	public boolean current(Shipment s) {
		return stage == OPEN && s.getUUID().equals(entity);
	}

	void track(Shipment s) {
		entity = s.getUUID();
		health = s.getHealth();
		setDirty();
	}

	/** Its last known health (a redelivered one carries on hurt). */
	public float health() {
		return health;
	}

	public long nextRedeliver() {
		return nextRedeliver;
	}

	/** Sets when it may next be redelivered (game time; QA sets it now). */
	public void nextRedeliver(long t) {
		nextRedeliver = t;
		setDirty();
	}

	void delivered() {
		stage = DONE;
		entity = null;
		setDirty();
	}

	/** Forgets everything (QA: a fresh world's Shipment). */
	public void reset() {
		stage = NONE;
		slot = null;
		entity = consignee = null;
		health = 0;
		nextRedeliver = 0;
		tugs = 0;
		setDirty();
	}

	static void init() {
		BoltSealBlock.init();
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (!level.dimension().equals(Level1.LEVEL)) return;
			ShipmentData d = level.getDataStorage().computeIfAbsent(TYPE);
			if (d.stage != DONE) d.tick(level);
		});
	}

	// ---- the slot ----

	/** Where the world's Shipment goes: the container yard's empty slot, or null (no yard in range). */
	static int @Nullable [] worldSlot(ServerLevel level) {
		return Level1.layout(level).shipmentSlot();
	}

	/** Facing of the door end (0 south, 1 west, 2 north, 3 east) as a Direction: outward from the doors. */
	public static Direction facing(int[] s) {
		return Direction.from2DDataValue(s[4]);
	}

	/** The container's floor-level y (its bottom row), from the yard floor under its middle. */
	static int baseY(ServerLevel level, int[] s) {
		return Level1Spawner.floorY(level, (s[0] + s[2]) / 2, (s[1] + s[3]) / 2);
	}

	/** The middle of the door end's bottom row (inside the doors). */
	public static BlockPos doorPos(ServerLevel level, int[] s) {
		Direction f = facing(s);
		int y = baseY(level, s);
		int cx = (s[0] + s[2]) / 2, cz = (s[1] + s[3]) / 2;
		return switch (f) {
			case WEST -> new BlockPos(s[0], y, cz);
			case EAST -> new BlockPos(s[2], y, cz);
			case NORTH -> new BlockPos(cx, y, s[1]);
			default -> new BlockPos(cx, y, s[3]);
		};
	}

	/** The seal: on the doors at chest height, outside. */
	public static BlockPos sealPos(ServerLevel level, int[] s) {
		return doorPos(level, s).above().relative(facing(s));
	}

	/** Where it stands packed: deep inside, two from the far end. */
	static BlockPos insidePos(ServerLevel level, int[] s) {
		return doorPos(level, s).relative(facing(s).getOpposite(), 9);
	}

	private static boolean loaded(ServerLevel level, int[] s) {
		return level.hasChunksAt(s[0], s[1], s[2], s[3]) && level.isLoaded(sealPos(level, s));
	}

	/**
	 * Stamps the sealed container into slot {@code s} (QA calls it straight): rust-red corrugated steel three high, a
	 * one-block passage up the middle two high, the door end shut, the seal on it. Returns whether it was placed.
	 */
	public boolean stamp(ServerLevel level, int[] s) {
		if (!loaded(level, s)) return false;
		Direction f = facing(s);
		boolean ax = s[2] - s[0] > s[3] - s[1];
		int y0 = baseY(level, s);
		BlockPos door = doorPos(level, s);
		for (int x = s[0]; x <= s[2]; x++) {
			for (int z = s[1]; z <= s[3]; z++) {
				int ci = ax ? z - s[1] : x - s[0];
				boolean doorEnd = ax ? x == door.getX() : z == door.getZ();
				for (int lv = 0; lv < 3; lv++) {
					BlockPos p = new BlockPos(x, y0 + lv, z);
					BlockState st;
					if (doorEnd) {
						int slotN = f == Direction.SOUTH || f == Direction.WEST ? ci : 2 - ci;
						st = Level1WorldBlocks.CONTAINER_DOORS.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, f)
								.setValue(Level1WorldBlocks.COLOR, RUST).setValue(Level1WorldBlocks.LEVEL, lv).setValue(Level1WorldBlocks.SLOT, slotN);
					} else if (ci == 1 && lv < 2 && !(ax ? x == (f == Direction.WEST ? s[2] : s[0]) : z == (f == Direction.NORTH ? s[3] : s[1]))) {
						st = Blocks.AIR.defaultBlockState();
					} else {
						st = Level1WorldBlocks.SHIPPING_CONTAINER.defaultBlockState().setValue(AxisBlock.AXIS, ax ? Direction.Axis.X : Direction.Axis.Z)
								.setValue(Level1WorldBlocks.COLOR, RUST).setValue(Level1WorldBlocks.LEVEL, lv);
					}
					level.setBlock(p, st, Block.UPDATE_CLIENTS);
				}
			}
		}
		BlockPos seal = sealPos(level, s);
		level.setBlock(seal, BoltSealBlock.BLOCK.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, f), Block.UPDATE_ALL);
		slot = s.clone();
		stage = SEALED;
		tugs = 0;
		setDirty();
		return true;
	}

	/** A tug at the seal: the third one (or the first with a crowbar) snaps it, the doors open, and it is in there. */
	public boolean tug(ServerLevel level, ServerPlayer player, boolean crowbar) {
		if (stage != SEALED || slot == null) return false;
		BlockPos seal = sealPos(level, slot);
		knockAt = Long.MAX_VALUE;   // it goes quiet the moment the seal is touched
		if (!crowbar && ++tugs < 3) {
			setDirty();
			level.playSound(null, seal, Shipment.SEAL_TUG, SoundSource.BLOCKS, 0.9F, 0.9F + tugs * 0.08F);
			return false;
		}
		open(level, player);
		return true;
	}

	/** The seal snaps, the doors swing open, and the Shipment is inside, packed, addressed to {@code player}. */
	public @Nullable Shipment open(ServerLevel level, ServerPlayer player) {
		if (slot == null) return null;
		BlockPos seal = sealPos(level, slot), door = doorPos(level, slot);
		level.setBlock(seal, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		level.playSound(null, seal, Shipment.SEAL_SNAP, SoundSource.BLOCKS, 1.0F, 1.0F);
		level.playSound(null, door.above(), Shipment.DOORS, SoundSource.BLOCKS, 2.0F, 1.0F);
		level.setBlock(door, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		level.setBlock(door.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		Shipment s = BackroomsEntities.SHIPMENT.create(level, EntitySpawnReason.EVENT);
		if (s == null) return null;
		BlockPos in = insidePos(level, slot);
		float yaw = facing(slot).toYRot();
		s.snapTo(in.getX() + 0.5, in.getY(), in.getZ() + 0.5, yaw, 0);
		s.setYHeadRot(yaw);
		s.setYBodyRot(yaw);
		s.pack(player.getUUID());
		level.addFreshEntity(s);
		stage = OPEN;
		consignee = player.getUUID();
		nextRedeliver = level.getGameTime() + Shipment.REDELIVER_GAP;
		track(s);
		return s;
	}

	// ---- ticking ----

	private void tick(ServerLevel level) {
		long now = level.getGameTime();
		switch (stage) {
			case NONE -> {
				if (now % 40 != 0) return;
				int[] s = worldSlot(level);
				if (s == null) return;
				double cx = (s[0] + s[2]) / 2.0 + 0.5, cz = (s[1] + s[3]) / 2.0 + 0.5;
				for (ServerPlayer p : level.players()) {
					double dx = p.getX() - cx, dz = p.getZ() - cz;
					if (dx * dx + dz * dz <= STAMP_NEAR * STAMP_NEAR && stamp(level, s)) return;
				}
			}
			case SEALED -> knock(level, now);
			case OPEN -> {
				if (now % 20 == 0) followUp(level, now);
			}
			default -> {}
		}
	}

	/** Sealed: knocking from inside (three dull blows on the steel) when someone walks by; up close, something shifting. */
	private void knock(ServerLevel level, long now) {
		if (slot == null || tugs > 0 || now < knockAt || now % 10 != 0 || !level.isLoaded(sealPos(level, slot))) return;
		BlockPos door = doorPos(level, slot).above();
		Vec3 at = Vec3.atCenterOf(door);
		ServerPlayer near = null;
		for (ServerPlayer p : level.players()) {
			if (p.isSpectator() || !p.isAlive()) continue;
			if (p.position().distanceTo(at) <= KNOCK_NEAR && (near == null || p.distanceToSqr(at) < near.distanceToSqr(at))) near = p;
		}
		if (near == null) return;
		boolean close = near.position().distanceTo(at) < 6;
		BlockPos from = insidePos(level, slot).above();
		if (close && level.getRandom().nextInt(3) == 0) level.playSound(null, from, Shipment.SHIFT, SoundSource.HOSTILE, 1.0F, 0.9F + level.getRandom().nextFloat() * 0.2F);
		else level.playSound(null, door, Shipment.KNOCK, SoundSource.HOSTILE, 1.6F, 0.92F + level.getRandom().nextFloat() * 0.12F);
		knocks++;
		knockAt = now + 110 + level.getRandom().nextInt(140);
	}

	/** For the QA: knocks heard so far. */
	public int knocks;

	/**
	 * Opened: if the Shipment has been left behind where no one has it loaded and its consignee is about in Level 1,
	 * it is redelivered near them (a new copy with the old one's health; the old one discards itself if it ever loads).
	 */
	private void followUp(ServerLevel level, long now) {
		if (consignee == null || now < nextRedeliver) return;
		if (entity != null && level.getEntity(entity) instanceof Shipment s && s.isAlive()) return;
		if (!(level.getPlayerByUUID(consignee) instanceof ServerPlayer p) || !Shipment.consignable(p)) return;
		Shipment s = Shipment.deliverNear(level, p, level.getRandom(), health);
		nextRedeliver = now + (s != null ? Shipment.REDELIVER_GAP : 100);
		if (s != null) track(s);
		setDirty();
	}

	/** Keep the copy that is redelivered in step with the original through saves and chunk unloads. */
	void rememberHealth(Shipment s) {
		if (!current(s) || health == s.getHealth()) return;
		health = s.getHealth();
		setDirty();
	}
}
