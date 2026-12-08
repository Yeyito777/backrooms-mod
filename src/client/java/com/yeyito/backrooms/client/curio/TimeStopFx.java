package com.yeyito.backrooms.client.curio;

import com.yeyito.backrooms.client.mixin.SoundManagerAccessor;
import com.yeyito.backrooms.curio.TimeStop;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * The Stopped Clock on this client: entities the server froze stop ticking here too (TimeStopMixin), and while you
 * stand inside a field the world drains of colour (post effect backrooms:stopped_1..4) and every sound but the
 * clock's sinks into a deep silence.
 */
public final class TimeStopFx {
	private static final Identifier[] POST = new Identifier[5];
	/** How far every other sound sinks at full strength. */
	private static final float SILENCE = 0.9f;

	static {
		for (int i = 1; i <= 4; i++) POST[i] = Identifier.fromNamespaceAndPath("backrooms", "stopped_" + i);
	}

	private static int owner = -1;
	private static Vec3 centre = Vec3.ZERO;
	private static long until;
	private static float strength;

	private TimeStopFx() {}

	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(TimeStop.Freeze.TYPE, (msg, ctx) -> freeze(msg));
		ClientTickEvents.END_CLIENT_TICK.register(TimeStopFx::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> mc.execute(() -> {
			until = 0;
			strength = 0;
		}));
	}

	private static void freeze(TimeStop.Freeze msg) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		long end = mc.level.getGameTime() + msg.ticks();
		for (int id : msg.ids()) {
			Entity e = mc.level.getEntity(id);
			if (e != null) ((TimeStop.Frozen) e).backrooms$setFrozenUntil(end);
		}
		owner = msg.owner();
		centre = new Vec3(msg.x(), msg.y(), msg.z());
		until = end;
	}

	/** True while the local player stands inside a running field. */
	public static boolean inside() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null || mc.level.getGameTime() >= until) return false;
		Entity o = mc.level.getEntity(owner);
		Vec3 c = o != null ? o.position() : centre;
		return mc.player.position().distanceToSqr(c) <= (double) TimeStop.RADIUS * TimeStop.RADIUS;
	}

	/** 0..1: how far the frozen look and the silence have come in. */
	public static float strength() {
		return strength;
	}

	private static void tick(Minecraft mc) {
		float before = strength;
		strength = inside() ? Math.min(1f, strength + 1f / 6) : Math.max(0f, strength - 1f / 12);
		if (strength != before) ((SoundManagerAccessor) mc.getSoundManager()).backrooms$engine().refreshCategoryVolume(SoundSource.MASTER);
	}

	/** The post effect for this frame, or null. */
	public static Identifier post() {
		int stage = (int) Math.ceil(strength * 4);
		return stage <= 0 ? null : POST[Math.min(4, stage)];
	}

	public static List<Identifier> withPost(List<Identifier> effects) {
		Identifier p = post();
		if (p == null) return effects;
		List<Identifier> out = new java.util.ArrayList<>(effects);
		out.add(p);
		return out;
	}

	/** Volume factor for a sound while time is stopped: the clock and the menus are left alone. */
	public static float gain(SoundInstance s) {
		if (strength <= 0 || s.getSource() == SoundSource.UI) return 1f;
		Identifier id = s.getIdentifier();
		if (id.getNamespace().equals("backrooms") && id.getPath().startsWith("item.stopped_clock")) return 1f;
		return 1f - SILENCE * strength;
	}
}
