package com.yeyito.backrooms.item;

import com.yeyito.backrooms.codex.Codex;
import java.util.function.Consumer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** A note found in Level 0. Using it opens the Codex on its page (the text lives there once found). */
public final class NoteItem extends Item {
	/** Set by the client: opens the Codex on this note. */
	public static Consumer<ItemStack> reader = stack -> {};

	public NoteItem(Item.Properties p) {
		super(p);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level.isClientSide()) reader.accept(stack);
		else Codex.unlock(player, Codex.NOTES + "/" + Codex.noteOf(player, stack));
		return InteractionResult.SUCCESS;
	}
}
