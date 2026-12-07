package com.yeyito.backrooms.inventory;

import com.yeyito.backrooms.mixin.AbstractContainerMenuInvoker;
import com.yeyito.backrooms.mixin.SlotAccessor;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ArmorSlot;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import static com.yeyito.backrooms.inventory.DollLayout.*;
import static com.yeyito.backrooms.inventory.PlayerStorage.*;

/**
 * Containers K1 (design/containers/K1-free-space.png): storage menus (chests, barrels, shulker boxes, dispensers,
 * hoppers) laid out like the paper doll's Inventory tab. The container's grid sits in the free space right above
 * your 13 x 3 grid, bottom-aligned and centred, in its own width (13 for Backrooms containers). Your extra grid
 * columns, armor, offhand and gear slots are appended after vanilla's slots, so vanilla indices don't move.
 */
public final class StorageLayout {
	/** The container grid's last row ends here; the divider sits between it and your grid. */
	public static final int CONTAINER_BOTTOM = GRID_Y - 20, DIVIDER_Y = GRID_Y - 11;
	private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	private static final Identifier[] ARMOR_ICONS = {InventoryMenu.EMPTY_ARMOR_SLOT_HELMET, InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE,
			InventoryMenu.EMPTY_ARMOR_SLOT_LEGGINGS, InventoryMenu.EMPTY_ARMOR_SLOT_BOOTS};

	private StorageLayout() {}

	public static void apply(AbstractContainerMenu menu, Inventory inv) {
		List<Slot> container = new ArrayList<>();
		TreeSet<Integer> columns = new TreeSet<>();
		for (Slot s : menu.slots) {
			if (s.container != inv) {
				container.add(s);
				columns.add(s.x);
			}
		}
		int cols = Math.max(1, Math.min(COLUMNS, columns.size())), rows = (container.size() + cols - 1) / cols;
		int x0 = GRID_X + (COLUMNS - cols) * 9, y0 = CONTAINER_BOTTOM - rows * 18;
		for (int i = 0; i < container.size(); i++) place(container.get(i), x0 + i % cols * 18, y0 + i / cols * 18);
		player(menu, inv);
	}

	/** Free-space band of the Inventory tab above the divider, and the workbench's grid in it (design/tools/crafting.py). */
	public static final int FREE_TOP = INNER_Y, FREE_BOTTOM = GRID_Y - 8;
	public static final int BENCH_X = INNER_X + INNER_W - 80, BENCH_Y = FREE_TOP + (FREE_BOTTOM - FREE_TOP - 76) / 2;

	/** Crafting C1 v2: the 3x3 grid on the right of the free space; the result slot is never shown (Craft button). */
	public static void applyWorkbench(AbstractContainerMenu menu, Inventory inv) {
		place(menu.slots.get(0), HIDDEN, HIDDEN);
		for (int i = 0; i < 9; i++) place(menu.slots.get(1 + i), BENCH_X + i % 3 * 18, BENCH_Y + i / 3 * 18);
		player(menu, inv);
	}

	/** Your grid and hotbar where the paper doll has them, then the appended extra columns, armor, offhand and gear. */
	private static void player(AbstractContainerMenu menu, Inventory inv) {
		for (Slot s : menu.slots) {
			if (s.container != inv) continue;
			int k = s.getContainerSlot();
			if (k < 9) place(s, HOTBAR_X + k * 18, HOTBAR_Y);
			else place(s, GRID_X + (k - 9) % 9 * 18, GRID_Y + (k - 9) / 9 * 18);
		}
		AbstractContainerMenuInvoker add = (AbstractContainerMenuInvoker) menu;
		for (int row = 0; row < ROWS; row++) {
			for (int c = 0; c < 4; c++) add.backrooms$addSlot(new Slot(inv, EXTRA_START + row * 4 + c, GRID_X + (9 + c) * 18, GRID_Y + row * 18));
		}
		Player owner = inv.player;
		for (int i = 0; i < 4; i++) {
			add.backrooms$addSlot(new ArmorSlot(inv, owner, ARMOR[i], 39 - i, ARMOR_X, GEAR_Y + i * GEAR_STEP, ARMOR_ICONS[i]));
		}
		add.backrooms$addSlot(new Slot(inv, 40, GEAR_X, GEAR_Y) {
			@Override
			public void setByPlayer(ItemStack stack, ItemStack previous) {
				owner.onEquipItem(EquipmentSlot.OFFHAND, previous, stack);
				super.setByPlayer(stack, previous);
			}

			@Override
			public Identifier getNoItemIcon() {
				return InventoryMenu.EMPTY_ARMOR_SLOT_SHIELD;
			}
		});
		add.backrooms$addSlot(new GearSlot(inv, LIGHT, GEAR_X, GEAR_Y + GEAR_STEP, Gear.LIGHT, Gear.LIGHT_ICON));
		add.backrooms$addSlot(new GearSlot(inv, BACKPACK, GEAR_X, GEAR_Y + 2 * GEAR_STEP, Gear.BACKPACK, Gear.BACKPACK_ICON));
		add.backrooms$addSlot(new GearSlot(inv, CHARM, GEAR_X, GEAR_Y + 3 * GEAR_STEP, Gear.CHARM, Gear.CHARM_ICON));
	}

