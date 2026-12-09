package com.yeyito.backrooms.world;

import com.mojang.serialization.Codec;
import com.yeyito.backrooms.item.Level2Items;
import com.yeyito.backrooms.player.Vitals;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;

/**
 * Level 2's heat on the player, past the level's doubled thirst (Level2.init): a wet rag or a shower cools you for a
 * while (thirst at the normal rate again), and the heat suit, sealed and hot inside, adds a quarter. Read by
 * player/Vitals through its thirst factor hook.
 */
public final class Level2Heat {
	/** Ticks a wrung-out wet rag cools you; a shower cools for SHOWER_TICKS. */
	public static final int RAG_TICKS = 3 * 60 * 20, SHOWER_TICKS = 4 * 60 * 20;
	/** Game time until which the player is cooled. */
	public static final AttachmentType<Long> COOL_UNTIL = AttachmentRegistry.create(Identifier.fromNamespaceAndPath("backrooms", "cool_until"),
			b -> b.initializer(() -> 0L).persistent(Codec.LONG));

	private Level2Heat() {}

	public static void init() {
		Vitals.thirstFactor(Level2Heat::thirstFactor);
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer p : server.getPlayerList().getPlayers()) { breathe(p); rustle(p); }
		});
	}

	/** Blocks walked between the heat suit's rustles (about a stride). */
	public static final double STRIDE = 1.7;
	private static final java.util.Map<java.util.UUID, double[]> WALKED = new java.util.concurrent.ConcurrentHashMap<>();

	/**
	 * The heat suit is loud: heavy coated canvas swishes with every stride, for anything nearby to hear and over the
	 * tunnels' own small sounds for you. Crouching keeps it quiet.
	 */
	private static void rustle(ServerPlayer p) {
		if (!p.isAlive() || p.isSpectator() || !p.getItemBySlot(EquipmentSlot.CHEST).is(Level2Items.HEAT_SUIT)) { WALKED.remove(p.getUUID()); return; }
		double[] w = WALKED.computeIfAbsent(p.getUUID(), k -> new double[] {p.getX(), p.getZ(), 0});
		double dx = p.getX() - w[0], dz = p.getZ() - w[1];
		w[0] = p.getX(); w[1] = p.getZ();
		double d = Math.sqrt(dx * dx + dz * dz);
		if (d > 4 || !p.onGround() || p.isShiftKeyDown()) return;   // a teleport, a fall, a crouch
		if ((w[2] += d) < STRIDE) return;
		w[2] = 0;
		p.level().playSound(null, p.getX(), p.getY() + 0.8, p.getZ(), Level2Items.SUIT_RUSTLE, net.minecraft.sounds.SoundSource.PLAYERS,
				p.isSprinting() ? 0.8F : 0.55F, 0.9F + p.getRandom().nextFloat() * 0.15F);
	}

	/** Breaths a steam mask makes, in ticks apart: in through the filter, out through the valve; quicker when sprinting. */
	public static final int BREATH = 70, BREATH_SPRINT = 36;

	/** A masked player hears their own breathing, close and loud, over everything quieter (only they hear it). */
	private static void breathe(ServerPlayer p) {
		if (!p.isAlive() || p.isSpectator() || !p.getItemBySlot(EquipmentSlot.HEAD).is(Level2Items.STEAM_MASK)) return;
		int every = p.isSprinting() ? BREATH_SPRINT : BREATH;
		if ((p.level().getGameTime() + p.getId()) % every != 0) return;
		float pitch = p.isSprinting() ? 1.12F : 0.95F + p.getRandom().nextFloat() * 0.08F;
		p.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
				p.level().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.SOUND_EVENT).wrapAsHolder(Level2Items.MASK_BREATHE),
				net.minecraft.sounds.SoundSource.PLAYERS, p.getX(), p.getEyeY(), p.getZ(), 0.9F, pitch, p.getRandom().nextLong()));
	}

	public static void cool(ServerPlayer p, int ticks) {
		long until = p.level().getGameTime() + ticks;
		if (until > p.getAttachedOrCreate(COOL_UNTIL)) p.setAttached(COOL_UNTIL, until);
	}

	public static boolean cooled(ServerPlayer p) {
		return p.getAttachedOrCreate(COOL_UNTIL) > p.level().getGameTime();
	}

	/** Multiplies the thirst drain: in Level 2, cooled halves it (undoing the heat), the heat suit adds 25%. */
	static float thirstFactor(ServerPlayer p) {
		if (p.level().dimension() != Level2.LEVEL) return 1f;
		float f = 1f;
		if (cooled(p)) f *= 0.5f;
		if (p.getItemBySlot(EquipmentSlot.CHEST).is(Level2Items.HEAT_SUIT)) f *= 1.25f;
		return f;
	}
}
