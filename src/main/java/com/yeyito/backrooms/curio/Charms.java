package com.yeyito.backrooms.curio;

import com.yeyito.backrooms.health.Body;
import com.yeyito.backrooms.health.Health;
import com.yeyito.backrooms.health.Part;
import com.yeyito.backrooms.inventory.PlayerStorage;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DeathProtection;
import net.minecraft.world.level.gameevent.GameEvent;

/**
 * The doll's Charm slot (tag backrooms:gear/charm). A Totem of Undying worn there saves you like one in hand, and a
 * totem that fires in this mod also puts the body back together far enough to live (blood, organs, bleeding), since
 * the health system would otherwise kill you again on its next tick. Heart of the Sea: breath runs out half as fast.
 * Echo Shard: sanity drains 35% slower. Totems also catch the body's own deaths (bleeding out, organ failure, sepsis),
 * which vanilla's check skips because they bypass invulnerability.
 */
public final class Charms {
	/** Sanity drain while an Echo Shard is worn, as a share of the usual. */
	public static final float ECHO_DRAIN = 0.65f;

	private Charms() {}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer p : server.getPlayerList().getPlayers()) tick(p);
		});
	}

	public static ItemStack charm(Player p) {
		return p.getInventory().getItem(PlayerStorage.CHARM);
	}

	public static boolean wearing(Player p, Item item) {
		return charm(p).is(item);
	}

	/** Multiplier on sanity drain (Vitals). */
	public static float sanityDrain(Player p) {
		return wearing(p, Items.ECHO_SHARD) ? ECHO_DRAIN : 1f;
	}

	private static void tick(ServerPlayer p) {
		// Heart of the Sea: one tick of air back for every two lost underwater
		if (p.isAlive() && (p.tickCount & 1) == 0 && p.isUnderWater() && p.getAirSupply() < p.getMaxAirSupply() && wearing(p, Items.HEART_OF_THE_SEA)) {
			p.setAirSupply(p.getAirSupply() + 1);
		}
	}

	/**
	 * Vanilla's totem check found nothing (or wasn't allowed to look): a totem in the hands, for the body's own deaths
	 * (bleeding out, organs, sepsis ... which bypass invulnerability, so vanilla never checks them), or in the charm
	 * slot fires the same way. True when one did.
	 */
	public static boolean totem(Player p, DamageSource source) {
		boolean body = source.typeHolder().unwrapKey().map(k -> k.identifier().getNamespace().equals("backrooms")).orElse(false);
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && !body) return false;
		if (body) {
			for (net.minecraft.world.InteractionHand hand : net.minecraft.world.InteractionHand.values()) {
				if (fire(p, p.getItemInHand(hand))) return true;
			}
		}
		return fire(p, charm(p));
	}

	private static boolean fire(Player p, ItemStack stack) {
		DeathProtection protection = stack.get(DataComponents.DEATH_PROTECTION);
		if (protection == null) return false;
		ItemStack used = stack.copy();
		stack.shrink(1);
		p.getInventory().setChanged();
		if (p instanceof ServerPlayer sp) {
			sp.awardStat(Stats.ITEM_USED.get(used.getItem()));
			CriteriaTriggers.USED_TOTEM.trigger(sp, used);
			used.causeUseVibration(p, GameEvent.ITEM_INTERACT_FINISH);
		}
		p.setHealth(1.0F);
		protection.applyEffects(used, p);
		p.level().broadcastEntityEvent(p, (byte) 35);
		return true;
	}

	/** A totem fired: mend what would kill the body again at once. */
	public static void revive(ServerPlayer p) {
		if (!Health.active(p)) return;
		Body b = Health.body(p);
		b.blood = Math.max(b.blood, Body.BLOOD_FULL * 0.75f);
		for (int i = 0; i < b.organs.length; i++) b.organs[i] = Math.max(b.organs[i], 40);
		b.sepsis = Math.min(b.sepsis, 30);
		b.transfusing = 0;
		for (Part t : b.parts) {
			t.bleed *= 0.25f;
			t.burn = Math.min(t.burn, 40);
			t.frost = Math.min(t.frost, 40);
		}
		b.conscious = Math.max(b.conscious, 0.6f);
		b.unconscious = false;
		p.setHealth(Math.max(1f, p.getMaxHealth() * b.volume()));
		Health.sync(p);
	}
}
