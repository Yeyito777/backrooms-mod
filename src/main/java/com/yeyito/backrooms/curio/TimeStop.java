package com.yeyito.backrooms.curio;

import com.yeyito.backrooms.Backrooms;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * The Stopped Clock: use it and time stops around you for {@link #DURATION} ticks. Hostile creatures (anything that is
 * an {@link Enemy}: Tenant, Sop, Dangler, vanilla monsters) and projectiles not your own within {@link #RADIUS} blocks
 * stop where they are: they are skipped by the level's entity tick on both sides (the same path as /tick freeze), so
 * no AI, no movement, no attacks, no animation. The field follows you, so whatever walks into it freezes too, until it
 * ends. Then a long cooldown ({@link #COOLDOWN}), kept on the clock itself so it survives relogging.
 */
public final class TimeStop {
	public static final int DURATION = 160, RADIUS = 32, COOLDOWN = 12000;
	/** Game time when a used clock is ready again. */
	public static final DataComponentType<Long> READY_AT = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
			Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "ready_at"),
			DataComponentType.<Long>builder().persistent(com.mojang.serialization.Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG).build());
	public static final SoundEvent STOP = sound("item.stopped_clock.stop");
	public static final SoundEvent RESUME = sound("item.stopped_clock.resume");

	/** Implemented on Entity by TimeStopMixin: the game time (of its own side) it stays frozen until. */
	public interface Frozen {
		long backrooms$frozenUntil();

		void backrooms$setFrozenUntil(long until);
	}

	/** Server -> clients near a field: these entities are frozen for {@code ticks} more; the field's centre and owner. */
	public record Freeze(int owner, double x, double y, double z, int ticks, List<Integer> ids) implements CustomPacketPayload {
		public static final Type<Freeze> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "time_stop"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Freeze> CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, Freeze::owner, ByteBufCodecs.DOUBLE, Freeze::x, ByteBufCodecs.DOUBLE, Freeze::y,
				ByteBufCodecs.DOUBLE, Freeze::z, ByteBufCodecs.VAR_INT, Freeze::ticks,
				ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), Freeze::ids, Freeze::new);

		@Override
		public Type<Freeze> type() {
			return TYPE;
		}
	}

	private static final class Field {
		final ServerPlayer owner;
		final ServerLevel level;
		final long until;
		final List<Entity> frozen = new ArrayList<>();

		Field(ServerPlayer owner, ServerLevel level, long until) {
			this.owner = owner;
			this.level = level;
			this.until = until;
		}
	}

	private static final List<Field> FIELDS = new ArrayList<>();

	private TimeStop() {}

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(Freeze.TYPE, Freeze.CODEC);
		ServerTickEvents.END_SERVER_TICK.register(TimeStop::tick);
	}

	/** True while this entity is frozen on its side. Cheap: one field read and the level's time. */
	public static boolean frozen(Entity e) {
		long until = ((Frozen) e).backrooms$frozenUntil();
		return until != 0 && !(e instanceof Player) && until > e.level().getGameTime();
	}

	/** Ticks left on a frozen entity (0 when not frozen). */
	public static int frozenFor(Entity e) {
		return frozen(e) ? (int) (((Frozen) e).backrooms$frozenUntil() - e.level().getGameTime()) : 0;
	}

	/** What the field stops: hostile creatures, and projectiles someone other than the clock's holder let fly. */
	public static boolean stops(Entity e, Player owner) {
		if (!e.isAlive() || e instanceof Player) return false;
		if (e instanceof Projectile p) return p.getOwner() != owner;
		return e instanceof Enemy;
	}

	public static boolean active(Player owner) {
		for (Field f : FIELDS) if (f.owner == owner) return true;
		return false;
	}

	/** Stops time around {@code p} now. */
	public static void start(ServerPlayer p) {
		ServerLevel level = p.level();
		Field f = new Field(p, level, level.getGameTime() + DURATION);
		FIELDS.add(f);
		level.playSound(null, p.getX(), p.getY(), p.getZ(), STOP, SoundSource.PLAYERS, 1.6F, 1.0F);
		sweep(f);
	}

	private static void tick(MinecraftServer server) {
		for (Iterator<Field> it = FIELDS.iterator(); it.hasNext(); ) {
			Field f = it.next();
			long now = f.level.getGameTime();
			if (now >= f.until || f.owner.isRemoved() || f.owner.level() != f.level) {
				f.level.playSound(null, f.owner.getX(), f.owner.getY(), f.owner.getZ(), RESUME, SoundSource.PLAYERS, 1.6F, 1.0F);
				it.remove();
				continue;
			}
			// hits still land on what's frozen: let the hurt cooldown run so more than one does
			for (Entity e : f.frozen) if (e.getInvulnerableTime() > 0) e.setInvulnerableTime(e.getInvulnerableTime() - 1);
			if ((now - f.until) % 4 == 0) sweep(f);
		}
	}

	private static void sweep(Field f) {
		ServerPlayer p = f.owner;
		if (p.level() != f.level || !p.isAlive()) return;
		long now = f.level.getGameTime();
		double r2 = (double) RADIUS * RADIUS;
		for (Entity e : f.level.getEntities((Entity) null, new AABB(p.position(), p.position()).inflate(RADIUS), e -> e.distanceToSqr(p) <= r2 && stops(e, p))) {
			Frozen fr = (Frozen) e;
			if (fr.backrooms$frozenUntil() >= f.until) continue;
			fr.backrooms$setFrozenUntil(f.until);
			if (!f.frozen.contains(e)) f.frozen.add(e);
		}
		// every frozen one each time, so a client that starts tracking one later freezes it too
		List<Integer> ids = new ArrayList<>();
		for (Entity e : f.frozen) if (!e.isRemoved()) ids.add(e.getId());
		Freeze msg = new Freeze(p.getId(), p.getX(), p.getY(), p.getZ(), (int) (f.until - now), ids);
		for (ServerPlayer other : f.level.players()) {
			if (other.distanceToSqr(p) < (RADIUS + 96.0) * (RADIUS + 96.0)) ServerPlayNetworking.send(other, msg);
		}
	}

	private static SoundEvent sound(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	/** The clock itself. */
	public static class ClockItem extends Item {
		public ClockItem(Properties props) {
			super(props);
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			ItemStack stack = player.getItemInHand(hand);
			if (player.getCooldowns().isOnCooldown(stack) || active(player)) return InteractionResult.FAIL;
			if (player instanceof ServerPlayer sp) {
				start(sp);
				stack.set(READY_AT, level.getGameTime() + COOLDOWN);
			}
			player.getCooldowns().addCooldown(stack, COOLDOWN);
			return InteractionResult.SUCCESS;
		}

		@Override
		public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
			Long ready = stack.get(READY_AT);
			if (ready == null || !(owner instanceof Player p)) return;
			long left = ready - level.getGameTime();
			if (left <= 0) stack.remove(READY_AT);
			else if (!p.getCooldowns().isOnCooldown(stack)) p.getCooldowns().addCooldown(stack, (int) left);
		}
	}
}
