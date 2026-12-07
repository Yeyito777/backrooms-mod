package com.yeyito.backrooms.block.level0;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Desk joining and the facing of every partial shape, on a tiny fake world. The models are drawn facing north and
 * turned by the blockstate; these tests pin the code to the same convention (cube cannot run code).
 */
public class Level0StorageTest {
	static Block desk, chair, cabinet, fridge, mini;

	static Block make(String name, Function<BlockBehaviour.Properties, Block> f) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("backrooms_test", name));
		return f.apply(BlockBehaviour.Properties.of().setId(key));
	}

	@BeforeAll
	static void boot() throws ReflectiveOperationException {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		// the built-in block registry is frozen after bootstrap; let the test blocks take intrusive holders
		var f = MappedRegistry.class.getDeclaredField("unregisteredIntrusiveHolders");
		f.setAccessible(true);
		f.set(BuiltInRegistries.BLOCK, new java.util.IdentityHashMap<>());
		var frozen = MappedRegistry.class.getDeclaredField("frozen");
		frozen.setAccessible(true);
		frozen.setBoolean(BuiltInRegistries.BLOCK, false);
		desk = make("office_desk", OfficeDeskBlock::new);
		chair = make("office_chair", OfficeChairBlock::new);
		cabinet = make("filing_cabinet", StorageBlock.FilingCabinet::new);
		fridge = make("office_fridge", FridgeBlock.Office::new);
		mini = make("mini_fridge", FridgeBlock.Mini::new);
	}

	/** A world of block states; everything else is air. */
	record World(Map<BlockPos, BlockState> blocks) implements BlockGetter {
		@Override
		public BlockEntity getBlockEntity(BlockPos pos) {
			return null;
		}

		@Override
		public BlockState getBlockState(BlockPos pos) {
			return blocks.getOrDefault(pos, Blocks.AIR.defaultBlockState());
		}

		@Override
		public FluidState getFluidState(BlockPos pos) {
			return getBlockState(pos).getFluidState();
		}

		@Override
		public int getHeight() {
			return 384;
		}

		@Override
		public int getMinY() {
			return -64;
		}
	}

	static World deskRun(Direction facing, BlockPos... at) {
		World w = new World(new HashMap<>());
		for (BlockPos p : at) w.blocks().put(p, desk.defaultBlockState().setValue(OfficeDeskBlock.FACING, facing));
		for (BlockPos p : at) w.blocks().put(p, OfficeDeskBlock.connect(w.getBlockState(p), w, p));
		return w;
	}

	static boolean solidAt(VoxelShape s, double x, double y, double z) {
		return s.toAabbs().stream().anyMatch(b -> b.contains(x, y, z));
	}

	static VoxelShape shape(BlockState s) {
		return s.getShape(new World(Map.of()), BlockPos.ZERO, CollisionContext.empty());
	}

	@Test
	void desksJoinAlongTheirRow() {
		BlockPos a = new BlockPos(0, 0, 0), b = new BlockPos(1, 0, 0), c = new BlockPos(2, 0, 0);
		World w = deskRun(Direction.SOUTH, a, b, c);
		// sitting on the south side facing north, your right is east (+x)
		assertEquals(Direction.EAST, OfficeDeskBlock.rightOf(Direction.SOUTH));
		assertFalse(w.getBlockState(a).getValue(OfficeDeskBlock.LEFT));
		assertTrue(w.getBlockState(a).getValue(OfficeDeskBlock.RIGHT));
		assertTrue(w.getBlockState(b).getValue(OfficeDeskBlock.LEFT));
		assertTrue(w.getBlockState(b).getValue(OfficeDeskBlock.RIGHT));
		assertTrue(w.getBlockState(c).getValue(OfficeDeskBlock.LEFT));
		assertFalse(w.getBlockState(c).getValue(OfficeDeskBlock.RIGHT));
	}

	@Test
	void desksFacingDifferentWaysDoNotJoin() {
		World w = deskRun(Direction.SOUTH, BlockPos.ZERO);
		BlockPos east = BlockPos.ZERO.east();
		w.blocks().put(east, desk.defaultBlockState().setValue(OfficeDeskBlock.FACING, Direction.NORTH));
		BlockState s = OfficeDeskBlock.connect(w.getBlockState(BlockPos.ZERO), w, BlockPos.ZERO);
		assertFalse(s.getValue(OfficeDeskBlock.RIGHT));
		assertFalse(s.getValue(OfficeDeskBlock.LEFT));
	}

	@Test
	void updateShapeFollowsNeighbours() {
		BlockState s = desk.defaultBlockState().setValue(OfficeDeskBlock.FACING, Direction.NORTH);
		BlockState other = s;
		// facing north the right is west
		BlockState joined = s.updateShape(null, null, BlockPos.ZERO, Direction.WEST, BlockPos.ZERO.west(), other, null);
		assertTrue(joined.getValue(OfficeDeskBlock.RIGHT));
		BlockState parted = joined.updateShape(null, null, BlockPos.ZERO, Direction.WEST, BlockPos.ZERO.west(), Blocks.AIR.defaultBlockState(), null);
		assertFalse(parted.getValue(OfficeDeskBlock.RIGHT));
	}

	@Test
	void deskEndsSitOnTheOuterSides() {
		World w = deskRun(Direction.SOUTH, BlockPos.ZERO, BlockPos.ZERO.east());
		// west desk is the run's left end: its end panel is on its west side, nothing low on its east side
		VoxelShape left = shape(w.getBlockState(BlockPos.ZERO));
		assertTrue(solidAt(left, 0.05, 0.3, 0.5));
		assertFalse(solidAt(left, 0.95, 0.3, 0.5));
		// east desk is the right end: the pedestal is on its east side
		VoxelShape right = shape(w.getBlockState(BlockPos.ZERO.east()));
		assertTrue(solidAt(right, 0.9, 0.3, 0.5));
		assertFalse(solidAt(right, 0.1, 0.3, 0.5));
		// the top is flush with the block top everywhere
		assertEquals(1.0, left.max(Direction.Axis.Y), 1e-9);
		assertEquals(1.0, right.max(Direction.Axis.Y), 1e-9);
	}

	@Test
	void modestyPanelIsAwayFromTheSitter() {
		// facing south: you sit on the south side, the panel is near the north edge, the knee hole open to the south
		BlockState s = desk.defaultBlockState().setValue(OfficeDeskBlock.FACING, Direction.SOUTH)
				.setValue(OfficeDeskBlock.LEFT, true).setValue(OfficeDeskBlock.RIGHT, true);
		VoxelShape v = shape(s);
		assertTrue(solidAt(v, 0.5, 0.5, 2.5 / 16));
		assertFalse(solidAt(v, 0.5, 0.5, 13.5 / 16));
	}

	@Test
	void cabinetBackIsFlushOppositeItsFront() {
		for (Direction d : Direction.Plane.HORIZONTAL) {
			VoxelShape v = shape(cabinet.defaultBlockState().setValue(StorageBlock.FilingCabinet.FACING, d));
			double fx = 0.5 + d.getStepX() * 0.47, fz = 0.5 + d.getStepZ() * 0.47;
			double bx = 0.5 - d.getStepX() * 0.47, bz = 0.5 - d.getStepZ() * 0.47;
			assertFalse(solidAt(v, fx, 0.5, fz), "front gap, facing " + d);
			assertTrue(solidAt(v, bx, 0.5, bz), "back flush, facing " + d);
		}
	}

	@Test
	void chairBackIsBehindTheSeat() {
		for (Direction d : Direction.Plane.HORIZONTAL) {
			VoxelShape v = shape(chair.defaultBlockState().setValue(OfficeChairBlock.FACING, d));
			double bx = 0.5 - d.getStepX() * 0.35, bz = 0.5 - d.getStepZ() * 0.35;
			double fx = 0.5 + d.getStepX() * 0.35, fz = 0.5 + d.getStepZ() * 0.35;
			assertTrue(solidAt(v, bx, 0.85, bz), "back rest, facing " + d);
			assertFalse(solidAt(v, fx, 0.85, fz), "open in front, facing " + d);
		}
	}

	static BlockState fridgeHalf(DoubleBlockHalf half, Direction facing, boolean open) {
		return fridge.defaultBlockState().setValue(FridgeBlock.Office.HALF, half).setValue(FridgeBlock.FACING, facing)
				.setValue(FridgeBlock.OPEN, open);
	}

	@Test
	void fridgeShapesStandOnTheFloorWithTheDoorFlushToTheFront() {
		for (Direction d : Direction.Plane.HORIZONTAL) {
			VoxelShape lower = shape(fridgeHalf(DoubleBlockHalf.LOWER, d, false));
			VoxelShape upper = shape(fridgeHalf(DoubleBlockHalf.UPPER, d, false));
			double fx = 0.5 + d.getStepX() * 0.48, fz = 0.5 + d.getStepZ() * 0.48;
			double bx = 0.5 - d.getStepX() * 0.48, bz = 0.5 - d.getStepZ() * 0.48;
			assertTrue(solidAt(lower, fx, 0.5, fz), "door front, facing " + d);
			assertTrue(solidAt(lower, bx, 0.5, bz), "back, facing " + d);
			assertEquals(1.0, lower.max(Direction.Axis.Y), 1e-9);
			// the whole fridge is 30 px tall: the upper half stops 2 px under the next block
			assertEquals(14 / 16.0, upper.max(Direction.Axis.Y), 1e-9);
			// 14 px wide: a pixel of air on each side across the facing
			double sx = 0.5 + d.getClockWise().getStepX() * 0.48, sz = 0.5 + d.getClockWise().getStepZ() * 0.48;
			assertFalse(solidAt(lower, sx, 0.5, sz), "side gap, facing " + d);
			VoxelShape m = shape(mini.defaultBlockState().setValue(FridgeBlock.FACING, d));
			assertEquals(13 / 16.0, m.max(Direction.Axis.Y), 1e-9);
			assertFalse(solidAt(m, fx, 0.5, fz), "mini front gap, facing " + d);
			assertTrue(solidAt(m, 0.5 + d.getStepX() * 0.4, 0.5, 0.5 + d.getStepZ() * 0.4), "mini door, facing " + d);
		}
	}

	@Test
	void fridgeUpperHalfFollowsTheLower() {
		BlockState upper = fridgeHalf(DoubleBlockHalf.UPPER, Direction.NORTH, false);
		BlockState lowerOpen = fridgeHalf(DoubleBlockHalf.LOWER, Direction.EAST, true);
		BlockState s = upper.updateShape(null, null, BlockPos.ZERO, Direction.DOWN, BlockPos.ZERO.below(), lowerOpen, null);
		assertTrue(s.getValue(FridgeBlock.OPEN));
		assertEquals(Direction.EAST, s.getValue(FridgeBlock.FACING));
		assertEquals(DoubleBlockHalf.UPPER, s.getValue(FridgeBlock.Office.HALF));
		BlockState closed = s.updateShape(null, null, BlockPos.ZERO, Direction.DOWN, BlockPos.ZERO.below(),
				lowerOpen.setValue(FridgeBlock.OPEN, false), null);
		assertFalse(closed.getValue(FridgeBlock.OPEN));
		// the lower one keeps its own state when the upper changes
		BlockState lower = fridgeHalf(DoubleBlockHalf.LOWER, Direction.EAST, true);
		assertEquals(lower, lower.updateShape(null, null, BlockPos.ZERO, Direction.UP, BlockPos.ZERO.above(),
				fridgeHalf(DoubleBlockHalf.UPPER, Direction.EAST, false), null));
	}

	@Test
	void fridgeHalvesGoTogether() {
		BlockState upper = fridgeHalf(DoubleBlockHalf.UPPER, Direction.SOUTH, false);
		BlockState lower = fridgeHalf(DoubleBlockHalf.LOWER, Direction.SOUTH, false);
		BlockState air = Blocks.AIR.defaultBlockState();
		assertTrue(upper.updateShape(null, null, BlockPos.ZERO, Direction.DOWN, BlockPos.ZERO.below(), air, null).isAir());
		assertTrue(lower.updateShape(null, null, BlockPos.ZERO, Direction.UP, BlockPos.ZERO.above(), air, null).isAir());
		// two lowers stacked are not one fridge
		assertTrue(lower.updateShape(null, null, BlockPos.ZERO, Direction.UP, BlockPos.ZERO.above(), lower, null).isAir());
		// a neighbour beside it changes nothing
		assertEquals(lower, lower.updateShape(null, null, BlockPos.ZERO, Direction.EAST, BlockPos.ZERO.east(), air, null));
		assertEquals(upper, upper.updateShape(null, null, BlockPos.ZERO, Direction.UP, BlockPos.ZERO.above(), air, null));
	}

	@Test
	void fridgeLightIsOnInTheLowerHalfOnlyWhileOpen() {
		assertEquals(7, FridgeBlock.Office.light(fridgeHalf(DoubleBlockHalf.LOWER, Direction.NORTH, true)));
		assertEquals(0, FridgeBlock.Office.light(fridgeHalf(DoubleBlockHalf.LOWER, Direction.NORTH, false)));
		assertEquals(0, FridgeBlock.Office.light(fridgeHalf(DoubleBlockHalf.UPPER, Direction.NORTH, true)));
		assertEquals(BlockPos.ZERO, FridgeBlock.Office.lowerPos(fridgeHalf(DoubleBlockHalf.UPPER, Direction.NORTH, true), BlockPos.ZERO.above()));
	}
}
