package com.yeyito.backrooms.block.level0;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.ContainerUser;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.ContainerOpenersCounter;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The inventory behind Level 0's crates, boxes, filing cabinets and fridges: a vanilla ChestMenu of the block's row count
 * (StorageMenusMixin gives it the mod's layout), loot-table ready, with the block's own open/close sounds. Blocks
 * with an {@code open} property (the filing cabinet, the fridges) show it while someone has it open, like the barrel.
 */
public class StorageBlockEntity extends RandomizableContainerBlockEntity {
	private NonNullList<ItemStack> items;
	private final ContainerOpenersCounter openersCounter = new ContainerOpenersCounter() {
		@Override
		protected void onOpen(final Level level, final BlockPos pos, final BlockState state) {
			playSound(state, block(state).openSound());
			setOpen(state, true);
		}

		@Override
		protected void onClose(final Level level, final BlockPos pos, final BlockState state) {
			playSound(state, block(state).closeSound());
			setOpen(state, false);
		}

		@Override
		protected void openerCountChanged(final Level level, final BlockPos pos, final BlockState state, final int previous, final int current) {}

		@Override
		public boolean isOwnContainer(final Player player) {
			return player.containerMenu instanceof ChestMenu menu && menu.getContainer() == StorageBlockEntity.this;
		}
	};

	public StorageBlockEntity(BlockPos pos, BlockState state) {
		super(Level0Storage.STORAGE, pos, state);
		this.items = NonNullList.withSize(rows() * 9, ItemStack.EMPTY);
	}

	private static StorageBlock block(BlockState state) {
		return (StorageBlock) state.getBlock();
	}

	private int rows() {
		return getBlockState().getBlock() instanceof StorageBlock b ? b.rows() : 3;
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		if (!trySaveLootTable(output)) {
			ContainerHelper.saveAllItems(output, items);
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		items = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
		if (!tryLoadLootTable(input)) {
			ContainerHelper.loadAllItems(input, items);
		}
	}

	@Override
	public int getContainerSize() {
		return rows() * 9;
	}

	@Override
	protected NonNullList<ItemStack> getItems() {
		return items;
	}

	@Override
	protected void setItems(NonNullList<ItemStack> items) {
		this.items = items;
	}

	@Override
	protected Component getDefaultName() {
		return getBlockState().getBlock().getName();
	}

	@Override
	protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
		int rows = rows();
		MenuType<?> type = switch (rows) {
			case 1 -> MenuType.GENERIC_9x1;
			case 2 -> MenuType.GENERIC_9x2;
			case 4 -> MenuType.GENERIC_9x4;
			case 5 -> MenuType.GENERIC_9x5;
			case 6 -> MenuType.GENERIC_9x6;
			default -> MenuType.GENERIC_9x3;
		};
		return new ChestMenu(type, containerId, inventory, this, rows);
	}

	@Override
	public void startOpen(ContainerUser user) {
		if (!remove && !user.getLivingEntity().isSpectator()) {
			openersCounter.incrementOpeners(user.getLivingEntity(), getLevel(), getBlockPos(), getBlockState(), user.getContainerInteractionRange());
		}
	}

	@Override
	public void stopOpen(ContainerUser user) {
		if (!remove && !user.getLivingEntity().isSpectator()) {
			openersCounter.decrementOpeners(user.getLivingEntity(), getLevel(), getBlockPos(), getBlockState());
		}
	}

	@Override
	public List<ContainerUser> getEntitiesWithContainerOpen() {
		return openersCounter.getEntitiesWithContainerOpen(getLevel(), getBlockPos());
	}

	public void recheckOpen() {
		if (!remove) {
			openersCounter.recheckOpeners(getLevel(), getBlockPos(), getBlockState());
		}
	}

	private void setOpen(BlockState state, boolean open) {
		if (state.hasProperty(BlockStateProperties.OPEN) && level != null) {
			level.setBlockAndUpdate(getBlockPos(), state.setValue(BlockStateProperties.OPEN, open));
		}
	}

	private void playSound(BlockState state, SoundEvent event) {
		if (level == null) return;
		StorageBlock b = block(state);
		level.playSound(null, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, event, SoundSource.BLOCKS,
				0.5F, b.soundPitch() + level.getRandom().nextFloat() * 0.1F);
	}
}
