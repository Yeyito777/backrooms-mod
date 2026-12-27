package com.yeyito.backrooms.inventory;

import java.util.List;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.inventory.BeaconMenu;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.inventory.CartographyTableMenu;
import net.minecraft.world.inventory.CrafterMenu;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.inventory.HorseInventoryMenu;
import net.minecraft.world.inventory.LoomMenu;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.NautilusInventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.StonecutterMenu;

import static com.yeyito.backrooms.inventory.DollLayout.*;

/**
 * Workstations in the Containers K1 layout: a furnace, anvil, villager, horse ... opens on the paper doll's screen
 * with its own slots and controls in the Inventory tab's free space (box x INNER_X..INNER_X+INNER_W, y FREE_TOP..
 * FREE_BOTTOM) and your 13 x 3 grid, hotbar, armor and gear where the doll has them. Each station has an origin in
 * the doll box; its slots keep vanilla's arrangement relative to that origin unless {@link #CUSTOM} places them.
 * The client panels (client/inventory/*Panel) draw at the same origins.
 */
public final class StationLayout {
	public enum Kind {
		FURNACE(257, 59), BREWING(286, 58), ENCHANTING(262, 60), ANVIL(255, 52), GRINDSTONE(256, 64), SMITHING(269, 52),
		STONECUTTER(262, 66), LOOM(262, 70), CARTOGRAPHY(265, 56), CRAFTER(265, 58), BEACON(279, 49), MERCHANT(247, 42),
		MOUNT(265, 58);

		public final int ox, oy;

		Kind(int ox, int oy) {
			this.ox = ox;
			this.oy = oy;
		}
	}

	/** Stonecutter: input, result (local). Recipe grid 6 x 4 cells of 18 at (30, 0), scrollbar at (142, 0). */
	public static final int[][] STONECUTTER = {{0, 27}, {164, 27}};
	/** Loom: banner, dye, pattern, result (local). Pattern grid 6 x 4 cells of 16 at (44, 0), scrollbar (144, 0), banner at (160, 0). */
	public static final int[][] LOOM = {{0, 10}, {20, 10}, {10, 32}, {162, 48}};
	/** Beacon: the payment slot (local). Power buttons and Done / Cancel are drawn by the client. */
	public static final int[][] BEACON = {{14, 86}};
	/** Villager: two payments and the result (local), right of the trade list. */
	public static final int[][] MERCHANT = {{112, 58}, {138, 58}, {194, 58}};

	private static final java.util.Map<Kind, int[][]> CUSTOM = java.util.Map.of(Kind.STONECUTTER, STONECUTTER, Kind.LOOM, LOOM,
			Kind.BEACON, BEACON, Kind.MERCHANT, MERCHANT);

	private StationLayout() {}

	public static @org.jspecify.annotations.Nullable Kind kind(AbstractContainerMenu menu) {
		if (menu instanceof AbstractFurnaceMenu) return Kind.FURNACE;
		if (menu instanceof BrewingStandMenu) return Kind.BREWING;
		if (menu instanceof EnchantmentMenu) return Kind.ENCHANTING;
		if (menu instanceof net.minecraft.world.inventory.AnvilMenu) return Kind.ANVIL;
		if (menu instanceof net.minecraft.world.inventory.SmithingMenu) return Kind.SMITHING;
		if (menu instanceof GrindstoneMenu) return Kind.GRINDSTONE;
		if (menu instanceof StonecutterMenu) return Kind.STONECUTTER;
		if (menu instanceof LoomMenu) return Kind.LOOM;
		if (menu instanceof CartographyTableMenu) return Kind.CARTOGRAPHY;
		if (menu instanceof CrafterMenu) return Kind.CRAFTER;
		if (menu instanceof BeaconMenu) return Kind.BEACON;
		if (menu instanceof MerchantMenu) return Kind.MERCHANT;
		if (menu instanceof HorseInventoryMenu || menu instanceof NautilusInventoryMenu) return Kind.MOUNT;
		return null;
	}

	/** Called at the end of each station menu's constructor (StationMenusMixin), on both sides. */
	public static void apply(Object self, net.minecraft.world.Container container) {
		if (self instanceof AbstractContainerMenu menu && container instanceof Inventory inv) apply(menu, inv);
	}

	public static void apply(AbstractContainerMenu menu, Inventory inv) {
		Kind kind = kind(menu);
		if (kind == null) return;
		List<Slot> own = menu.slots.stream().filter(s -> s.container != inv).toList();
		int[][] custom = CUSTOM.get(kind);
		for (int i = 0; i < own.size(); i++) {
			Slot s = own.get(i);
			if (custom != null && i < custom.length) StorageLayout.place(s, kind.ox + custom[i][0], kind.oy + custom[i][1]);
			else StorageLayout.place(s, kind.ox + s.x, kind.oy + s.y);
		}
		StorageLayout.player(menu, inv);
	}

	public static boolean isStation(AbstractContainerMenu menu) {
		return kind(menu) != null;
	}

	/** Only these leading slots live in the open menu. The rest are previews, player slots or stored in the world. */
	public static int temporaryInputs(AbstractContainerMenu menu) {
		return switch (kind(menu)) {
			case BEACON, STONECUTTER -> 1;
			case ENCHANTING, ANVIL, GRINDSTONE, CARTOGRAPHY, MERCHANT -> 2;
			case LOOM, SMITHING -> 3;
			case FURNACE, BREWING, CRAFTER, MOUNT -> 0;
			case null -> 0;
		};
	}

	/** Slots this layout appended after vanilla's (your extra grid columns, armor, offhand, gear). */
	public static boolean isAppended(Slot s, Inventory inv) {
		return s.container == inv && s.getContainerSlot() >= 36;
	}
}