	private static void place(Slot s, int x, int y) {
		((SlotAccessor) s).backrooms$setX(x);
		((SlotAccessor) s).backrooms$setY(y);
	}

	private static boolean isStorage(Slot s, Inventory inv) {
		if (s.container != inv) return false;
		int k = s.getContainerSlot();
		return k < 36 || (k >= EXTRA_START && k < EXTRA_START + EXTRA_MAIN);
	}

	/** Shift-click: container -> your grid, then the hotbar; your grid/hotbar -> container; armor and gear -> your grid. */
	public static ItemStack quickMove(AbstractContainerMenu menu, Player player, int index) {
		Slot slot = menu.slots.get(index);
		if (!slot.hasItem()) return ItemStack.EMPTY;
		Inventory inv = player.getInventory();
		ItemStack stack = slot.getItem(), before = stack.copy();
		boolean moved;
		if (slot.container != inv) {
			moved = moveInto(menu, stack, inv, true);
		} else if (isStorage(slot, inv)) {
			moved = false;
			for (int i = 0; i < menu.slots.size() && !stack.isEmpty(); ) {
				if (menu.slots.get(i).container == inv) { i++; continue; }
				int end = i;
				while (end < menu.slots.size() && menu.slots.get(end).container != inv) end++;
				moved |= ((AbstractContainerMenuInvoker) menu).backrooms$moveItemStackTo(stack, i, end, false);
				i = end;
			}
		} else {
			moved = moveInto(menu, stack, inv, true);
		}
		if (!moved) return ItemStack.EMPTY;
		if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY, before);
		else slot.setChanged();
		if (stack.getCount() == before.getCount()) return ItemStack.EMPTY;
		slot.onTake(player, stack);
		return before;
	}

	/** Top up matching stacks anywhere you carry them, then fill your 13 x 3 grid (vanilla rows, then the extra columns), then the hotbar. */
	private static boolean moveInto(AbstractContainerMenu menu, ItemStack stack, Inventory inv, boolean hotbarLast) {
		boolean moved = false;
		for (Slot s : menu.slots) {
			if (stack.isEmpty()) break;
			if (!isStorage(s, inv) || !s.hasItem() || !ItemStack.isSameItemSameComponents(stack, s.getItem())) continue;
			ItemStack target = s.getItem();
			int room = s.getMaxStackSize(target) - target.getCount();
			if (room <= 0) continue;
			int n = Math.min(room, stack.getCount());
			target.grow(n);
			stack.shrink(n);
			s.setChanged();
			moved = true;
		}
		moved |= moveRange(menu, stack, inv, 9, 36);
		moved |= moveRange(menu, stack, inv, EXTRA_START, EXTRA_START + EXTRA_MAIN);
		if (hotbarLast) moved |= moveRange(menu, stack, inv, 0, 9);
		return moved;
	}

	/** Menu slots showing inventory slots [from, to) are contiguous in every storage menu; move into that run. */
	private static boolean moveRange(AbstractContainerMenu menu, ItemStack stack, Inventory inv, int from, int to) {
		if (stack.isEmpty()) return false;
		int start = -1, end = -1;
		for (Slot s : menu.slots) {
			if (s.container == inv && s.getContainerSlot() >= from && s.getContainerSlot() < to) {
				if (start < 0) start = s.index;
				end = s.index + 1;
			}
		}
		return start >= 0 && ((AbstractContainerMenuInvoker) menu).backrooms$moveItemStackTo(stack, start, end, false);
	}
}
