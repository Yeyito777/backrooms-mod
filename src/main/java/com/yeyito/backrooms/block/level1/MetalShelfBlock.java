package com.yeyito.backrooms.block.level1;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One bay cell of warehouse pallet racking: an orange step beam and a wire deck, blue uprights only where a bay ends
 * ({@link #POSTS}), and goods on the deck ({@link #GOODS}: 0 empty, 1 cases, 2 drums, 3 a wrapped bundle). It collides
 * as a full block (tag backrooms:solid_by_design): racks are walls of shelving, and the shelf crawler walks their flat
 * tops. The outline is the model's (deck, goods, uprights), so an empty bay selects what is behind it.
 */
public class MetalShelfBlock extends AxisBlock {
	public enum Posts implements StringRepresentable {
		NONE, LOW, HIGH, BOTH;

		@Override
		public String getSerializedName() {
			return name().toLowerCase();
		}
	}

	public static final EnumProperty<Posts> POSTS = EnumProperty.create("posts", Posts.class);
	public static final IntegerProperty GOODS = IntegerProperty.create("goods", 0, 3);

	/** What each goods value puts on the deck, running along x (the model's frame). */
	private static final VoxelShape[] GOODS_SHAPES = {Shapes.empty(),
			Shapes.or(Block.box(2, 1, 2, 8, 9, 14), Block.box(8.5, 1, 3, 14, 7, 13)), Shapes.or(Block.box(2, 1, 2, 7.5, 12, 7.5), Block.box(8.5, 1, 2, 14, 12, 7.5), Block.box(2, 1, 8.5, 7.5, 12, 14)),
			Block.box(2, 1, 2, 14, 13, 14)};
	private final java.util.Map<BlockState, VoxelShape> shapes = new java.util.HashMap<>();

	public MetalShelfBlock(Properties properties) {
		super(Shapes.block(), properties);
		registerDefaultState(defaultBlockState().setValue(POSTS, Posts.NONE).setValue(GOODS, 1));
		for (BlockState s : stateDefinition.getPossibleStates())
			shapes.put(s, rack(s.getValue(AXIS), s.getValue(POSTS), GOODS_SHAPES[s.getValue(GOODS)]));
	}

	/** A rack cell's shape: the deck, what is on it (running along x) and the uprights, turned to the axis like the model. */
	public static VoxelShape rack(Direction.Axis axis, Posts posts, VoxelShape goods) {
		VoxelShape v = Shapes.or(Block.box(0, 0, 0, 16, 1.5, 16), goods);
		if (posts == Posts.LOW || posts == Posts.BOTH) v = Shapes.or(v, Block.box(0, 0, 0, 1.5, 16, 1.5), Block.box(0, 0, 14.5, 1.5, 16, 16));
		if (posts == Posts.HIGH || posts == Posts.BOTH) v = Shapes.or(v, Block.box(14.5, 0, 0, 16, 16, 1.5), Block.box(14.5, 0, 14.5, 16, 16, 16));
		return axis == Direction.Axis.X ? v : Shapes.rotateHorizontal(v).get(Direction.EAST); // the model's y 90
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return shapes.get(state);
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Shapes.block();
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(POSTS, GOODS);
	}
}
