package com.yeyito.backrooms.client.care;

import com.yeyito.backrooms.client.inventory.PaperDollScreen;
import com.yeyito.backrooms.health.Carry;
import com.yeyito.backrooms.health.Corpses;
import com.yeyito.backrooms.health.Health;
import com.yeyito.backrooms.health.Treatment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Looking after someone else, on the client (design/health/CARE.md): use an empty hand or a medical item on a player
 * or a body to open their Health tab (with the item started on their worst part it helps). Sneak and use an empty hand
 * to lift them; sneak and use an empty hand again, anywhere, to set them down.
 */
public final class CareClient {
	private CareClient() {}

	public static void init() {
		UseEntityCallback.EVENT.register((p, level, hand, e, hit) -> {
			if (!level.isClientSide() || hand != InteractionHand.MAIN_HAND || p.isShiftKeyDown() || !Health.active(p)) return InteractionResult.PASS;
			ItemStack held = p.getMainHandItem();
			if (!held.isEmpty() && Treatment.action(held) == Treatment.NONE) return InteractionResult.PASS;
			if (!(e instanceof LivingEntity le) || !patient(le) || !com.yeyito.backrooms.health.Care.inReach(p, le)) return InteractionResult.PASS;
			PaperDollScreen.openPatient(p, le, held);
			return InteractionResult.SUCCESS;
		});
		ClientTickEvents.START_CLIENT_TICK.register(CareClient::tick);
	}

	/** Someone whose Health tab you can open: another player playing (not spectating or in creative), or a body. */
	public static boolean patient(LivingEntity e) {
		if (e instanceof Player other) return Health.active(other);
		return Corpses.is(e);
	}

	/** Sneak + use with an empty hand while carrying someone: set them down, wherever you're looking. */
	private static void tick(Minecraft mc) {
		Player p = mc.player;
		if (p == null || mc.gui.screen() != null || !Carry.carrying(p) || !p.isShiftKeyDown() || !p.getMainHandItem().isEmpty()) return;
		boolean used = false;
		while (mc.options.keyUse.consumeClick()) used = true;
		if (used) {
			ClientPlayNetworking.send(new Carry.PutDown());
		}
	}
}
