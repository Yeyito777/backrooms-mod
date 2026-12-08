package com.yeyito.backrooms.block.level1;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.Shapes;

/**
 * One bay cell of warehouse pallet racking: an orange step beam and a wire deck, blue uprights only where a bay ends
 * ({@link #POSTS}), and goods on the deck ({@link #GOODS}: 0 empty, 1 cases, 2 drums, 3 a wrapped bundle).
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

	public MetalShelfBlock(Properties properties) {
		super(Shapes.block(), properties);
		registerDefaultState(defaultBlockState().setValue(POSTS, Posts.NONE).setValue(GOODS, 1));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(POSTS, GOODS);
	}
}
