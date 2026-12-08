package com.yeyito.backrooms.block.level0;

import com.yeyito.backrooms.player.Run;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.redstone.Orientation;
import org.jspecify.annotations.Nullable;

/**
 * The reception's glass front door (world/Level0Landmarks RECEPTION, Level 0's mythical place): it opens by hand onto
 * the daylight, and stepping through it gets you out ({@link Run#escape}: everyone near goes with you), the same
 * ending as the Key to the Exit.
 */
public class FrontDoorBlock extends DoorBlock {
	public static final BlockSetType FRONT = new BlockSetType("backrooms_front", true, false, false,
			BlockSetType.PressurePlateSensitivity.EVERYTHING, SoundType.GLASS,
			SoundEvents.IRON_DOOR_CLOSE, SoundEvents.IRON_DOOR_OPEN, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundEvents.IRON_TRAPDOOR_OPEN,
			SoundEvents.METAL_PRESSURE_PLATE_CLICK_OFF, SoundEvents.METAL_PRESSURE_PLATE_CLICK_ON,
			SoundEvents.STONE_BUTTON_CLICK_OFF, SoundEvents.STONE_BUTTON_CLICK_ON);

	public FrontDoorBlock(Properties properties) {
		super(FRONT, properties);
	}

	@Override
	protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean precise) {
		if (state.getValue(OPEN) && entity instanceof ServerPlayer player && player.isAlive() && !Run.escaped(player)) {
			Run.escape((ServerLevel) level, pos);
		}
	}

	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation, boolean movedByPiston) {}
}
