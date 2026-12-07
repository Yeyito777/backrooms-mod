package com.yeyito.backrooms.health;

import java.util.function.BiConsumer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * A medical item. Used from the hotbar: drugs and blood bags act at once; the rest open the Health tab on the
 * worst part (the client sets {@link #openHealth}) with this item ready, as if dragged onto it.
 */
public class MedicalItem extends Item {
	/** Client hook: open the Health tab for this player with this stack (set by the client initializer). */
	public static BiConsumer<Player, ItemStack> openHealth = (p, s) -> {};

	public MedicalItem(Properties props) {
		super(props);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		int action = Treatment.action(stack);
		if (!Health.active(player)) return InteractionResult.PASS;
		if (Treatment.bodyWide(action)) {
			if (player instanceof ServerPlayer sp) Treatment.useBodyWide(sp, stack);
			return InteractionResult.SUCCESS;
		}
		if (level.isClientSide()) openHealth.accept(player, stack);
		return InteractionResult.SUCCESS;
	}
}
