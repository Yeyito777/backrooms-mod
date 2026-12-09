package com.yeyito.backrooms.block.level1;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.entity.ShipmentData;
import com.yeyito.backrooms.item.BackroomsItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The fresh bolt seal on the Shipment's container doors (ShipmentData): a steel bolt through the lock rod's handle, a
 * yellow plastic barrel on it and a numbered tag. Pulled at three times (or once with a crowbar), it snaps, and the doors
 * open. It hangs outside the doors: {@link #FACING} points out, away from them. No item: it is only ever on that door.
 */
public final class BoltSealBlock extends MountedBlock {
	public static final Block BLOCK = register();

	public BoltSealBlock(Properties p) {
		super(Block.box(6, 4, 13, 10, 12, 16), p);
	}

	private static Block register() {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "bolt_seal");
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, id);
		return Registry.register(BuiltInRegistries.BLOCK, key, new BoltSealBlock(Properties.of().mapColor(MapColor.COLOR_YELLOW)
				.sound(SoundType.METAL).strength(-1.0F, 3600000.0F).noLootTable().noCollision().noOcclusion()
				.pushReaction(PushReaction.IMMOVEABLE).setId(key)));
	}

	public static void init() {}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		return pull(level, player, ItemStack.EMPTY);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		return pull(level, player, stack);
	}

	private static InteractionResult pull(Level level, Player player, ItemStack held) {
		if (player.isSpectator()) return InteractionResult.PASS;
		if (level instanceof ServerLevel server && player instanceof ServerPlayer sp) {
			ShipmentData.get(server).tug(server, sp, held.is(BackroomsItems.CROWBAR));
		}
		return InteractionResult.SUCCESS;
	}
}
