package com.yeyito.backrooms.sleep;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.health.Body;
import com.yeyito.backrooms.health.Health;
import com.yeyito.backrooms.player.Vitals;
import java.util.List;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerTickRateManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import org.jspecify.annotations.Nullable;

/**
 * Fatigue and sleep, as in Casualties: Unknown (design/health/SLEEP.md). Fatigue builds while awake (faster
 * sprinting, swimming, sedated or crashing from adrenaline); at 1 you drop where you stand. Sleeping is chosen from
 * the Health tab (or a bed), lasts until rested at that quality (1-10 hours, 1000 ticks each) and, while everyone on
 * the server sleeps, the game runs flat out so it takes seconds. Damage, a hostile mob close by, nightmares, cold
 * or drowning jolt you awake.
 */
public final class Sleep {
	public static final AttachmentType<Rest> REST = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "rest"), b -> b
			.initializer(Rest::new).persistent(Rest.CODEC).syncWith(Rest.STREAM, AttachmentSyncPredicate.targetOnly()));

	public static final int HOUR = 1000;
	/** Fatigue per awake tick: exhausted after 40 minutes of plain walking about. */
	public static final float AWAKE = 1f / 48000;
	/** Below this you are not tired enough to sleep. */
	public static final float TIRED_ENOUGH = 0.12f;

	/** Client asks to sleep: where it stands, or in the bed at {@code bed}. */
	public record Start(Optional<BlockPos> bed) implements CustomPacketPayload {
		public static final Type<Start> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "sleep"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Start> CODEC = StreamCodec.composite(
				ByteBufCodecs.optional(BlockPos.STREAM_CODEC), Start::bed, Start::new);

		@Override
		public Type<Start> type() {
			return TYPE;
		}
	}

	/** Client gets up before the sleep is over. */
	public record GetUp() implements CustomPacketPayload {
		public static final Type<GetUp> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "get_up"));
		public static final StreamCodec<RegistryFriendlyByteBuf, GetUp> CODEC = StreamCodec.unit(new GetUp());

		@Override
		public Type<GetUp> type() {
			return TYPE;
		}
	}

	/** Client hook: a bed was used; open the sleep preview for it. */
	public static Consumer<BlockPos> openBed = pos -> {};
	/** True while this class has the server sprinting (the sprint report stays out of chat). */
	public static boolean sprinting;

	private static final class State {
		@Nullable BlockPos bed;
		int synced = -1;
		float syncedFatigue = -1;
	}
	private static final WeakHashMap<ServerPlayer, State> STATE = new WeakHashMap<>();

	private Sleep() {}

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(Start.TYPE, Start.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(GetUp.TYPE, GetUp.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Start.TYPE, (s, ctx) -> start(ctx.player(), s.bed().orElse(null), false));
		ServerPlayNetworking.registerGlobalReceiver(GetUp.TYPE, (s, ctx) -> {
			if (rest(ctx.player()).asleep) wake(ctx.player(), false);
		});
		ServerTickEvents.END_SERVER_TICK.register(Sleep::serverTick);
		ServerLivingEntityEvents.AFTER_DAMAGE.register((e, source, base, taken, blocked) -> {
			if (e instanceof ServerPlayer p && rest(p).asleep && taken > 0) wake(p, true);
		});
		// beds: our sleep, not vanilla's (no spawn point, no night skip; the hours pass by sleeping them)
		UseBlockCallback.EVENT.register((p, level, hand, hit) -> {
			var used = level.getBlockState(hit.getBlockPos());
			if (!(used.getBlock() instanceof AbstractBedBlock || used.is(com.yeyito.backrooms.block.level0.Level0Workshop.BEDROLL)) || p.isShiftKeyDown() || !Health.active(p)) return InteractionResult.PASS;
			if (level.isClientSide()) openBed.accept(hit.getBlockPos());
			return InteractionResult.SUCCESS;
		});
	}

	public static Rest rest(Player p) {
		return p.getAttachedOrCreate(REST);
	}

	public static boolean asleep(Player p) {
		Rest r = p.getAttached(REST);
		return r != null && r.asleep;
	}

	/** Why you can't sleep now, or null if you can. */
	public static @Nullable String refusal(Player p) {
		Rest r = rest(p);
		if (r.asleep) return "Already asleep.";
		if (r.fatigue < TIRED_ENOUGH) return "Not tired.";
		if (p.isInWater()) return "Not in water.";
		if (!p.onGround()) return "Not on the ground.";
		return null;
	}

	private static void sync(ServerPlayer p, Rest r) {
		p.setAttached(REST, r.copy());
		State s = STATE.computeIfAbsent(p, k -> new State());
		s.synced = r.slept / 50;
		s.syncedFatigue = r.fatigue;
	}

	/** Falls asleep (from the client's request, or forced by exhaustion). */
	public static void start(ServerPlayer p, @Nullable BlockPos bed, boolean forced) {
		if (!Health.active(p)) return;
		Rest r = rest(p);
		if (!forced && refusal(p) != null) return;
		State s = STATE.computeIfAbsent(p, k -> new State());
		s.bed = null;
		if (bed != null && p.level().getBlockState(bed).getBlock() instanceof AbstractBedBlock && bed.distToCenterSqr(p.position()) < 3.5 * 3.5) {
			var state = p.level().getBlockState(bed);
			BlockPos head = state.getBlock() instanceof BedBlock && state.getValue(BedBlock.PART) != BedPart.HEAD ? bed.relative(state.getValue(BedBlock.FACING)) : bed;
			s.bed = head;
			double top = p.level().getBlockState(head).getCollisionShape(p.level(), head).max(net.minecraft.core.Direction.Axis.Y);
			p.teleportTo(head.getX() + 0.5, head.getY() + Math.max(0.1, top), head.getZ() + 0.5);
		} else if (bed != null && p.level().getBlockState(bed).is(com.yeyito.backrooms.block.level0.Level0Workshop.BEDROLL) && bed.distToCenterSqr(p.position()) < 3.5 * 3.5) {
			p.teleportTo(bed.getX() + 0.5, bed.getY() + 0.125, bed.getZ() + 0.5);   // lie down on it; SleepQuality reads it at the feet
		}
		SleepQuality.Report rep = SleepQuality.of(p, s.bed);
		r.quality = rep.quality();
		r.asleep = true;
		r.forced = forced;
		r.slept = 0;
		r.goal = SleepQuality.hours(r.fatigue, rep.quality()) * HOUR;
		p.setSprinting(false);
		p.closeContainer();
		sync(p, r);
	}

	/** Wakes: at the end of the sleep, getting up early, or jolted. */
	public static void wake(ServerPlayer p, boolean jolt) {
		Rest r = rest(p);
		if (!r.asleep) return;
		r.asleep = false;
		r.forced = false;
		r.wakes++;
		r.jolted = jolt;
		STATE.computeIfAbsent(p, k -> new State()).bed = null;
		if (jolt) Vitals.setSanity(p, Vitals.sanity(p) - 0.02f);
		sync(p, r);
	}

	// ---------- per tick ----------
	private static void serverTick(MinecraftServer server) {
		List<ServerPlayer> players = server.getPlayerList().getPlayers();
		for (ServerPlayer p : players) tick(p);
		boolean all = false, awake = false;
		int left = 0;
		for (ServerPlayer p : players) {
			if (p.isSpectator() || p.isCreative()) continue;   // can't sleep, so they don't hold the others up
			Rest r = rest(p);
			if (!r.asleep) awake = true;
			else {
				all = true;
				left = Math.max(left, r.goal - r.slept);
			}
		}
		all &= !awake;
		// everyone asleep: run the game flat out until the longest sleep is over (or someone wakes)
		ServerTickRateManager rate = server.tickRateManager();
		if (all && left > 0 && !rate.isSprinting()) {
			sprinting = true;
			rate.requestGameToSprint(left);
		} else if (!all && sprinting) {
			if (rate.isSprinting()) rate.stopSprinting();
			sprinting = false;
		}
		if (sprinting && !rate.isSprinting()) sprinting = false;
	}

	static void tick(ServerPlayer p) {
		Rest r = rest(p);
		if (!Health.active(p)) {
			if (r.asleep) wake(p, false);
			return;
		}
		Body b = Health.body(p);
		State s = STATE.computeIfAbsent(p, k -> new State());
		if (!r.asleep) {
			if (b.unconscious) {
				r.fatigue -= SleepQuality.restPerHour(0.2f) / HOUR;   // passing out is poor rest
			} else if (b.adrenaline <= 0) {
				float rate = AWAKE;
				if (p.isSprinting()) rate *= 2.5f;
				if (p.isSwimming()) rate *= 2;
				if (b.sedatives > 0) rate *= 4;
				if (b.crash > 0) rate *= 2;
				if (com.yeyito.backrooms.health.Carry.carrying(p)) rate *= 2;   // someone on your shoulder
				r.fatigue += rate;
			}
			r.fatigue = Math.max(0, Math.min(1, r.fatigue));
			if (r.fatigue >= 1) {
				start(p, null, true);
				return;
			}
			if (Math.abs(r.fatigue - s.syncedFatigue) >= 0.004f) sync(p, r);
			return;
		}
		// asleep
		if (s.bed != null && !(p.level().getBlockState(s.bed).getBlock() instanceof AbstractBedBlock)) s.bed = null;
		r.slept++;
		if (r.slept % 20 == 0) {
			// Both the mean and its sample count (at the start and once a second) survive a reconnect.
			int samples = 1 + r.slept / 20;
			r.quality += (SleepQuality.of(p, s.bed).quality() - r.quality) / samples;
		}
		r.fatigue = Math.max(0, r.fatigue - SleepQuality.restPerHour(r.quality) / HOUR);
		p.causeFoodExhaustion(0.001f);
		if (r.slept >= r.goal || p.getFoodData().getFoodLevel() <= 0 || Vitals.thirst(p) <= 0) {
			wake(p, false);
			return;
		}
		if (r.slept % 10 == 0 && jolt(p, r)) {
			wake(p, true);
			return;
		}
		if (r.slept / 50 != s.synced) sync(p, r);
	}

	/** One check (every 10 ticks asleep) for something that jolts you awake. */
	private static boolean jolt(ServerPlayer p, Rest r) {
		var rnd = p.getRandom();
		if (p.getAirSupply() < p.getMaxAirSupply()) return true;
		for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(16), e -> e instanceof Enemy && e.isAlive())) {
			double d = m.distanceTo(p);
			if (d > 16) continue;
			double k = 1 - d / 16;
			double c = k * k * 0.06;
			if (m.getTarget() == p) c *= 3;
			if (d < 3) c = Math.max(c, 0.35);
			if (rnd.nextDouble() < c) return true;
		}
		float sanity = Vitals.sanity(p);
		if (sanity < 0.3f && rnd.nextFloat() < (0.3f - sanity) * 0.01f) return true;   // a nightmare
		if (Warmth.feelsLike(p) < 2 && rnd.nextFloat() < 0.01f) return true;
		return false;
	}
}
