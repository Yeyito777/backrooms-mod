package com.yeyito.backrooms.curio;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.inventory.PlayerStorage;
import com.yeyito.backrooms.item.BackroomsItems;
import java.util.Optional;
import java.util.function.BiFunction;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.level.Level;

/**
 * The Crafting Backpack (a backpack strapped to a crafting table): worn in the Backpack slot it holds nothing, but
 * your inventory opens as a workbench (Crafting C1 v2 in the Inventory tab's free space), wherever you are. It is a
 * real crafting-table menu bound to you instead of a block ({@link Access}): it stays valid while the pack is worn
 * (CraftingPackMixin), and closing it hands the grid back like a table does. The inventory key asks the server to
 * open it ({@link Open}); the server checks the pack is worn.
 */
public final class CraftingPack {
	public record Open() implements CustomPacketPayload {
		public static final Type<Open> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "crafting_pack_open"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Open> CODEC = StreamCodec.unit(new Open());

		@Override
		public Type<Open> type() {
			return TYPE;
		}
	}

	/** A crafting menu's level access that follows its player rather than a table. */
	public record Access(Player player) implements ContainerLevelAccess {
		@Override
		public <T> Optional<T> evaluate(BiFunction<Level, BlockPos, T> action) {
			return Optional.of(action.apply(player.level(), player.blockPosition()));
		}
	}

	private CraftingPack() {}

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(Open.TYPE, Open.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Open.TYPE, (payload, context) -> open(context.player()));
	}

	public static boolean worn(Player p) {
		return p.getInventory().getItem(PlayerStorage.BACKPACK).is(BackroomsItems.CRAFTING_BACKPACK);
	}

	public static void open(ServerPlayer p) {
		if (!worn(p) || p.containerMenu != p.inventoryMenu || p.isSpectator()) return;
		p.openMenu(new SimpleMenuProvider((id, inv, who) -> new CraftingMenu(id, inv, new Access(who)),
				Component.translatable("item.backrooms.crafting_backpack")));
	}
}
