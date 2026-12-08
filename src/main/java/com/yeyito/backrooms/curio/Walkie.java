package com.yeyito.backrooms.curio;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.item.BackroomsItems;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * The Walkie-Talkie: a creature detector. Carried in the hotbar or the offhand it hisses static that rises as a hostile
 * creature comes within {@link #RANGE} blocks, louder and more broken the closer it is (client: WalkieFx; held in
 * hand, people near you hear it too). Now and then a garbled voice comes through, for everyone near. Using it keys
 * the radio: a chirp you and everyone near you hear, and every other carried walkie on the level chirps back.
 */
public final class Walkie {
	public static final int RANGE = 24;
	/** Chance per second a carried radio catches a voice. */
	private static final float VOICE_CHANCE = 1f / 150;
	public static final SoundEvent STATIC = sound("item.walkie_talkie.static");
	public static final SoundEvent CRACKLE = sound("item.walkie_talkie.crackle");
	public static final SoundEvent HISS = sound("item.walkie_talkie.hiss");
	public static final SoundEvent VOICE = sound("item.walkie_talkie.voice");
	public static final SoundEvent KEY = sound("item.walkie_talkie.key");

	private Walkie() {}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				if ((p.tickCount + p.getId()) % 20 != 0 || !p.isAlive() || p.isSpectator() || !carried(p)) continue;
				if (p.getRandom().nextFloat() < VOICE_CHANCE) voice(p);
			}
		});
	}

	/** A walkie in the hotbar or the offhand. */
	public static boolean carried(Player p) {
		Inventory inv = p.getInventory();
		for (int i = 0; i < Inventory.getSelectionSize(); i++) if (inv.getItem(i).is(BackroomsItems.WALKIE_TALKIE)) return true;
		return p.getOffhandItem().is(BackroomsItems.WALKIE_TALKIE);
	}

	public static boolean held(Player p) {
		return p.getMainHandItem().is(BackroomsItems.WALKIE_TALKIE) || p.getOffhandItem().is(BackroomsItems.WALKIE_TALKIE);
	}

	/** 0 when nothing hostile is within RANGE of {@code at}, rising to 1 as the nearest one reaches it. */
	public static float signal(Level level, Entity at) {
		double best = RANGE * RANGE;
		boolean any = false;
		for (Entity e : level.getEntities(at, at.getBoundingBox().inflate(RANGE), e -> e instanceof Enemy && e.isAlive()
				&& !(e instanceof com.yeyito.backrooms.entity.Lookalike l && l.away()))) {
			double d = e.distanceToSqr(at);
			if (d < best) {
				best = d;
				any = true;
			}
		}
		if (!any) return 0f;
		float near = 1f - (float) Math.sqrt(best) / RANGE;
		return Math.max(0f, Math.min(1f, near));
	}

	public static void voice(ServerPlayer p) {
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), VOICE, SoundSource.PLAYERS, 0.7F, 0.9F + p.getRandom().nextFloat() * 0.2F);
	}

	private static SoundEvent sound(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	public static class WalkieItem extends Item {
		public WalkieItem(Properties props) {
			super(props);
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			ItemStack stack = player.getItemInHand(hand);
			if (player instanceof ServerPlayer sp) {
				level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), KEY, SoundSource.PLAYERS, 0.8F, 1.0F);
				for (ServerPlayer other : sp.level().players()) {
					if (other != sp && other.isAlive() && carried(other)) {
						level.playSound(null, other.getX(), other.getY(), other.getZ(), KEY, SoundSource.PLAYERS, 0.8F, 0.94F);
					}
				}
			}
			player.getCooldowns().addCooldown(stack, 20);
			return InteractionResult.SUCCESS;
		}
	}
}
