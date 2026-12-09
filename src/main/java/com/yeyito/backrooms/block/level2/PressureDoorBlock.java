package com.yeyito.backrooms.block.level2;

import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One cell of a 3 x 3 steel hatch across a tunnel ({@link #AXIS}: the way the tunnel runs). Under pressure the whole
 * plate rises into the ceiling a block at a time ({@link #LIFT} 0 shut .. 3 open): a cell in row {@link #ROW} shows
 * the plate's row ROW - LIFT, or nothing. Its paint says which line drives it; grey (three stripes) is the boiler
 * room's, which needs all three. Level2Pressure moves it. A master valve key cranks any of them open by hand for
 * {@link #PROP_TICKS}, whatever its line is doing.
 */
public class PressureDoorBlock extends Block {
	public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
	public static final IntegerProperty COL = IntegerProperty.create("col", 0, 2);
	public static final IntegerProperty ROW = IntegerProperty.create("row", 0, 2);
	public static final IntegerProperty LIFT = IntegerProperty.create("lift", 0, 3);
	private static final Map<Direction.Axis, VoxelShape> PLATE = Shapes.rotateHorizontalAxis(Block.box(0, 0, 6, 16, 16, 10));
	/** Client: a boiler room door was in view (KnownExits). */
	public static Consumer<BlockPos> seenBoiler = pos -> {};
	/** How long a door cranked open with the master valve key stays up: a minute. */
	public static final int PROP_TICKS = 60 * 20;

	public PressureDoorBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X).setValue(COL, 1).setValue(ROW, 0).setValue(LIFT, 0)
				.setValue(LineColour.PROPERTY, LineColour.GREY));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(AXIS, COL, ROW, LIFT, LineColour.PROPERTY);
	}

	public static boolean solid(BlockState state) {
		return state.getValue(ROW) >= state.getValue(LIFT);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		// PLATE is keyed by the tunnel's axis: the plate stands across it
		return solid(state) ? PLATE.get(state.getValue(AXIS)) : Shapes.empty();
	}

	@Override
	protected net.minecraft.world.InteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state, Level level, BlockPos pos,
			net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit) {
		if (!stack.is(com.yeyito.backrooms.item.Level2Items.MASTER_VALVE_KEY)) return net.minecraft.world.InteractionResult.TRY_WITH_EMPTY_HAND;
		if (level instanceof net.minecraft.server.level.ServerLevel server) {
			com.yeyito.backrooms.world.Level2Layout layout = com.yeyito.backrooms.world.Level2Pressure.layout(server);
			com.yeyito.backrooms.world.Level2Layout.Door door = layout == null ? null : layout.door(pos.getX(), pos.getZ());
			if (door != null) {
				com.yeyito.backrooms.world.Level2Pressure.prop(server, door, PROP_TICKS);
				server.playSound(null, pos, com.yeyito.backrooms.item.Level2Items.MASTER_CRANK, net.minecraft.sounds.SoundSource.BLOCKS, 1.0F, 1.0F);
			}
		}
		return net.minecraft.world.InteractionResult.SUCCESS;
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (state.getValue(LineColour.PROPERTY) == LineColour.GREY && state.getValue(COL) == 1 && state.getValue(ROW) == 0) seenBoiler.accept(pos);
	}
}
