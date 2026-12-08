package com.yeyito.backrooms.client.item;

import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.item.Lights;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A flashlight's beam seen in the air: now and then a faint mote of dust drifts in it, somewhere between the lens and
 * where the beam lands. Client-only and cheap (one ray and a particle or two a tick per beam in sight); the light
 * itself is the server's (item/Lights). Other players' beams show too when they hold the flashlight.
 */
public final class BeamMotes {
	private static final DustParticleOptions MOTE = new DustParticleOptions(0xFFF1D6, 0.35F);
	private static final double SEEN = 48;

	private BeamMotes() {}

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(BeamMotes::tick);
	}

	private static void tick(Minecraft mc) {
		if (mc.level == null || mc.player == null || mc.isPaused()) return;
		RandomSource r = mc.level.getRandom();
		for (Player p : mc.level.players()) {
			if (p.distanceToSqr(mc.player) > SEEN * SEEN || !shining(p, p == mc.player)) continue;
			if (r.nextInt(2) != 0) continue;
			Vec3 eye = p.getEyePosition();
			Vec3 dir = p.getViewVector(1.0F);
			Vec3 end = eye.add(dir.scale(Lights.BEAM_RANGE));
			var hit = mc.level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
			double len = (hit.getType() == HitResult.Type.MISS ? Lights.BEAM_RANGE : hit.getLocation().distanceTo(eye)) - 0.3;
			if (len < 1.5) continue;
			double d = 1.2 + r.nextDouble() * (len - 1.2);
			double spread = 0.08 + d * 0.06;   // the cone widens away from the lens
			Vec3 at = eye.add(dir.scale(d)).add((r.nextDouble() - 0.5) * spread * 2, (r.nextDouble() - 0.5) * spread * 2, (r.nextDouble() - 0.5) * spread * 2);
			mc.level.addParticle(MOTE, at.x, at.y, at.z, 0, -0.002, 0);
		}
	}

	/** Whether this player's flashlight is on: held (anyone's), or worn (only known for ourselves). */
	private static boolean shining(Player p, boolean self) {
		for (InteractionHand h : InteractionHand.values()) if (on(p.getItemInHand(h))) return true;
		return self && on(Lights.worn(p));
	}

	private static boolean on(ItemStack s) {
		return s.is(BackroomsItems.FLASHLIGHT) && Lights.lit(s) && Lights.left(s) > 0;
	}
}
