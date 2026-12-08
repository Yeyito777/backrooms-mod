package com.yeyito.backrooms.block.level1;

import com.yeyito.backrooms.block.level0.StorageBlock;
import com.yeyito.backrooms.item.Level1Items;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A steel-mesh tool locker, padlocked ({@link #LOCKED}): you can see what's inside and can't get at it. Bolt cutters
 * snip the padlock and it opens like any container (loot: Level1Loot's TOOL_CAGE, the level's best tools). Locked, it
 * only rattles. Bolted to the floor: it can't be broken.
 */
public class ToolCageBlock extends StorageBlock {
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	public static final BooleanProperty LOCKED = BooleanProperty.create("locked");
	private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Block.box(1, 0, 4, 15, 16, 16));

	public ToolCageBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LOCKED, true));
	}

	@Override
	public int rows() { return 2; }

	@Override
	public SoundEvent openSound() { return SoundEvents.IRON_TRAPDOOR_OPEN; }

	@Override
	public SoundEvent closeSound() { return SoundEvents.IRON_TRAPDOOR_CLOSE; }

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
			BlockHitResult hit) {
		if (!state.getValue(LOCKED) || !stack.is(Level1Items.BOLT_CUTTERS)) return InteractionResult.TRY_WITH_EMPTY_HAND;
		if (level instanceof ServerLevel server) cut(server, pos, state, player, stack, hand);
		return InteractionResult.SUCCESS;
	}

	/** Snips the padlock: the cage opens from now on. */
	public static void cut(ServerLevel level, BlockPos pos, BlockState state, Player player, ItemStack cutters, InteractionHand hand) {
		level.setBlock(pos, state.setValue(LOCKED, false), Block.UPDATE_ALL);
		level.playSound(null, pos, Level1Items.CUTTERS_SNAP, SoundSource.BLOCKS, 1.0F, 0.9F + level.getRandom().nextFloat() * 0.2F);
		Vec3 c = Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(state.getValue(FACING).getUnitVec3i()).scale(0.5));
		level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, Items.IRON_NUGGET), c.x, c.y, c.z, 6, 0.1, 0.1, 0.1, 0.05);
		if (player != null) cutters.hurtAndBreak(1, player, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (state.getValue(LOCKED)) {
			if (level instanceof ServerLevel server) server.playSound(null, pos, Level1Things.CAGE_RATTLE, SoundSource.BLOCKS, 0.9F,
					0.9F + level.getRandom().nextFloat() * 0.2F);
			return InteractionResult.SUCCESS;
		}
		return super.useWithoutItem(state, level, pos, player, hit);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPES.get(state.getValue(FACING));
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, LOCKED);
	}
}
