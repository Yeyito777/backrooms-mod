package com.yeyito.backrooms.entity;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Damage;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.world.Level2;
import com.yeyito.backrooms.world.Level2Layout;
import com.yeyito.backrooms.world.Level2Pressure;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Level 2's epic creature (design/creatures/bellows/): a great pleated sack of hide grown into the end of a long dead-end
 * tunnel, a cartilage snout at chest height pointing down the run. It doesn't move. You hear it first: a slow, huge,
 * leathery breath that carries a long way down the tunnels ({@link #BREATH_EVERY}).
 *
 * <p>A player in its line (down the straight run from its mouth, within {@link #reach} and in clear view of it) gets
 * the draw: {@link #DRAW} ticks of a rising inhale while the air of the tunnel streams into it, pulling at them
 * ({@link #PULL}). Then it holds ({@link #HOLD}) and blasts: a front of scalding steam runs the length of the tunnel
 * ({@link #FRONT} blocks a tick) and burns and throws whoever it meets, worse the nearer they are
 * ({@link #scaldFor}); never deadly from full health, deadly if you keep standing in it. After a blast it hangs
 * slack for {@link #SPENT} ticks. Out of its line (a side tunnel, round a corner) you are safe.
 *
 * <p>The ways past it: stay out of line; or stop its mouth with a pipe patch (any time but mid-blast), and it chokes
 * and dies ({@link #CHOKE}); or wear it down with blows between its breaths (struck while at rest, it wakes and draws).
 * Killed, it drops its air bladder (loot_table/entities/bellows). It goes away by itself once no one has been near it
 * for a while ({@link #ALONE}).
 */
public class Bellows extends Monster {
	public static final byte RESTING = 0, DRAWING = 1, HOLDING = 2, BLASTING = 3, SPENT_MODE = 4, CHOKING = 5;
	private static final EntityDataAccessor<Byte> MODE = SynchedEntityData.defineId(Bellows.class, EntityDataSerializers.BYTE);

	/** Ticks between its slow breaths at rest (heard {@code 16 * volume} blocks off: about 56). */
	public static final int BREATH_EVERY = 130;
	/** Ticks a player must be in its line before it draws (a breath's beat to notice the snout turned on you). */
	public static final int NOTICE = 8;
	/** The draw, the held breath, the slack after the blast, the choke. */
	public static final int DRAW = 60, HOLD = 14, SPENT = 170, CHOKE = 40;
	/** Blocks the blast's front runs per tick. */
	public static final double FRONT = 1.4;
	/** The longest run it can blast down, and the shortest straight run it will sit at the end of. */
	public static final int MAX_REACH = 40, MIN_RUN = 22;
	/** Pull per tick on a player in line during the draw (blocks/tick of velocity; walking out still wins). */
	public static final double PULL = 0.03;
	/** Ticks with no survival player within 64 blocks before it goes. */
	public static final int ALONE = 2400;
	/** Half-width of the line its blast fills (the tunnel is 3 wide). */
	static final double LANE = 1.75;

	public static final SoundEvent BREATH = sound("breath");
	public static final SoundEvent DRAW_SOUND = sound("draw");
	public static final SoundEvent BLAST = sound("blast");
	public static final SoundEvent SLACK = sound("slack");
	public static final SoundEvent CHOKE_SOUND = sound("choke");
	public static final SoundEvent HURT = sound("hurt");
	public static final SoundEvent DEATH = sound("death");
	public static final SoundEvent BLADDER = sound("bladder");

	public final AnimationState idleAnimationState = new AnimationState();
	public final AnimationState drawAnimationState = new AnimationState();
	public final AnimationState blastAnimationState = new AnimationState();
	public final AnimationState chokeAnimationState = new AnimationState();
	public final AnimationState deathAnimationState = new AnimationState();

	/** The way its mouth points (Level2Layout STEP index: 0 W, 1 N, 2 E, 3 S), and how far its blast runs. */
	private int facing = 3, reach = MAX_REACH;
	private boolean placed;
	private int timer, breathIn = 20, noticed, alone;
	private double front;
	private final Set<UUID> burned = new HashSet<>();
	private @Nullable UUID chokedBy;
	/** For the tests and the QA: blasts let off, players burned, draws begun. */
	public int blasts, hits, draws;

	private static final int[][] STEP = {{-1, 0}, {0, -1}, {1, 0}, {0, 1}};

	public Bellows(EntityType<? extends Bellows> type, Level level) {
		super(type, level);
		this.xpReward = 30;
		this.noPhysics = true;
		this.setNoGravity(true);
		this.setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 60.0)
				.add(Attributes.ARMOR, 2.0)
				.add(Attributes.MOVEMENT_SPEED, 0.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.add(Attributes.FOLLOW_RANGE, 48.0);
	}

	private static SoundEvent sound(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "entity.bellows." + name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder entityData) {
		super.defineSynchedData(entityData);
		entityData.define(MODE, RESTING);
	}

	public byte mode() {
		return this.entityData.get(MODE);
	}

	private void setMode(byte m) {
		if (mode() != m) this.entityData.set(MODE, m);
		timer = 0;
	}

	public int facing() {
		return facing;
	}

	public int reach() {
		return reach;
	}

	/** Seats it at the end of a run: mouth along {@code facing}, its blast good for {@code reach} blocks. */
	public void seat(int facing, int reach) {
		this.facing = facing;
		this.reach = reach;
		this.placed = true;
		float yaw = yawOf(facing);
		this.setYRot(yaw);
		this.yRotO = yaw;
		this.yBodyRot = this.yBodyRotO = yaw;
		this.yHeadRot = this.yHeadRotO = yaw;
	}

	static float yawOf(int facing) {
		return (float) (Mth.atan2(STEP[facing][1], STEP[facing][0]) * Mth.RAD_TO_DEG) - 90.0F;
	}

	private Vec3 dir() {
		return new Vec3(STEP[facing][0], 0, STEP[facing][1]);
	}

	/** Its mouth: the snout's tip, at chest height. */
	public Vec3 mouth() {
		return this.position().add(dir().scale(0.9)).add(0, 1.15, 0);
	}

	// ---- being a fixture ----

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public void push(Entity entity) {}

	@Override
	public boolean canBeCollidedWith(@Nullable Entity entity) {
		return this.isAlive();
	}

	@Override
	public void move(MoverType type, Vec3 movement) {}

	@Override
	public void knockback(double power, double xd, double zd, @Nullable DamageSource source, float damage, boolean comesFromEffect) {}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public void checkDespawn() {}

	@Override
	public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData groupData) {
		SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, groupData);
		// From an egg or /summon: look down the longest way out of where it was put.
		if (!placed) {
			int best = facing, bestRun = -1;
			for (int f = 0; f < 4; f++) {
				int run = run(level.getLevel(), this.blockPosition(), f);
				if (run > bestRun) {
					bestRun = run;
					best = f;
				}
			}
			seat(best, Math.max(4, Math.min(MAX_REACH, bestRun)));
		}
		return data;
	}

	/** Open blocks straight out from {@code at} along {@code facing} at chest height, up to {@link #MAX_REACH}. */
	static int run(Level level, BlockPos at, int facing) {
		int n = 0;
		for (int k = 1; k <= MAX_REACH + 2; k++) {
			BlockPos p = at.offset(STEP[facing][0] * k, 1, STEP[facing][1] * k);
			if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) break;
			n = k;
		}
		return n;
	}

	// ---- the breath ----

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		seat(facing, reach);
		timer++;
		byte m = mode();
		if (m != CHOKING && lonely(level)) return;
		switch (m) {
			case RESTING -> rest(level);
			case DRAWING -> draw(level);
			case HOLDING -> {
				if (timer >= HOLD) {
					setMode(BLASTING);
					front = 0.5;
					burned.clear();
					blasts++;
					level.playSound(null, BlockPos.containing(mouth()), BLAST, SoundSource.HOSTILE, 5.0F, 0.95F + this.random.nextFloat() * 0.1F);
				}
			}
			case BLASTING -> blast(level);
			case SPENT_MODE -> {
				if (timer % 40 == 20) level.sendParticles(ParticleTypes.WHITE_SMOKE, mouth().x, mouth().y, mouth().z, 2, 0.1, 0.1, 0.1, 0.005);
				if (timer >= SPENT) setMode(RESTING);
			}
			case CHOKING -> {
				if (timer % 6 == 0) level.sendParticles(ParticleTypes.SMOKE, mouth().x, mouth().y, mouth().z, 1, 0.15, 0.15, 0.15, 0.01);
				if (timer >= CHOKE) {
					Player by = chokedBy == null ? null : level.getPlayerByUUID(chokedBy);
					DamageSource src = by != null ? level.damageSources().playerAttack(by) : level.damageSources().generic();
					this.hurtServer(level, src, this.getMaxHealth() * 10);
				}
			}
			default -> {}
		}
	}

	/** Gone once no one has been within 64 blocks for {@link #ALONE} ticks. */
	private boolean lonely(ServerLevel level) {
		boolean near = false;
		for (ServerPlayer p : level.players()) if (!p.isSpectator() && !p.isCreative() && p.distanceToSqr(this) < 64 * 64) near = true;
		alone = near ? 0 : alone + 1;
		if (alone > ALONE) {
			this.discard();
			return true;
		}
		return false;
	}

	private void rest(ServerLevel level) {
		if (--breathIn <= 0) {
			breathIn = BREATH_EVERY + this.random.nextInt(30);
			level.playSound(null, this.blockPosition(), BREATH, SoundSource.HOSTILE, 3.5F, 0.9F + this.random.nextFloat() * 0.15F);
			Vec3 m = mouth(), d = dir();
			level.sendParticles(ParticleTypes.WHITE_SMOKE, m.x, m.y, m.z, 0, d.x, 0.02, d.z, 0.06);
		}
		if (inLine(level).isEmpty()) {
			noticed = 0;
			return;
		}
		if (++noticed >= NOTICE) startDraw(level);
	}

	private void startDraw(ServerLevel level) {
		setMode(DRAWING);
		noticed = 0;
		draws++;
		level.playSound(null, BlockPos.containing(mouth()), DRAW_SOUND, SoundSource.HOSTILE, 4.0F, 1.0F);
	}

	private void draw(ServerLevel level) {
		Vec3 d = dir();
		// the tunnel's air streaming into it: dust drawn along the run toward the mouth
		RandomSource r = this.random;
		for (int i = 0; i < 3; i++) {
			double along = 2 + r.nextDouble() * (reach - 2), side = (r.nextDouble() - 0.5) * 2.6, up = 0.3 + r.nextDouble() * 2.3;
			Vec3 at = this.position().add(d.scale(along)).add(new Vec3(-d.z, 0, d.x).scale(side)).add(0, up, 0);
			level.sendParticles(i == 0 ? ParticleTypes.WHITE_ASH : ParticleTypes.SMOKE, at.x, at.y, at.z, 0, -d.x, 0, -d.z, 0.25 + 0.2 * timer / DRAW);
		}
		for (ServerPlayer p : inLine(level)) {
			p.push(-d.x * PULL, 0, -d.z * PULL);
			p.needsSync = true;
		}
		if (timer >= DRAW) setMode(HOLDING);
	}

	private void blast(ServerLevel level) {
		Vec3 d = dir(), side = new Vec3(-d.z, 0, d.x);
		double was = front;
		front = Math.min(reach + 0.5, front + FRONT);
		RandomSource r = this.random;
		// the jet from the mouth, and the wall of steam at the front
		Vec3 m = mouth();
		level.sendParticles(ParticleTypes.CLOUD, m.x, m.y, m.z, 0, d.x, 0, d.z, 0.9);
		for (int i = 0; i < 8; i++) {
			double along = was + r.nextDouble() * (front - was);
			Vec3 at = this.position().add(d.scale(along)).add(side.scale((r.nextDouble() - 0.5) * 2.6)).add(0, 0.2 + r.nextDouble() * 2.5, 0);
			level.sendParticles(i % 3 == 0 ? ParticleTypes.WHITE_SMOKE : ParticleTypes.CLOUD, at.x, at.y, at.z, 0, d.x, (r.nextDouble() - 0.5) * 0.2, d.z, 0.35 + r.nextDouble() * 0.3);
		}
		for (ServerPlayer p : inLine(level)) {
			double along = p.position().subtract(this.position()).dot(d);
			if (along > front || !burned.add(p.getUUID())) continue;
			hit(level, p, along);
		}
		if (front >= reach + 0.5) {
			setMode(SPENT_MODE);
			level.playSound(null, this.blockPosition(), SLACK, SoundSource.HOSTILE, 2.0F, 0.9F + this.random.nextFloat() * 0.1F);
		}
	}

	/**
	 * The blast meeting a player {@code along} blocks down the run: the steam burns them ({@link #scaldFor}); near it
	 * ({@link #SLAM} blocks) the air itself hits like a blow too, on the head or chest ({@link #slamFor}); and it throws
	 * them down the tunnel.
	 */
	public void hit(ServerLevel level, ServerPlayer p, double along) {
		Vec3 d = dir();
		// the blow first: the steam after it gets past the hurt cooldown (backrooms:scalded is in minecraft:bypasses_cooldown)
		float slam = slamFor(along);
		if (slam > 0) Damage.aimed(() -> p.hurtServer(level, level.damageSources().mobAttack(this), slam), Damage.Kind.BLUNT, BodyPart.HEAD, BodyPart.TORSO);
		scald(level, p, scaldFor(along, reach));
		double shove = 0.35 + 0.9 * Math.max(0, 1 - along / reach);
		p.push(d.x * shove, 0.12, d.z * shove);
		p.needsSync = true;
		hits++;
	}

	/** Blocks from its mouth within which the blast also hits like a blow. */
	public static final double SLAM = 10;

	/** The blow of the air near its mouth: 4 at 2 blocks, nothing from {@link #SLAM} on. */
	public static float slamFor(double along) {
		return along >= SLAM ? 0 : (float) (4.5 * (1 - Math.max(0, along - 1.5) / (SLAM - 1.5)));
	}

	/** Damage of the blast at {@code along} blocks from it: 9 at its mouth down to 1.5 at the end of its reach. */
	public static float scaldFor(double along, int reach) {
		double t = Mth.clamp(1 - (along - 1.5) / Math.max(1, reach - 1.5), 0, 1);
		return (float) (1.5 + 7.5 * Math.pow(t, 1.3));
	}

	/** Steam on the head, chest or an arm, as a burn: Level2Pressure.scald (the steam mask and heat suit take some or all of it). */
	public static void scald(ServerLevel level, ServerPlayer p, float dmg) {
		Level2Pressure.scald(level, p, Level2Pressure.steam(level), dmg);
	}

	/** Survival players in its line: down the run from its mouth, within reach, in the lane, with a clear view of its mouth. */
	public List<ServerPlayer> inLine(ServerLevel level) {
		List<ServerPlayer> out = new ArrayList<>();
		Vec3 d = dir(), o = this.position(), m = mouth();
		for (ServerPlayer p : level.players()) {
			if (!p.isAlive() || p.isSpectator() || p.isCreative()) continue;
			Vec3 rel = p.position().subtract(o);
			double along = rel.dot(d), across = Math.abs(rel.x * d.z - rel.z * d.x);
			if (along < 0.5 || along > reach + 0.5 || across > LANE || Math.abs(rel.y) > 2.5) continue;
			Vec3 to = new Vec3(p.getX(), p.getY() + p.getBbHeight() * 0.6, p.getZ());
			if (along > 1.6 && level.clip(new ClipContext(m, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS) continue;
			out.add(p);
		}
		return out;
	}

	// ---- stopping it ----

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!stack.is(BackroomsItems.PIPE_PATCH)) return super.mobInteract(player, hand);
		byte m = mode();
		if (m == BLASTING || m == CHOKING || !this.isAlive()) return InteractionResult.FAIL;
		if (this.level() instanceof ServerLevel level) {
			chokedBy = player.getUUID();
			setMode(CHOKING);
			stack.consume(1, player);
			level.playSound(null, BlockPos.containing(mouth()), CHOKE_SOUND, SoundSource.HOSTILE, 2.5F, 1.0F);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		// struck at rest, it wakes and draws on whoever is in front of it
		if (hurt && this.isAlive() && mode() == RESTING && source.getEntity() instanceof Player && !inLine(level).isEmpty()) startDraw(level);
		return hurt;
	}

	@Override
	protected void tickDeath() {
		// long enough for the death animation (1.6 s): the breath going out of it
		this.deathTime++;
		if (this.deathTime >= 34 && !this.level().isClientSide() && !this.isRemoved()) {
			this.level().broadcastEntityEvent(this, (byte) 60);
			this.remove(RemovalReason.KILLED);
		}
	}

	// ---- natural spawning ----

	/** A try a minute per player in Level 2 at 1 in {@link #CHANCE}; see {@link #RULE}. */
	public static final int PERIOD = 1200, CHANCE = 52;

	static void registerSpawns() {
		Level2Spawner.register(RULE);
	}

	/** At most one within 160 blocks; not in the player's first 5 minutes down. */
	public static final Level2Spawner.Rule RULE = new Level2Spawner.Rule() {
		@Override
		public EntityType<?> type() {
			return BackroomsEntities.BELLOWS;
		}

		@Override
		public int cap() {
			return 1;
		}

		@Override
		public int radius() {
			return 160;
		}

		@Override
		public int period() {
			return PERIOD;
		}

		@Override
		public int grace() {
			return 6000;
		}

		@Override
		public boolean trySpawn(ServerLevel level, ServerPlayer player, RandomSource random) {
			return random.nextInt(CHANCE) == 0 && spawnFor(level, player, random) != null;
		}
	};

	/** A dead end it could sit in: the node, the way its mouth points, and how far its blast would run. */
	public record Seat(int x, int z, int facing, int reach) {}

	/**
	 * Dead ends near (I, J) within {@code nodes} grid steps: plain nodes with one way out whose tunnel runs straight at
	 * least {@link #MIN_RUN} blocks (to a wall or a crawlspace), dry, full height, with no line overhead.
	 */
	public static List<Seat> seats(ServerLevel level, Level2Layout lay, int x, int z, int nodes) {
		List<Seat> out = new ArrayList<>();
		com.yeyito.backrooms.world.Level2Landmarks marks = com.yeyito.backrooms.world.Level2Landmarks.of(lay);
		int I0 = Math.floorDiv(x, Level2Layout.GRID), J0 = Math.floorDiv(z, Level2Layout.GRID);
		for (int I = I0 - nodes; I <= I0 + nodes; I++) {
			for (int J = J0 - nodes; J <= J0 + nodes; J++) {
				if (!lay.nodeOpen(I, J)) continue;
				int cx = I * Level2Layout.GRID + 4, cz = J * Level2Layout.GRID + 4;
				if (lay.kindAt(cx, cz) != Level2Layout.K_PLAIN || marks.covers(cx, cz)) continue;   // not a landmark's end
				int ways = 0, way = -1;
				for (int f = 0; f < 4; f++) {
					if (edge(lay, I, J, f)) {
						ways++;
						way = f;
					}
				}
				if (ways != 1) continue;
				// a plain 3 x 3 end: walls round the three other sides, no pipe overhead
				boolean ok = true;
				for (int dx = -2; dx <= 2 && ok; dx++) {
					for (int dz = -2; dz <= 2 && ok; dz++) {
						boolean rim = Math.abs(dx) == 2 || Math.abs(dz) == 2;
						boolean mouthSide = dx == STEP[way][0] * 2 && Math.abs(dz) <= 1 || dz == STEP[way][1] * 2 && Math.abs(dx) <= 1;
						if (rim && !mouthSide && lay.open(cx + dx, cz + dz)) ok = false;
						if (!rim && !roomy(lay, cx + dx, cz + dz)) ok = false;
					}
				}
				if (!ok) continue;
				int run = 0;
				for (int k = 1; k <= MAX_REACH; k++) {
					int rx = cx + STEP[way][0] * k, rz = cz + STEP[way][1] * k;
					if (!lay.open(rx, rz) || lay.crawl(rx, rz)) break;
					run = k;
				}
				if (run < MIN_RUN) continue;
				out.add(new Seat(cx, cz, way, run));
			}
		}
		return out;
	}

	/** A column of the end it fills: open, plain floor, dry, full height (no crawlspace), no line overhead. */
	private static boolean roomy(Level2Layout lay, int x, int z) {
		return lay.open(x, z) && lay.pipe(x, z) == null && !lay.crawl(x, z) && lay.floorY(x, z) == Level2Layout.FLOOR_Y
				&& lay.waterTop(x, z) == Level2Layout.DRY && lay.ceilingY(x, z) >= Level2Layout.CEILING_Y;
	}

	private static boolean edge(Level2Layout lay, int I, int J, int f) {
		return switch (f) {
			case 0 -> lay.nodeOpen(I - 1, J) && lay.eastEdge(I - 1, J);
			case 1 -> lay.nodeOpen(I, J - 1) && lay.southEdge(I, J - 1);
			case 2 -> lay.nodeOpen(I + 1, J) && lay.eastEdge(I, J);
			default -> lay.nodeOpen(I, J + 1) && lay.southEdge(I, J);
		};
	}

	/**
	 * Seats one in a dead end 24-80 blocks from the player that nobody can see and whose run the player isn't standing
	 * in. Null when there's no such end near.
	 */
	public static @Nullable Bellows spawnFor(ServerLevel level, ServerPlayer player, RandomSource random) {
		if (player.isCreative() || player.isSpectator() || level.dimension() != Level2.LEVEL) return null;
		Level2Layout lay = Level2Pressure.layout(level);
		if (lay == null) return null;
		if (!level.getEntities(BackroomsEntities.BELLOWS, player.getBoundingBox().inflate(160), e -> true).isEmpty()) return null;
		List<Seat> ok = new ArrayList<>();
		for (Seat s : seats(level, lay, player.getBlockX(), player.getBlockZ(), 10)) {
			double d = Math.hypot(s.x() + 0.5 - player.getX(), s.z() + 0.5 - player.getZ());
			BlockPos at = new BlockPos(s.x(), Level2Spawner.floorY(level, s.x(), s.z()), s.z());
			if (d < 24 || d > 80 || !level.isLoaded(at)) continue;
			boolean seen = false;
			for (ServerPlayer p : level.players()) if (covers(s, p.position())) seen = true;
			for (ServerPlayer p : level.players()) if (Burnout.seen(p, at) || Burnout.seen(p, at.above())) seen = true;
			if (!seen) ok.add(s);
		}
		if (ok.isEmpty()) return null;
		// in a random order, the first end with room: it grows over the low things left in an end (a crate, a bench: there
		// again when it dies), not over anything standing taller than half its height
		java.util.Collections.shuffle(ok, new java.util.Random(random.nextLong()));
		for (Seat s : ok) {
			Bellows b = place(level, s);
			if (b == null) continue;
			boolean room = true;
			for (net.minecraft.world.phys.shapes.VoxelShape v : level.getBlockCollisions(b, b.getBoundingBox().deflate(0.05)))
				if (v.bounds().maxY > b.getY() + 1.5) room = false;
			if (room) return b;
			b.discard();
		}
		return null;
	}

	/** Whether {@code pos} is down a seat's run, within its reach (spawning there would put it on someone's back). */
	static boolean covers(Seat s, Vec3 pos) {
		double rx = pos.x - (s.x() + 0.5), rz = pos.z - (s.z() + 0.5);
		double along = rx * STEP[s.facing()][0] + rz * STEP[s.facing()][1], across = Math.abs(rx * STEP[s.facing()][1] - rz * STEP[s.facing()][0]);
		return along > -2 && along < s.reach() + 2 && across < LANE + 1;
	}

	/** Puts one in a seat (natural spawning and the tests). */
	public static @Nullable Bellows place(ServerLevel level, Seat s) {
		Bellows b = BackroomsEntities.BELLOWS.create(level, EntitySpawnReason.NATURAL);
		if (b == null) return null;
		b.setPos(s.x() + 0.5, Level2Spawner.floorY(level, s.x(), s.z()), s.z() + 0.5);
		b.seat(s.facing(), Math.min(MAX_REACH, s.reach()));
		b.finalizeSpawn(level, level.getCurrentDifficultyAt(b.blockPosition()), EntitySpawnReason.NATURAL, null);
		level.addFreshEntity(b);
		return b;
	}

	// ---- sounds ----

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return null;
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
	protected float getSoundVolume() {
		return 2.0F;
	}

	// ---- saving ----

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("Placed", placed);
		output.putInt("Facing", facing);
		output.putInt("Reach", reach);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		placed = input.getBooleanOr("Placed", false);
		facing = Mth.clamp(input.getIntOr("Facing", 3), 0, 3);
		reach = Mth.clamp(input.getIntOr("Reach", MAX_REACH), 4, MAX_REACH);
	}

	// ---- client animation ----

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			byte m = mode();
			boolean dead = !this.isAlive();
			this.deathAnimationState.animateWhen(dead, this.tickCount);
			this.idleAnimationState.animateWhen(!dead && (m == RESTING || m == SPENT_MODE), this.tickCount);
			this.drawAnimationState.animateWhen(!dead && (m == DRAWING || m == HOLDING), this.tickCount);
			this.blastAnimationState.animateWhen(!dead && m == BLASTING, this.tickCount);
			this.chokeAnimationState.animateWhen(!dead && m == CHOKING, this.tickCount);
		}
	}
}
