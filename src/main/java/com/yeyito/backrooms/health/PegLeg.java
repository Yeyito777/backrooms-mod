package com.yeyito.backrooms.health;

import com.yeyito.backrooms.Backrooms;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.player.Player;

/**
 * The peg leg (HEALTH.md "Lost limbs"): fitted to a lost leg with Treatment.FIT, it lets you stand (Health.crawling)
 * at 0.8 pace (two pegs 0.64), sprinting allowed, with a limp (client Limp) and a hollow wooden knock on its footfalls
 * (tools/pegsounds/gen.py, made from scratch).
 */
public final class PegLeg {
	public static final SoundEvent STEP = sound("player.peg.step");

	private PegLeg() {}

	private static SoundEvent sound(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	public static void init() {}

	/** Pegged legs: 0 none, 1 one, 2 both. */
	public static int pegs(Body b) {
		int n = 0;
		for (BodyPart leg : new BodyPart[]{BodyPart.RIGHT_LEG, BodyPart.LEFT_LEG}) {
			Part t = b.part(leg);
			if (t.lost() && t.peg) n++;
		}
		return n;
	}

	/**
	 * A footstep (counted per player): on the peg's steps the knock plays in place of the floor's own step. Runs where
	 * vanilla plays steps (the moving client hears its own, the server sends it to everyone else). True when it played.
	 */
	public static boolean step(Player p, int count) {
		Body b = p.getAttached(Health.BODY);
		if (b == null || !Health.active(p) || p.isInWater()) return false;
		int pegs = pegs(b);
		if (pegs == 0 || pegs == 1 && (count & 1) == 0) return false;
		p.playSound(STEP, 0.32f, 0.92f + p.getRandom().nextFloat() * 0.16f);
		return true;
	}
}
