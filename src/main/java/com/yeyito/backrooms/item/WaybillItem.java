package com.yeyito.backrooms.item;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.entity.Shipment;
import com.yeyito.backrooms.world.Level1;
import java.util.List;
import java.util.Set;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The Shipment's waybill (its mythical drop): the paperwork that came off it, with your name in the consignee box. Held
 * up and read through in Level 1 ({@link #READ} ticks), it delivers whoever holds it, and anyone within
 * {@link #TOGETHER} blocks, to where it is made out to: the dispatch bay, on the hazard paint at the trailer's open
 * doors (Level1Landmarks.dispatchStand()). One use. Anywhere else, or in a world with no dispatch bay, it is only paper.
 */
public final class WaybillItem extends Item {
	/** Ticks spent reading it through before it takes you. */
	public static final int READ = 60;
	/** People this close go with the one holding it. */
	public static final double TOGETHER = 4;

	public static final SoundEvent UNFOLD = sound("item.waybill.unfold");

	public WaybillItem(Item.Properties p) {
		super(p);
	}

	private static SoundEvent sound(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	/** Where it is made out to in this world: {x, feetY, z, yaw}, or null (not Level 1, or no dispatch bay). */
	public static double @Nullable [] destination(Level level) {
		if (!level.dimension().equals(Level1.LEVEL)) return null;
		return Level1.props(((ServerLevel) level).getSeed()).landmarks().dispatchStand();
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		player.startUsingItem(hand);
		player.playSound(UNFOLD, 0.8F, 0.95F + player.getRandom().nextFloat() * 0.1F);
		return InteractionResult.CONSUME;
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity user) {
		return READ;
	}

	@Override
	public ItemUseAnimation getUseAnimation(ItemStack stack) {
		return ItemUseAnimation.TOOT_HORN;
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
		if (!(level instanceof ServerLevel server) || !(user instanceof ServerPlayer holder)) return stack;
		double[] to = destination(server);
		if (to == null) return stack;   // only paper here
		deliver(server, holder, to);
		if (!holder.hasInfiniteMaterials()) stack.shrink(1);
		return stack;
	}

	/** Sends {@code holder} and everyone alive within {@link #TOGETHER} to {@code to}: a thud here, a thud there. */
	public static int deliver(ServerLevel level, ServerPlayer holder, double[] to) {
		Vec3 from = holder.position();
		List<ServerPlayer> going = level.getPlayers(p -> p.isAlive() && !p.isSpectator() && p.position().distanceTo(from) <= TOGETHER);
		level.playSound(null, from.x, from.y, from.z, Shipment.DELIVERED, SoundSource.PLAYERS, 1.5F, 1.0F);
		int n = 0;
		for (ServerPlayer p : going) {
			double ox = p == holder ? 0 : Math.max(-1.5, Math.min(1.5, p.getX() - from.x));
			double oz = p == holder ? 0 : Math.max(-1.5, Math.min(1.5, p.getZ() - from.z));
			p.teleportTo(level, to[0] + ox, to[1], to[2] + oz, Set.of(), (float) to[3], 0, true);
			p.resetFallDistance();
			n++;
		}
		level.playSound(null, to[0], to[1], to[2], Shipment.DELIVERED, SoundSource.PLAYERS, 1.5F, 0.95F);
		return n;
	}
}
