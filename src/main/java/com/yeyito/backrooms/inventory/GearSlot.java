package com.yeyito.backrooms.inventory;

import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** One of the doll's gear slots: takes a single item from its tag. */
public class GearSlot extends Slot {
	private final TagKey<Item> accepts;
	private final Identifier emptyIcon;

	public GearSlot(Container container, int slot, int x, int y, TagKey<Item> accepts, Identifier emptyIcon) {
		super(container, slot, x, y);
		this.accepts = accepts;
		this.emptyIcon = emptyIcon;
	}

	public boolean accepts(ItemStack stack) {
		return stack.is(accepts);
	}

	@Override
	public boolean mayPlace(ItemStack stack) {
		return accepts(stack);
	}

	@Override
	public int getMaxStackSize() {
		return 1;
	}

	@Override
	public Identifier getNoItemIcon() {
		return emptyIcon;
	}
}
