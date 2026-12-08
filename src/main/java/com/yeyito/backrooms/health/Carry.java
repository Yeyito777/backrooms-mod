package com.yeyito.backrooms.health;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.sleep.Sleep;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Carrying someone over your shoulder (design/health/CARE.md): sneak and use an empty hand on someone passed out,
 * asleep, crawling on broken legs, or on a body. They ride on you (a passenger, so they move with you smoothly on every
 * screen); sneak and use an empty hand again to set them down in front of you. Carrying slows you, stops sprinting and
 * tires you. You drop them if you go down, can't hold on (no working hand) or crawl; someone carried who is awake can
 * get down by sneaking, someone out cold can't.
 */
public final class Carry {
	/** Client asks to set down whoever it carries. */
	public record PutDown() implements CustomPacketPayload {
		public static final Type<PutDown> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "put_down"));
		public static final StreamCodec<RegistryFriendlyByteBuf, PutDown> CODEC = StreamCodec.unit(new PutDown());

		@Override
		public Type<PutDown> type() {
			return TYPE;
		}
	}

	/** Pace while carrying someone. */
	public static final float PACE = 0.7f;
	/** True while {@link #lift} mounts someone on a player (vanilla refuses players as vehicles on the server). */
	public static boolean lifting;

	private Carry() {}

	static void init() {
		PayloadTypeRegistry.serverboundPlay().register(PutDown.TYPE, PutDown.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(PutDown.TYPE, (m, ctx) -> setDown(ctx.player()));
		UseEntityCallback.EVENT.register((p, level, hand, e, hit) -> {
			if (hand != InteractionHand.MAIN_HAND || !p.isShiftKeyDown() || !p.getMainHandItem().isEmpty() || !Health.active(p)) return InteractionResult.PASS;
			if (!(e instanceof Player) && !Corpses.is(e)) return InteractionResult.PASS;
			if (p instanceof ServerPlayer sp) {
				if (carried(sp) != null) setDown(sp);
				else lift(sp, e);
			}
			return InteractionResult.SUCCESS;
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer p : server.getPlayerList().getPlayers()) tick(p);
		});
	}

	/** Whoever this player carries (a player or a body), or null. */
	public static @Nullable Entity carried(Player p) {
		for (Entity e : p.getPassengers()) if (e instanceof Player || Corpses.is(e)) return e;
		return null;
	}

	public static boolean carrying(Player p) {
		return carried(p) != null;
	}

	/** Carried by another player. */
	public static boolean isCarried(Entity e) {
		return e.getVehicle() instanceof Player;
	}

	/** Why {@code p} can't lift {@code e} now, or null if they can. */
	public static @Nullable String refusal(Player p, Entity e) {
		Body own = p.getAttached(Health.BODY);
		if (own != null && (own.unconscious || Health.crawling(own))) return "Not from the floor.";
		if (own != null && Health.handUseless(own, BodyPart.RIGHT_ARM) && Health.handUseless(own, BodyPart.LEFT_ARM)) return "You can't get a grip.";
		if (carrying(p)) return "Your hands are full.";
		if (!Care.inReach(p, e)) return "Too far.";
		if (e.isPassenger()) return e.getVehicle() == p ? null : "Someone has them.";
		if (!e.getPassengers().isEmpty()) return "Your hands are full.";
		if (e instanceof Player other) {
			if (!Health.active(other)) return "They're not here.";
			Body b = other.getAttached(Health.BODY);
			if (!Care.down(other) && (b == null || !Health.crawling(b))) return "They're on their feet.";
		}
		return null;
	}

	/** Puts {@code e} over {@code p}'s shoulder, or says why not. */
	public static boolean lift(ServerPlayer p, Entity e) {
		String no = refusal(p, e);
		if (no != null) {
			p.sendOverlayMessage(Component.literal(no));
			return false;
		}
		mount(p, e);
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.7f, 0.7f);
		return true;
	}

	/** Mounts without the checks (a carried player who dies is carried on as a body). */
	static void mount(ServerPlayer p, Entity e) {
		if (e.isPassenger()) e.stopRiding();
		lifting = true;
		try {
			e.startRiding(p, true, true);
		} finally {
			lifting = false;
		}
		p.connection.send(new ClientboundSetPassengersPacket(p));
	}

	/** Sets down whoever {@code p} carries, just in front of them (or at their feet when that's blocked). */
	public static void setDown(ServerPlayer p) {
		Entity e = carried(p);
		if (e == null) return;
		e.stopRiding();
		Vec3 look = Vec3.directionFromRotation(0, p.getYRot());
		Vec3 front = p.position().add(look.scale(0.9));
		Vec3 at = e.level().noCollision(e, e.getDimensions(Pose.SWIMMING).makeBoundingBox(front)) ? front : p.position();
		float yaw = p.getYRot() + 90;   // lying across your path
		if (e instanceof ServerPlayer sp) {
			sp.teleportTo(sp.level(), at.x, at.y, at.z, java.util.Set.of(), yaw, sp.getXRot(), false);
		} else {
			e.snapTo(at.x, at.y, at.z, yaw, 0);
			if (e instanceof net.minecraft.world.entity.LivingEntity le) {
				le.yBodyRot = yaw;
				le.yHeadRot = yaw;
			}
			Corpses.laidDown(e);
		}
		p.connection.send(new ClientboundSetPassengersPacket(p));
		p.level().playSound(null, at.x, at.y, at.z, SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.6f, 0.6f);
	}

	/** Leaving the game: whoever you carry is set down; someone carried is let go (vanilla would remove the carrier with them). */
	public static void release(ServerPlayer p) {
		setDown(p);
		if (p.getVehicle() instanceof ServerPlayer carrier) setDown(carrier);
	}

	private static void tick(ServerPlayer p) {
		Entity e = carried(p);
		if (e == null) return;
		Body b = Health.active(p) ? Health.body(p) : null;
		boolean cantHold = b == null || b.unconscious || Sleep.asleep(p) || Health.crawling(b)
				|| Health.handUseless(b, BodyPart.RIGHT_ARM) && Health.handUseless(b, BodyPart.LEFT_ARM);
		if (cantHold || e instanceof Player other && !other.isAlive()) setDown(p);
	}

	/** Someone carried who is out cold can't get themselves down (Player.wantsToStopRiding). */
	public static boolean holdOn(Player rider) {
		return rider.getVehicle() instanceof Player && Care.down(rider);
	}
}
