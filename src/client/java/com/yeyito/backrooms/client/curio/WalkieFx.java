package com.yeyito.backrooms.client.curio;

import com.yeyito.backrooms.curio.Walkie;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;

/**
 * The Walkie-Talkie's static on this client. Your own radio (in the hotbar or offhand) and any radio someone near you
 * holds in hand play two loops at the holder: plain static that rises as a hostile creature comes within range, and
 * a broken crackle that cuts in and out when it is close. Silent with nothing near, but for a faint hiss now and then.
 */
public final class WalkieFx {
	private static final RandomSource RANDOM = RandomSource.create();
	private static final Map<Integer, Radio> RADIOS = new HashMap<>();
	private static float mine;
	private static int hissIn = 200;

	private WalkieFx() {}

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(WalkieFx::tick);
	}

	/** The signal on your own radio, 0..1 (0 when you carry none). */
	public static float signal() {
		return mine;
	}

	/** How loud your own radio's static is set now, before it breaks up (QA). */
	public static float staticVolume() {
		Minecraft mc = Minecraft.getInstance();
		Radio r = mc.player == null ? null : RADIOS.get(mc.player.getId());
		return r == null ? 0f : r.loud;
	}

	private static void tick(Minecraft mc) {
		if (mc.level == null || mc.player == null || mc.isPaused()) {
			if (mc.level == null) stopAll(mc);
			return;
		}
		mine = 0f;
		for (Player p : mc.level.players()) {
			boolean has = p == mc.player ? Walkie.carried(p) : Walkie.held(p) && p.distanceToSqr(mc.player) < 32 * 32;
			Radio r = RADIOS.get(p.getId());
			if (!has || !p.isAlive()) {
				if (r != null) r.stop();
				continue;
			}
			if (r == null || r.hiss.isStopped()) {
				r = new Radio(p);
				RADIOS.put(p.getId(), r);
				mc.getSoundManager().play(r.hiss);
				mc.getSoundManager().play(r.crackle);
			}
			if ((p.tickCount & 3) == 0) r.target = Walkie.signal(mc.level, p);
			r.update();
			if (p == mc.player) mine = r.signal;
		}
		for (Iterator<Map.Entry<Integer, Radio>> it = RADIOS.entrySet().iterator(); it.hasNext(); ) {
			Radio r = it.next().getValue();
			if (r.done || r.owner.isRemoved() || r.owner.level() != mc.level) {
				r.stop();
				it.remove();
			}
		}
		// your own radio, quiet: a faint hiss now and then
		if (Walkie.carried(mc.player) && mine == 0f && --hissIn <= 0) {
			hissIn = 300 + RANDOM.nextInt(900);
			mc.getSoundManager().play(new SimpleSoundInstance(Walkie.HISS, SoundSource.PLAYERS, 0.12f + RANDOM.nextFloat() * 0.08f,
					0.9f + RANDOM.nextFloat() * 0.2f, RANDOM, mc.player.getX(), mc.player.getEyeY(), mc.player.getZ()));
		}
	}

	private static void stopAll(Minecraft mc) {
		for (Radio r : RADIOS.values()) r.stop();
		RADIOS.clear();
		mine = 0f;
	}

	/** One radio's two loops. */
	private static final class Radio {
		final Player owner;
		final Loop hiss, crackle;
		float target, signal, loud;
		boolean done;

		Radio(Player owner) {
			this.owner = owner;
			this.hiss = new Loop(Walkie.STATIC, owner);
			this.crackle = new Loop(Walkie.CRACKLE, owner);
		}

		void update() {
			signal += (target - signal) * 0.25f;
			if (signal < 0.005f) signal = 0f;
			float s = signal;
			// static: from nothing to loud as it comes; breaks up the closer it is
			float breakUp = s > 0.5f && RANDOM.nextFloat() < (s - 0.5f) * 0.6f ? RANDOM.nextFloat() * 0.6f : 1f;
			loud = s <= 0f ? 0f : 0.08f + 0.72f * s;
			hiss.set(loud * breakUp, 1f - 0.04f * s + (RANDOM.nextFloat() - 0.5f) * 0.02f * s);
			float c = Math.max(0f, (s - 0.35f) / 0.65f);
			float gate = c > 0 && RANDOM.nextFloat() < 0.25f ? RANDOM.nextFloat() : 1f;
			crackle.set(c * 0.9f * gate, 0.95f + RANDOM.nextFloat() * 0.1f * c);
		}

		void stop() {
			done = true;
			hiss.end();
			crackle.end();
		}
	}

	private static final class Loop extends AbstractTickableSoundInstance {
		private final Player owner;

		Loop(SoundEvent event, Player owner) {
			super(event, SoundSource.PLAYERS, RandomSource.create());
			this.owner = owner;
			this.looping = true;
			this.delay = 0;
			this.volume = 0f;
			this.x = owner.getX();
			this.y = owner.getEyeY();
			this.z = owner.getZ();
		}

		void set(float volume, float pitch) {
			this.volume = Math.max(0f, Math.min(1f, volume));
			this.pitch = pitch;
		}

		void end() {
			stop();
		}

		@Override
		public boolean canStartSilent() {
			return true;
		}

		@Override
		public void tick() {
			if (owner.isRemoved()) {
				stop();
				return;
			}
			x = owner.getX();
			y = owner.getEyeY();
			z = owner.getZ();
		}
	}
}
