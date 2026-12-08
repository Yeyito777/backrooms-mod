package com.yeyito.backrooms.entity;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.block.level1.BreakerBoxBlock;
import com.yeyito.backrooms.block.level1.Level1Blocks;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Damage;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Layout;
import com.yeyito.backrooms.world.Level1Props;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Level 1's rare creature (design/creatures/hauler/): a grey scavenger bent double under a canvas sack, that lives off
 * the breaker boxes. It goes to a box that has fuses in it, throws the handle off (the district goes dark) and pulls
 * the fuses one by one into its sack, then moves on to the next box with fuses, so districts a player lit go dark
 * behind them. It never fights for them: seen up close it runs, and a player who keeps on its heels makes it drop a
 * fuse to lighten the load ({@link #PRESSED}); every hit knocks one out, and killed it spills the lot. Cornered, it
 * rears back with a hiss and shoves its way out ({@link #WINDUP}). With a full sack ({@link #FULL}), or no box left
 * near, it carries the fuses off into the dark and is gone.
 */
public class Hauler extends Monster {
	public static final byte WORKING = 0, PULLING = 1, FLEEING = 2, LEAVING = 3, SHOVING = 4;
	private static final EntityDataAccessor<Byte> MODE = SynchedEntityData.defineId(Hauler.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Byte> CARRIED = SynchedEntityData.defineId(Hauler.class, EntityDataSerializers.BYTE);

	/** Fuses it carries before it takes them away. */
	public static final int FULL = 5;
	/** Ticks between pulls at a box (the handle first, then a fuse each time). */
	public static final int PULL_EVERY = 30;
	/** Blocks within which a player in sight makes it run. */
	public static final double SPOOK = 12;
	/** Ticks a player must stay within {@link #HEELS} blocks while it runs before it drops a fuse. */
	public static final int PRESSED = 50;
	public static final double HEELS = 3.5;
	/** Ticks from the hiss to the shove, and how close the player must be for both. */
	public static final int WINDUP = 11;
	public static final double REACH = 2.2;
	/** Ticks a player can stay within {@link #REACH} of it while it runs (it can't shake them) before it shoves. */
	public static final int CORNERED = 30;
	/** A box with a player this close is left alone. */
	static final double BUSY = 16;
	/** How far it looks for the next box. */
	static final int SEARCH = 64;

	public static final SoundEvent CHITTER = sound("chitter");
	public static final SoundEvent JINGLE = sound("jingle");
	public static final SoundEvent RUMMAGE = sound("rummage");
	public static final SoundEvent HISS = sound("hiss");
	public static final SoundEvent SHOVE = sound("shove");
	public static final SoundEvent HURT = sound("hurt");
	public static final SoundEvent DEATH = sound("death");
	static final byte SHOVE_EVENT = 4;

	public final AnimationState idleAnimationState = new AnimationState();
	public final AnimationState pullAnimationState = new AnimationState();
	public final AnimationState shoveAnimationState = new AnimationState();

	/** What it has pulled, in order (fuses; a master fuse when the box had one). */
	private final List<ItemStack> sack = new ArrayList<>();
	private @Nullable BlockPos box;
	private int pullIn, repathIn, pressed, calm, windup, jingleIn, shoveCooldown, stuck, close;
	private @Nullable Vec3 lastPos;
	/** For the QA: handles thrown, fuses pulled, fuses dropped while chased, shoves landed. */
	public int thrown, pulled, shed, shoves;

	public Hauler(EntityType<? extends Hauler> type, Level level) {
		super(type, level);
		this.xpReward = 5;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 14.0)
				.add(Attributes.MOVEMENT_SPEED, 0.3)
				.add(Attributes.ATTACK_DAMAGE, 3.0)
				.add(Attributes.ATTACK_KNOCKBACK, 1.2)
				.add(Attributes.FOLLOW_RANGE, 48.0)
				.add(Attributes.STEP_HEIGHT, 1.0625);
	}

	private static SoundEvent sound(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "entity.hauler." + name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder entityData) {
		super.defineSynchedData(entityData);
		entityData.define(MODE, WORKING);
		entityData.define(CARRIED, (byte) 0);
	}

	public byte mode() {
		return this.entityData.get(MODE);
	}

	private void setMode(byte m) {
		if (mode() != m) this.entityData.set(MODE, m);
	}

	/** Fuses in its sack (synced: the renderer shows up to three poking out). */
	public int carried() {
		return this.entityData.get(CARRIED);
	}

	public @Nullable BlockPos box() {
		return box;
	}

	/** For the QA: send it after one box. */
	public void goFor(BlockPos box) {
		this.box = box;
		setMode(WORKING);
	}

	/** Puts something in its sack (what pulling a fuse does; the QA uses it to fill one). */
	public void stow(ItemStack s) {
		sack.add(s);
		syncSack();
	}

	private void syncSack() {
		this.entityData.set(CARRIED, (byte) Math.min(127, sack.size()));
	}

	// ---- behaviour ----

	@Override
	protected void customServerAiStep(ServerLevel level) {
		if (shoveCooldown > 0) shoveCooldown--;
		jingle();
		Player near = nearest(level, 20);
		byte m = mode();

		if (m == SHOVING) {
			this.getNavigation().stop();
			if (near != null) this.getLookControl().setLookAt(near, 30, 30);
			if (--windup <= 0) {
				level.broadcastEntityEvent(this, SHOVE_EVENT);
				this.playSound(SHOVE, 1.0F, 0.9F + this.random.nextFloat() * 0.2F);
				if (near != null && this.distanceTo(near) <= REACH + 0.4 && this.hasLineOfSight(near) && this.doHurtTarget(level, near)) shoves++;
				shoveCooldown = 60;
				pressed = 0;
				setMode(FLEEING);
				calm = 0;
				runFrom(level, near, 1.5);
			}
			return;
		}

		boolean spooked = near != null && (this.distanceTo(near) < 3 || this.distanceTo(near) < SPOOK && this.hasLineOfSight(near))
				|| this.getLastHurtByMob() != null && this.tickCount - this.getLastHurtByMobTimestamp() < 100;
		if (spooked && m != FLEEING) {
			setMode(FLEEING);
			m = FLEEING;
			repathIn = 0;
			this.playSound(CHITTER, 1.0F, 1.4F);
		}

		if (m == FLEEING) {
			flee(level, near);
			return;
		}
		if (m == LEAVING) {
			leave(level);
			return;
		}
		work(level);
	}

	/** Runs from the nearest player; shed a fuse when kept on its heels; shove when cornered. */
	private void flee(ServerLevel level, @Nullable Player near) {
		if (near == null || this.distanceTo(near) > 22 || !this.hasLineOfSight(near) && this.distanceTo(near) > 10) {
			if (++calm > 60) {
				calm = 0;
				pressed = 0;
				setMode(sack.size() >= FULL ? LEAVING : WORKING);
				repathIn = 0;
			}
		} else {
			calm = 0;
		}
		if (near != null && this.distanceTo(near) < HEELS) {
			if (++pressed >= PRESSED && !sack.isEmpty()) {
				pressed = 0;
				shed(level, 1);
			}
		} else if (pressed > 0) {
			pressed--;
		}
		// cornered: the player is on top of it and it isn't getting anywhere
		Vec3 here = this.position();
		if (lastPos != null && here.distanceToSqr(lastPos) < 0.0025) stuck++;
		else stuck = 0;
		lastPos = here;
		if (near != null && this.distanceTo(near) <= REACH) close++;
		else close = Math.max(0, close - 2);
		if (near != null && shoveCooldown == 0 && this.distanceTo(near) <= REACH && this.hasLineOfSight(near) && (stuck > 10 || close >= CORNERED)) {
			windup = WINDUP;
			stuck = 0;
			close = 0;
			setMode(SHOVING);
			this.getNavigation().stop();
			this.playSound(HISS, 1.0F, 0.95F + this.random.nextFloat() * 0.1F);
			return;
		}
		if (--repathIn <= 0 || this.getNavigation().isDone()) {
			runFrom(level, near, speed(1.2));
			repathIn = 15;
		}
	}

	/** Slower the fuller the sack. */
	private double speed(double base) {
		return base - 0.04 * Math.min(sack.size(), FULL);
	}

	/** Heads for the box it is after (or finds the next), then pulls it empty. */
	private void work(ServerLevel level) {
		if (box == null || !hasFuses(level, box) || busy(level, box)) {
			box = sack.size() >= FULL ? null : nextBox(level, this.blockPosition());
			if (box == null) {
				setMode(LEAVING);
				return;
			}
			repathIn = 0;
		}
		BlockPos stand = standCell(level, box);
		boolean there = stand != null && this.position().distanceToSqr(Vec3.atBottomCenterOf(stand)) < 1.6 * 1.6
				|| this.position().distanceToSqr(Vec3.atCenterOf(box)) < 2.2 * 2.2;
		if (!there) {
			setMode(WORKING);
			if (--repathIn <= 0 || this.getNavigation().isDone()) {
				BlockPos to = stand != null ? stand : box;
				this.getNavigation().moveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, speed(0.85));
				repathIn = 20;
			}
			return;
		}
		this.getNavigation().stop();
		this.getLookControl().setLookAt(Vec3.atCenterOf(box));
		faceBox(level);
		if (mode() != PULLING) {
			setMode(PULLING);
			pullIn = PULL_EVERY;
		}
		if (this.tickCount % 12 == 0) this.playSound(RUMMAGE, 0.8F, 0.9F + this.random.nextFloat() * 0.2F);
		if (--pullIn > 0) return;
		pullIn = PULL_EVERY;
		BlockState s = level.getBlockState(box);
		boolean wasOn = s.getBlock() instanceof BreakerBoxBlock && s.getValue(BreakerBoxBlock.POWERED);
		ItemStack got = pull(level, box);
		if (wasOn) thrown++;
		if (!got.isEmpty()) {
			sack.add(got);
			pulled++;
			syncSack();
		}
		if (!hasFuses(level, box)) {
			box = null;
			setMode(WORKING);
		}
	}

	/** Turns so its front is to the box, whatever way it walked up. */
	private void faceBox(ServerLevel level) {
		if (box == null) return;
		double dx = box.getX() + 0.5 - this.getX(), dz = box.getZ() + 0.5 - this.getZ();
		float yaw = (float) (Math.atan2(dz, dx) * 180 / Math.PI) - 90;
		this.setYRot(yaw);
		this.yBodyRot = yaw;
		this.yHeadRot = yaw;
	}

	/**
	 * Takes one thing out of a breaker box: if its handle is on, throws it off (the district goes dark) and takes
	 * nothing yet; else one fuse. EMPTY when there is nothing to take. (Same contract as the things lane's
	 * BreakerBoxBlock.pull; this one goes once that is on main.)
	 */
	public static ItemStack pull(ServerLevel level, BlockPos pos) {
		BlockState s = level.getBlockState(pos);
		if (!(s.getBlock() instanceof BreakerBoxBlock)) return ItemStack.EMPTY;
		if (s.getValue(BreakerBoxBlock.POWERED)) {
			BreakerBoxBlock.turn(level, pos, s, false);
			// the clunk carries further than a player's own throw: it is the tell, heard from the next district
			level.playSound(null, pos, Level1Blocks.BREAKER_OFF, SoundSource.HOSTILE, 3.0F, 0.9F);
			return ItemStack.EMPTY;
		}
		int fuses = s.getValue(BreakerBoxBlock.FUSES);
		if (fuses <= 0) return ItemStack.EMPTY;
		level.setBlock(pos, s.setValue(BreakerBoxBlock.FUSES, fuses - 1), net.minecraft.world.level.block.Block.UPDATE_ALL);
		level.playSound(null, pos, Level1Blocks.FUSE_OUT, SoundSource.BLOCKS, 1.0F, 1.0F);
		return new ItemStack(BackroomsItems.FUSE);
	}

	/** With a full sack, or nothing left near: off into the dark, away from players, and gone when far from all. */
	private void leave(ServerLevel level) {
		Player near = nearest(level, 160);
		if (near == null || this.distanceTo(near) > 56 && !Burnout.seen(near, this.blockPosition())) {
			this.discard();
			return;
		}
		if (--repathIn <= 0 || this.getNavigation().isDone()) {
			runFrom(level, near, speed(0.9));
			repathIn = 40;
		}
	}

	/** Paths to a spot 14-22 blocks away from {@code from}, dark ones first. */
	private void runFrom(ServerLevel level, @Nullable Player from, double speed) {
		Vec3 away = from == null ? Vec3.directionFromRotation(0, this.getYRot()) : this.position().subtract(from.position()).multiply(1, 0, 1);
		if (away.lengthSqr() < 0.01) away = new Vec3(1, 0, 0);
		away = away.normalize();
		BlockPos best = null;
		int bestLight = 99;
		for (int i = 0; i < 12; i++) {
			double a = Math.atan2(away.z, away.x) + (this.random.nextDouble() - 0.5) * Math.PI * 0.9;
			double r = 14 + this.random.nextDouble() * 8;
			BlockPos c = BlockPos.containing(this.getX() + Math.cos(a) * r, 0, this.getZ() + Math.sin(a) * r);
			c = new BlockPos(c.getX(), Level1Spawner.floorY(level, c.getX(), c.getZ()), c.getZ());
			if (!level.hasChunkAt(c) || !Burnout.standable(level, c)) continue;
			int light = Burnout.light(level, c);
			if (light < bestLight) {
				best = c;
				bestLight = light;
			}
		}
		if (best != null) this.getNavigation().moveTo(best.getX() + 0.5, best.getY(), best.getZ() + 0.5, speed);
	}

	/** Drops {@code n} things from the sack at its feet, with a clink. */
	private void shed(ServerLevel level, int n) {
		for (int i = 0; i < n && !sack.isEmpty(); i++) {
			ItemStack s = sack.remove(sack.size() - 1);
			ItemEntity item = new ItemEntity(level, this.getX(), this.getY() + 0.8, this.getZ(), s);
			item.setDeltaMovement((this.random.nextDouble() - 0.5) * 0.15, 0.2, (this.random.nextDouble() - 0.5) * 0.15);
			item.setDefaultPickUpDelay();
			level.addFreshEntity(item);
			shed++;
		}
		syncSack();
		this.playSound(JINGLE, 1.2F, 1.1F);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		// every hit that lands knocks a fuse out of the sack (dying spills the rest, in dropCustomDeathLoot)
		if (hurt && this.isAlive() && source.getEntity() instanceof Player) shed(level, 1);
		return hurt;
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
		super.dropCustomDeathLoot(level, source, killedByPlayer);
		for (ItemStack s : sack) this.spawnAtLocation(level, s);
		sack.clear();
		syncSack();
	}

	/** Its shove is a blunt two-handed push to the chest. */
	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		return Damage.aimed(() -> super.doHurtTarget(level, target), Damage.Kind.BLUNT, BodyPart.TORSO);
	}

	/** Fuses clink in the sack as it moves: the louder the fuller. */
	private void jingle() {
		if (jingleIn > 0) jingleIn--;
		Vec3 v = this.getDeltaMovement();
		if (jingleIn == 0 && !sack.isEmpty() && v.x * v.x + v.z * v.z > 0.003) {
			this.playSound(JINGLE, 0.35F + 0.12F * Math.min(sack.size(), FULL), 0.9F + this.random.nextFloat() * 0.25F);
			jingleIn = 7 + this.random.nextInt(5);
		}
	}

	private @Nullable Player nearest(ServerLevel level, double range) {
		Player best = null;
		double bestD = range * range;
		for (ServerPlayer p : level.players()) {
			if (!p.isAlive() || p.isSpectator() || p.isCreative()) continue;
			double d = p.distanceToSqr(this);
			if (d < bestD) {
				best = p;
				bestD = d;
			}
		}
		return best;
	}

	// ---- boxes ----

	/** The breaker box of district (dx, dz), as a position, or null for a landing's or a lift's (it leaves those be). */
	public static @Nullable BlockPos boxOf(ServerLevel level, int dx, int dz) {
		Level1Layout l = Level1.layout(level);
		if (l.landing(dx, dz) || l.lift(dx, dz)) return null;
		int[] b = Level1.props(level.getSeed()).breaker(dx, dz);
		// the box hangs a block over the floor of its column; look round that height in case floors move
		int y0 = Level1Spawner.floorY(level, b[0], b[2]);
		for (int y = y0; y <= y0 + 2; y++) {
			BlockPos p = new BlockPos(b[0], y, b[2]);
			if (level.isLoaded(p) && level.getBlockState(p).getBlock() instanceof BreakerBoxBlock) return p;
		}
		return new BlockPos(b[0], b[1], b[2]);
	}

	static boolean hasFuses(ServerLevel level, BlockPos pos) {
		if (!level.isLoaded(pos)) return false;
		BlockState s = level.getBlockState(pos);
		return s.getBlock() instanceof BreakerBoxBlock && (s.getValue(BreakerBoxBlock.FUSES) > 0 || s.getValue(BreakerBoxBlock.POWERED));
	}

	/** A player near the box: it waits for another time. */
	static boolean busy(ServerLevel level, BlockPos box) {
		for (ServerPlayer p : level.players()) {
			if (!p.isSpectator() && !p.isCreative() && p.distanceToSqr(Vec3.atCenterOf(box)) < BUSY * BUSY) return true;
		}
		return false;
	}

	/** The nearest box within {@link #SEARCH} blocks with fuses in it and nobody near it. */
	private static @Nullable BlockPos nextBox(ServerLevel level, BlockPos from) {
		int dx0 = Level1Layout.district(from.getX()), dz0 = Level1Layout.district(from.getZ());
		int r = SEARCH / Level1Layout.DISTRICT + 1;
		BlockPos best = null;
		double bestD = SEARCH * SEARCH;
		for (int dx = dx0 - r; dx <= dx0 + r; dx++) {
			for (int dz = dz0 - r; dz <= dz0 + r; dz++) {
				BlockPos b = boxOf(level, dx, dz);
				if (b == null) continue;
				double d = b.distSqr(from);
				if (d < bestD && hasFuses(level, b) && !busy(level, b)) {
					best = b;
					bestD = d;
				}
			}
		}
		return best;
	}

	/** The floor cell in front of a box (the box hangs a block up its pillar), or null if it is blocked. */
	public static @Nullable BlockPos standCell(ServerLevel level, BlockPos box) {
		BlockState s = level.getBlockState(box);
		if (!(s.getBlock() instanceof BreakerBoxBlock)) return null;
		Direction f = BreakerBoxBlock.facing(s);
		for (int out = 1; out <= 2; out++) {
			BlockPos c = box.relative(f, out);
			c = new BlockPos(c.getX(), Level1Spawner.floorY(level, c.getX(), c.getZ()), c.getZ());
			if (Burnout.standable(level, c)) return c;
		}
		return null;
	}

	// ---- natural spawning ----

	/** A try a minute per player in Level 1 at 1 in {@link #CHANCE}, while no Hauler is within 128 blocks of them. */
	public static final int PERIOD = 1200, CHANCE = 20;

	/**
	 * Places one at a box 24-96 blocks from the player that has fuses in it, out of their sight and away from anyone
	 * (never the landing's or a lift's); null if there is none.
	 */
	public static @Nullable Hauler spawnFor(ServerLevel level, ServerPlayer player, RandomSource random) {
		if (player.isCreative() || player.isSpectator() || level.dimension() != Level1.LEVEL) return null;
		int pdx = Level1Layout.district(player.getBlockX()), pdz = Level1Layout.district(player.getBlockZ());
		List<BlockPos> boxes = new ArrayList<>();
		for (int dx = pdx - 2; dx <= pdx + 2; dx++) {
			for (int dz = pdz - 2; dz <= pdz + 2; dz++) {
				BlockPos b = boxOf(level, dx, dz);
				if (b == null || !hasFuses(level, b) || busy(level, b)) continue;
				double d = Math.sqrt(b.distSqr(player.blockPosition()));
				if (d < 24 || d > 96) continue;
				boolean seen = false;
				for (ServerPlayer p : level.players()) if (Burnout.seen(p, b)) seen = true;
				if (!seen) boxes.add(b);
			}
		}
		if (boxes.isEmpty()) return null;
		BlockPos b = boxes.get(random.nextInt(boxes.size()));
		BlockPos at = standCell(level, b);
		if (at == null) return null;
		Hauler h = BackroomsEntities.HAULER.create(level, EntitySpawnReason.NATURAL);
		if (h == null) return null;
		h.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		if (!level.noCollision(h)) return null;
		h.box = b;
		h.finalizeSpawn(level, level.getCurrentDifficultyAt(at), EntitySpawnReason.NATURAL, null);
		level.addFreshEntity(h);
		return h;
	}

	static void registerSpawns() {
		Level1Spawner.register(RULE);
	}

	public static final Level1Spawner.Rule RULE = new Level1Spawner.Rule() {
		@Override
		public EntityType<?> type() {
			return BackroomsEntities.HAULER;
		}

		@Override
		public int cap() {
			return 1;
		}

		@Override
		public int period() {
			return PERIOD;
		}

		@Override
		public boolean trySpawn(ServerLevel level, ServerPlayer player, RandomSource random) {
			if (random.nextInt(CHANCE) != 0) return false;
			if (!level.getEntities(BackroomsEntities.HAULER, player.getBoundingBox().inflate(128), e -> true).isEmpty()) return false;
			return spawnFor(level, player, random) != null;
		}
	};

	// ---- sounds ----

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return mode() == WORKING || mode() == LEAVING ? CHITTER : null;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 140;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return DEATH;
	}

	@Override
	protected void playStepSound(BlockPos pos, BlockState blockState) {
		this.playSound(net.minecraft.sounds.SoundEvents.HUSK_STEP, 0.15F, 1.4F);
	}

	// ---- saving ----

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.store("Sack", ItemStack.CODEC.listOf(), List.copyOf(sack));
		if (box != null) output.store("Box", BlockPos.CODEC, box);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		sack.clear();
		input.read("Sack", ItemStack.CODEC.listOf()).ifPresent(sack::addAll);
		box = input.read("Box", BlockPos.CODEC).orElse(null);
		syncSack();
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	// ---- client animation ----

	@Override
	public void handleEntityEvent(byte id) {
		if (id == SHOVE_EVENT) {
			if (!this.shoveAnimationState.isStarted()) this.shoveAnimationState.start(this.tickCount);
		} else {
			super.handleEntityEvent(id);
		}
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			byte m = mode();
			this.pullAnimationState.animateWhen(m == PULLING, this.tickCount);
			this.idleAnimationState.animateWhen(!this.walkAnimation.isMoving() && m != PULLING && !this.shoveAnimationState.isStarted(), this.tickCount);
			if (this.shoveAnimationState.isStarted() && this.shoveAnimationState.getTimeInMillis(this.tickCount) > 1000) this.shoveAnimationState.stop();
		}
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		// the shove's rear-back starts with the hiss; the throw follows on SHOVE_EVENT within the same animation
		if (MODE.equals(accessor) && mode() == SHOVING && this.level().isClientSide()) this.shoveAnimationState.start(this.tickCount);
		super.onSyncedDataUpdated(accessor);
	}
}
