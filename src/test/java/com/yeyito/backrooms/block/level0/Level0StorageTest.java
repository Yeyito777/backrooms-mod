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
	static Block desk, chair, cabinet;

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
}
