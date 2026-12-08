package com.yeyito.backrooms.health;

import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;

/** A broken (unsplinted) or lost arm's hand can't use, place, swing or mine; unconscious players can't do anything. */
final class HandRules {
	private HandRules() {}

	static void init() {
		UseItemCallback.EVENT.register((p, level, hand) -> check(p, hand));
		UseBlockCallback.EVENT.register((p, level, hand, hit) -> check(p, hand));
		UseEntityCallback.EVENT.register((p, level, hand, e, hit) -> check(p, hand));
		AttackBlockCallback.EVENT.register((p, level, hand, pos, dir) -> check(p, hand));
		AttackEntityCallback.EVENT.register((p, level, hand, e, hit) -> check(p, hand));
	}

	static boolean blocked(Player p, InteractionHand hand) {
		if (!Health.active(p)) return false;
		Body b = p.getAttached(Health.BODY);
		if (b == null) return false;
		if (b.unconscious || com.yeyito.backrooms.sleep.Sleep.asleep(p)) return true;
		return Health.handUseless(b, hand == InteractionHand.MAIN_HAND ? BodyPart.mainArm(p) : BodyPart.offArm(p));
	}

	private static InteractionResult check(Player p, InteractionHand hand) {
		if (blocked(p, hand)) return InteractionResult.FAIL;
		// a dislocated arm works, but every use hurts
		if (!p.level().isClientSide() && Health.active(p)) {
			Body b = p.getAttached(Health.BODY);
			BodyPart arm = hand == InteractionHand.MAIN_HAND ? BodyPart.mainArm(p) : BodyPart.offArm(p);
			if (b != null && b.part(arm).bone == Part.DISLOCATED) b.part(arm).acute = Math.min(100, b.part(arm).acute + 4);
		}
		return InteractionResult.PASS;
	}
}
