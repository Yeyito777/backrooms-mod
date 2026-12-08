package com.yeyito.backrooms.block.level1;

import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Power;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * A drinks machine two blocks tall. It runs on its district's power ({@link #LIT}, a {@link Level1Power.Follower}): lit,
 * its front glows and a press on it drops a drink into the tray (water mostly, an energy drink, now and then almond
 * water) until its {@link #STOCK} runs out; dark, a press is a dull thump. Bolted down, it can't be broken.
 */
public class VendingMachineBlock extends HorizontalDirectionalBlock implements Level1Power.Follower {
	public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	public static final IntegerProperty STOCK = IntegerProperty.create("stock", 0, 4);
	public static final int LIGHT = 9;
	private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Block.box(0, 0, 2, 16, 16, 16));

	public VendingMachineBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HALF, DoubleBlockHalf.LOWER)
				.setValue(LIT, false).setValue(STOCK, 3));
	}

	public static int light(BlockState s) {
		return s.getValue(LIT) ? LIGHT : 0;
	}

	/** The lower half of the machine at {@code pos}. */
	public static BlockPos base(BlockPos pos, BlockState s) {
		return s.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level instanceof ServerLevel server) press(server, base(pos, state));
		return InteractionResult.SUCCESS;
	}

	/** A press on the machine whose lower half is at {@code base}: a drink if it's lit and stocked. Returns the drink. */
	public static @Nullable ItemStack press(ServerLevel level, BlockPos base) {
		BlockState s = level.getBlockState(base);
		if (!(s.getBlock() instanceof VendingMachineBlock)) return null;
		if (!s.getValue(LIT)) {
			level.playSound(null, base, Level1Things.VENDING_THUMP, SoundSource.BLOCKS, 0.8F, 0.9F);
			return null;
		}
		int stock = s.getValue(STOCK);
		if (stock == 0) {
			level.playSound(null, base, Level1Things.VENDING_EMPTY, SoundSource.BLOCKS, 0.7F, 1.0F);
			return null;
		}
		setBoth(level, base, s.setValue(STOCK, stock - 1));
		RandomSource r = level.getRandom();
		double roll = r.nextDouble();
		Item drink = roll < 0.55 ? BackroomsItems.BOTTLED_WATER : roll < 0.88 ? BackroomsItems.ENERGY_DRINK : BackroomsItems.ALMOND_WATER;
		ItemStack out = new ItemStack(drink);
		Direction f = s.getValue(FACING);
		Vec3 tray = Vec3.atBottomCenterOf(base).add(f.getStepX() * 0.6, 0.25, f.getStepZ() * 0.6);
		ItemEntity e = new ItemEntity(level, tray.x, tray.y, tray.z, out.copy());
		e.setDeltaMovement(f.getStepX() * 0.08, 0.05, f.getStepZ() * 0.08);
		level.addFreshEntity(e);
		level.playSound(null, base, Level1Things.VENDING_DISPENSE, SoundSource.BLOCKS, 1.0F, 0.95F + r.nextFloat() * 0.1F);
		return out;
	}

	private static void setBoth(ServerLevel level, BlockPos base, BlockState lower) {
		level.setBlock(base, lower.setValue(HALF, DoubleBlockHalf.LOWER), Block.UPDATE_ALL);
		BlockState up = level.getBlockState(base.above());
		if (up.getBlock() instanceof VendingMachineBlock) {
			level.setBlock(base.above(), lower.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
		}
	}

	@Override
	public void follow(ServerLevel level, BlockPos pos, BlockState state, boolean power) {
		if (state.getValue(LIT) == power) return;
		level.setBlock(pos, state.setValue(LIT, power), Block.UPDATE_ALL);
		if (power && state.getValue(HALF) == DoubleBlockHalf.LOWER) {
			level.playSound(null, pos, Level1Things.VENDING_HUM, SoundSource.BLOCKS, 0.6F, 1.0F);
		}
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		boolean power = level.dimension() == Level1.LEVEL && Level1Power.get(level).powered(level, pos.getX(), pos.getZ());
		follow(level, pos, state, power);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (state.getValue(LIT) && state.getValue(HALF) == DoubleBlockHalf.LOWER && random.nextInt(80) == 0) {
			level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, Level1Things.VENDING_HUM, SoundSource.BLOCKS,
					0.3F, 0.95F + random.nextFloat() * 0.1F, false);
		}
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPES.get(state.getValue(FACING));
	}

	@Override
	public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockPos pos = context.getClickedPos();
		if (pos.getY() >= context.getLevel().getMaxY() || !context.getLevel().getBlockState(pos.above()).canBeReplaced(context)) return null;
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
		level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
		if (level instanceof ServerLevel s) {
			s.scheduleTick(pos, this, 1);
			s.scheduleTick(pos.above(), this, 1);
		}
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, HALF, LIT, STOCK);
	}
}
