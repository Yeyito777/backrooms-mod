package com.yeyito.backrooms.curio;

import com.yeyito.backrooms.inventory.DollLayout;
import com.yeyito.backrooms.inventory.PlayerStorage;
import com.yeyito.backrooms.inventory.StorageLayout;
import com.yeyito.backrooms.item.BackroomsItems;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

/**
 * The Backpack in the doll's Backpack slot carries {@link #SIZE} more stacks: a 13 x {@link #ROWS} grid that fills the
 * Inventory tab's free space while it is worn (where K1 puts a container's grid, bottom-aligned over the divider).
 * The items live on the backpack itself (its container component, removed again when it is emptied), so taking it
 * off, dropping it or handing it over keeps them inside. Bundles worn there keep vanilla's behaviour; backpacks and
 * shulker boxes don't go inside one. Container and workstation screens have their own grid in that space, so the
 * backpack shows only in your own inventory.
 */
public final class Backpack {
	public static final int COLUMNS = PlayerStorage.COLUMNS, ROWS = 7, SIZE = COLUMNS * ROWS;
	public static final int X = DollLayout.GRID_X, Y = StorageLayout.CONTAINER_BOTTOM - ROWS * 18;

	private Backpack() {}

	public static boolean isBackpack(ItemStack s) {
		return s.is(BackroomsItems.BACKPACK);
	}

	/** The worn backpack's grid is in this menu and showing. */
	public static boolean shown(AbstractContainerMenu menu) {
		for (Slot s : menu.slots) if (s instanceof PackSlot) return s.isActive();
		return false;
	}

	/** Adds the backpack grid's slots to a menu (after everything else, so no index moves). */
	public static void addSlots(Inventory inv, java.util.function.Consumer<Slot> add) {
		Worn worn = new Worn(inv);
		for (int i = 0; i < SIZE; i++) add.accept(new PackSlot(worn, i, X + i % COLUMNS * 18, Y + i / COLUMNS * 18));
	}

	/** The worn backpack's contents as a container, read from and written back to its component. */
	public static final class Worn implements Container {
		private final Inventory inv;
		private final NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
		private ItemStack loaded = ItemStack.EMPTY;
		private ItemContainerContents loadedContents;

		public Worn(Inventory inv) {
			this.inv = inv;
		}

		public boolean worn() {
			return isBackpack(inv.getItem(PlayerStorage.BACKPACK));
		}

		/** Follows the backpack slot: another stack (or new contents from elsewhere) reloads the grid. */
		private void sync() {
			ItemStack w = inv.getItem(PlayerStorage.BACKPACK);
			if (w == loaded && (!isBackpack(w) || w.get(DataComponents.CONTAINER) == loadedContents)) return;
			for (int i = 0; i < SIZE; i++) items.set(i, ItemStack.EMPTY);
			loaded = w;
			loadedContents = isBackpack(w) ? w.get(DataComponents.CONTAINER) : null;
			if (loadedContents != null) loadedContents.copyInto(items);
		}

		@Override
		public int getContainerSize() {
			return SIZE;
		}

		@Override
		public boolean isEmpty() {
			sync();
			for (ItemStack s : items) if (!s.isEmpty()) return false;
			return true;
		}

		@Override
		public ItemStack getItem(int slot) {
			sync();
			return items.get(slot);
		}

		@Override
		public ItemStack removeItem(int slot, int count) {
			sync();
			ItemStack out = ContainerHelper.removeItem(items, slot, count);
			if (!out.isEmpty()) setChanged();
			return out;
		}

		@Override
		public ItemStack removeItemNoUpdate(int slot) {
			sync();
			ItemStack out = ContainerHelper.takeItem(items, slot);
			setChanged();
			return out;
		}

		@Override
		public void setItem(int slot, ItemStack stack) {
			sync();
			items.set(slot, stack);
			setChanged();
		}

		@Override
		public void setChanged() {
			ItemStack w = inv.getItem(PlayerStorage.BACKPACK);
			if (w != loaded || !isBackpack(w)) return;
			boolean empty = true;
			for (ItemStack s : items) if (!s.isEmpty()) empty = false;
			// an emptied backpack carries no component, so it matches recipes that want an empty one (Crafting Backpack)
			loadedContents = empty ? null : ItemContainerContents.fromItems(items);
			if (empty) w.remove(DataComponents.CONTAINER);
			else w.set(DataComponents.CONTAINER, loadedContents);
			inv.setChanged();
		}

		@Override
		public boolean stillValid(Player player) {
			return true;
		}

		@Override
		public void clearContent() {
			sync();
			for (int i = 0; i < SIZE; i++) items.set(i, ItemStack.EMPTY);
			setChanged();
		}
	}

	/** One slot of the grid: there and usable only while a backpack is worn. */
	public static final class PackSlot extends Slot {
		private final Worn worn;

		PackSlot(Worn worn, int index, int x, int y) {
			super(worn, index, x, y);
			this.worn = worn;
		}

		@Override
		public boolean isActive() {
			return worn.worn();
		}

		@Override
		public boolean mayPlace(ItemStack stack) {
			return worn.worn() && !isBackpack(stack) && stack.getItem().canFitInsideContainerItems();
		}

		@Override
		public boolean mayPickup(Player player) {
			return worn.worn();
		}
	}
}
