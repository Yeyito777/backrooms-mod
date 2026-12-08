package com.yeyito.backrooms.health;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.player.Vitals;
import com.yeyito.backrooms.sleep.Sleep;
import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * Looking after someone else (design/health/CARE.md): treating another player or a body, who is "down", and how
 * hard the patient makes it. Every player's demeanour (how panicked, whether asleep) is synced to everyone, because the
 * one treating them needs it: a panicked patient flinches and trembles in the minigames, one out cold lies still.
 */
public final class Care {
	/** How far you can reach someone to treat or lift them (eyes to their nearest point). */
	public static final double REACH = 3.5;

	/** What others can tell about a player: how panicked (0-1) and whether asleep. */
	public record Demeanor(float panic, boolean asleep) {
		public static final StreamCodec<ByteBuf, Demeanor> STREAM = StreamCodec.composite(
				ByteBufCodecs.FLOAT, Demeanor::panic, ByteBufCodecs.BOOL, Demeanor::asleep, Demeanor::new);
		static final Demeanor CALM = new Demeanor(0, false);
	}

	public static final AttachmentType<Demeanor> DEMEANOR = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "demeanor"),
			b -> b.initializer(() -> Demeanor.CALM).syncWith(Demeanor.STREAM, AttachmentSyncPredicate.all()));

	private Care() {}

	static void init() {
		Carry.init();
		Corpses.init();
	}

	/** Every 10 ticks from Health.tick: work out the demeanour and sync it when it moved. */
	static void tick(ServerPlayer p, Body b) {
		Demeanor now = new Demeanor(Math.round(panic(p, b) * 20) / 20f, Sleep.asleep(p));
		if (!now.equals(p.getAttached(DEMEANOR))) p.setAttached(DEMEANOR, now);
	}

	/**
	 * How panicked a player is, 0-1: pain, a mind slipping (sanity under 60%), adrenaline, blood running out of them and
	 * a head going foggy all make a patient jerk away and tremble. Out cold, asleep or dead: 0.
	 */
	public static float panic(ServerPlayer p, Body b) {
		if (!Health.active(p) || b.unconscious || Sleep.asleep(p)) return 0;
		float pain = b.pain() / 100f;
		float panic = 0.75f * pain
				+ 0.9f * Math.max(0, 0.6f - Vitals.sanity(p))
				+ (b.adrenaline > 0 ? 0.25f : 0)
				+ 0.07f * b.bleedStage()
				+ (b.conscious < 0.6f ? 0.35f * (0.6f - b.conscious) / 0.6f : 0);
		return Math.max(0, Math.min(1, panic));
	}

	/** Client side: the panic the server last sent for this player (0 if unknown). */
	public static float panic(Player p) {
		Demeanor d = p.getAttached(DEMEANOR);
		return d == null ? 0 : d.panic();
	}

	/** Passed out or asleep: can be lifted, and lies still while treated. */
	public static boolean down(Player p) {
		if (!Health.active(p)) return false;
		Body b = p.getAttached(Health.BODY);
		Demeanor d = p.getAttached(DEMEANOR);
		return b != null && b.unconscious || Sleep.asleep(p) || d != null && d.asleep();
	}

	/** Within reach of the one acting: their eyes to the nearest point of the other's box. */
	public static boolean inReach(Player doer, Entity e) {
		if (e == doer || e.level() != doer.level() || e.isRemoved()) return false;
		var eye = doer.getEyePosition();
		var box = e.getBoundingBox().inflate(0.3);
		double dx = Math.max(0, Math.max(box.minX - eye.x, eye.x - box.maxX));
		double dy = Math.max(0, Math.max(box.minY - eye.y, eye.y - box.maxY));
		double dz = Math.max(0, Math.max(box.minZ - eye.z, eye.z - box.maxZ));
		return dx * dx + dy * dy + dz * dz <= REACH * REACH;
	}

	/**
	 * Someone treated {@code patient}: they hear who did what (a line over the hotbar), and a painful one wakes a
	 * sleeper with a jolt. {@code hurt}: the pain it added to that part.
	 */
	static void treated(ServerPlayer doer, ServerPlayer patient, BodyPart part, int action, float hurt) {
		if (Sleep.asleep(patient) && hurt >= 8) Sleep.wake(patient, true);
		Body b = Health.body(patient);
		if (b.unconscious || Sleep.asleep(patient)) return;
		String what = switch (action) {
			case Treatment.WRAP -> "dressed your " + part.title().toLowerCase();
			case Treatment.STITCH -> "stitched your " + part.title().toLowerCase();
			case Treatment.SPLINT -> "splinted your " + part.title().toLowerCase();
			case Treatment.TOURNIQUET -> b.part(part).tourniquet > 0 ? "tied off your " + part.title().toLowerCase() : "untied your " + part.title().toLowerCase();
			case Treatment.DISINFECT -> "cleaned your " + part.title().toLowerCase();
			case Treatment.DRUG -> "gave you something";
			case Treatment.TRANSFUSE -> "gave you blood";
			case Treatment.SET -> "worked on your " + part.title().toLowerCase();
			case Treatment.PULL -> "pulled at the shard in your " + part.title().toLowerCase();
			case Treatment.SAW -> "is sawing at your " + part.title().toLowerCase();
			case Treatment.KIT -> "patched up your " + part.title().toLowerCase();
			case Treatment.UNDRESS -> "took the dressing off your " + part.title().toLowerCase();
			case Treatment.UNSPLINT -> "took the splint off your " + part.title().toLowerCase();
			case Treatment.FIT -> b.part(part).peg ? "strapped a peg to your stump" : "took your peg off";
			default -> null;
		};
		if (what != null) patient.sendOverlayMessage(Component.literal(doer.getName().getString() + " " + what + "."));
	}
}
