package com.yeyito.backroomsl1;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;

import net.minecraft.SharedConstants;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelDispatcher;
import net.minecraft.client.resources.model.cuboid.CuboidModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The closest thing to loading the game without launching it: real blocks registered in the
 * real registry, every blockstate decoded with the game's own codec and instantiated against
 * the block's state definition, every model parsed by the game's model parser, every texture
 * reference resolved, and the placement rules run on a tiny fake world.
 */
class BackroomsL1AssetsTest {
	private static final Path RES = Path.of("src/main/resources/assets/backrooms_l1");
	private static final List<String> BLOCKS = List.of("concrete_floor", "concrete_wall", "supply_crate",
			"caged_lamp", "metal_shelf");

	@BeforeAll
	static void boot() throws Exception {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		unfreeze(BuiltInRegistries.BLOCK);
		unfreeze(BuiltInRegistries.ITEM);
		assertNotNull(BackroomsL1.CAGED_LAMP); // runs the static registration
		// No datapack here: bind the one block tag the placement rules read, as vanilla fills it.
		@SuppressWarnings("unchecked")
		MappedRegistry<Block> blocks = (MappedRegistry<Block>) BuiltInRegistries.BLOCK;
		blocks.bindTags(Map.of(BlockTags.UNSTABLE_BOTTOM_CENTER,
				List.of(Blocks.OAK_FENCE_GATE.builtInRegistryHolder())));
		var refresh = MappedRegistry.class.getDeclaredMethod("refreshTagsInHolders");
		refresh.setAccessible(true);
		refresh.invoke(blocks); // pushes the tags into every holder, ours included
	}

	private static void unfreeze(Object registry) throws Exception {
		Field frozen = MappedRegistry.class.getDeclaredField("frozen");
		frozen.setAccessible(true);
		frozen.setBoolean(registry, false);
		Field holders = MappedRegistry.class.getDeclaredField("unregisteredIntrusiveHolders");
		holders.setAccessible(true);
		if (holders.get(registry) == null) holders.set(registry, new IdentityHashMap<>());
	}

	private static JsonObject json(Path path) throws IOException {
		try (Reader reader = Files.newBufferedReader(path)) {
			return JsonParser.parseReader(reader).getAsJsonObject();
		}
	}

	@Test
	void everyStateOfEveryBlockHasAModel() throws IOException {
		for (String name : BLOCKS) {
			Block block = BuiltInRegistries.BLOCK.getValue(BackroomsL1.id(name));
			assertTrue(block != Blocks.AIR, name + " is registered");
			assertTrue(BuiltInRegistries.ITEM.containsKey(BackroomsL1.id(name)), name + " has an item");
			JsonObject raw = json(RES.resolve("blockstates/" + name + ".json"));
			BlockStateModelDispatcher dispatcher = BlockStateModelDispatcher.CODEC.parse(JsonOps.INSTANCE, raw)
					.getOrThrow(error -> new AssertionError(name + ": " + error));
			Map<BlockState, BlockStateModel.UnbakedRoot> models = dispatcher.instantiate(block.getStateDefinition(),
					() -> name);
			for (BlockState state : block.getStateDefinition().getPossibleStates()) {
				assertTrue(models.containsKey(state), name + " has no model for " + state);
			}
			assertTrue(Files.exists(RES.resolve("items/" + name + ".json")), name + " item definition");
		}
	}

	@Test
	void everyModelParsesAndEveryTextureExists() throws IOException {
		Set<String> referenced = new HashSet<>();
		try (Stream<Path> files = Files.list(RES.resolve("blockstates"))) {
			for (Path file : files.toList()) {
				collectModels(json(file), referenced);
			}
		}
		try (Stream<Path> files = Files.list(RES.resolve("items"))) {
			for (Path file : files.toList()) {
				collectModels(json(file), referenced);
			}
		}
		assertFalse(referenced.isEmpty());
		for (String id : referenced) {
			assertTrue(id.startsWith("backrooms_l1:block/"), id);
			assertTrue(Files.exists(modelPath(id)), "missing model " + id);
		}
		try (Stream<Path> files = Files.list(RES.resolve("models/block"))) {
			for (Path file : files.toList()) {
				try (Reader reader = Files.newBufferedReader(file)) {
					CuboidModel model = CuboidModel.fromStream(reader);
					assertNotNull(model, file.toString());
					if (model.parent() != null) assertTrue(parentExists(model.parent().toString()),
							file + " parent " + model.parent());
				}
				JsonObject raw = json(file);
				if (raw.has("textures")) {
					for (Map.Entry<String, JsonElement> entry : raw.getAsJsonObject("textures").entrySet()) {
						String value = entry.getValue().getAsString();
						if (value.startsWith("#")) continue;
						assertTrue(value.startsWith("backrooms_l1:block/"), file + " " + value);
						Path png = RES.resolve("textures/block/" + value.substring("backrooms_l1:block/".length()) + ".png");
						assertTrue(Files.exists(png), file + " texture " + value);
					}
				}
			}
		}
	}

	private static Path modelPath(String id) {
		return RES.resolve("models/block/" + id.substring("backrooms_l1:block/".length()) + ".json");
	}

	private static boolean parentExists(String id) {
		if (id.startsWith("backrooms_l1:")) return Files.exists(modelPath(id));
		String path = "/assets/minecraft/models/" + id.replace("minecraft:", "") + ".json";
		try (InputStream in = Block.class.getResourceAsStream(path)) {
			return in != null;
		} catch (IOException e) {
			return false;
		}
	}

	private static void collectModels(JsonElement element, Set<String> out) {
		if (element.isJsonObject()) {
			for (Map.Entry<String, JsonElement> entry : element.getAsJsonObject().entrySet()) {
				if (entry.getKey().equals("model") && entry.getValue().isJsonPrimitive()) {
					out.add(entry.getValue().getAsString());
				} else {
					collectModels(entry.getValue(), out);
				}
			}
		} else if (element.isJsonArray()) {
			element.getAsJsonArray().forEach(e -> collectModels(e, out));
		}
	}

	@Test
	void animationsListOnlyExistingFrames() throws IOException {
		for (String name : List.of("caged_lamp_bulb", "caged_lamp_bulb_2", "caged_lamp_bulb_3")) {
			Path meta = RES.resolve("textures/block/" + name + ".png.mcmeta");
			JsonObject anim;
			try (Reader reader = new InputStreamReader(Files.newInputStream(meta), StandardCharsets.UTF_8)) {
				anim = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("animation");
			}
			int frames = javax.imageio.ImageIO.read(RES.resolve("textures/block/" + name + ".png").toFile()).getHeight() / 16;
			for (JsonElement frame : anim.getAsJsonArray("frames")) {
				int index = frame.getAsJsonObject().get("index").getAsInt();
				assertTrue(index >= 0 && index < frames, name + " frame " + index);
			}
		}
	}

	/** A tiny world: a map of block states, air everywhere else. */
	private record FakeWorld(Map<BlockPos, BlockState> blocks) implements BlockGetter {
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

	@Test
	void lampHangsOnlyUnderASupportingCeiling() {
		BlockPos lamp = new BlockPos(0, 64, 0);
		Map<BlockPos, BlockState> blocks = new HashMap<>();
		FakeWorld world = new FakeWorld(blocks);
		assertFalse(CagedLampBlock.hasCeiling(world, lamp), "nothing above");
		blocks.put(lamp.above(), BackroomsL1.CONCRETE_FLOOR.defaultBlockState());
		assertTrue(CagedLampBlock.hasCeiling(world, lamp), "under concrete");
		blocks.put(lamp.above(), Blocks.IRON_CHAIN.defaultBlockState());
		assertTrue(CagedLampBlock.hasCeiling(world, lamp), "under a vertical chain, like a lantern");
		blocks.put(lamp.above(), Blocks.OAK_FENCE.defaultBlockState());
		assertTrue(CagedLampBlock.hasCeiling(world, lamp), "under a fence");
		blocks.put(lamp.above(), Blocks.OAK_FENCE_GATE.defaultBlockState());
		assertFalse(CagedLampBlock.hasCeiling(world, lamp), "not under a fence gate (unstable bottom centre)");
		blocks.put(lamp.above(), BackroomsL1.CAGED_LAMP.defaultBlockState());
		assertFalse(CagedLampBlock.hasCeiling(world, lamp), "not under another lamp");
	}

	@Test
	void lampFlickerScheduleIsIrregularButMostlyOn() {
		RandomSource random = RandomSource.create(42);
		long onTicks = 0, offTicks = 0;
		boolean lit = true;
		Set<Integer> onDelays = new HashSet<>();
		for (int i = 0; i < 4000; i++) {
			int delay = CagedLampBlock.nextDelay(lit, random);
			assertTrue(delay >= 2, "delay " + delay);
			if (lit) {
				onTicks += delay;
				onDelays.add(delay);
			} else {
				offTicks += delay;
				assertTrue(delay <= 8, "dips stay short: " + delay);
			}
			lit = !lit;
		}
		assertTrue(onTicks > 20 * offTicks, "lit most of the time: on " + onTicks + " off " + offTicks);
		assertTrue(onDelays.size() > 200, "irregular: " + onDelays.size() + " distinct gaps");
		assertEquals(14, CagedLampBlock.lightLevel(BackroomsL1.CAGED_LAMP.defaultBlockState()));
		assertEquals(6, CagedLampBlock.lightLevel(
				BackroomsL1.CAGED_LAMP.defaultBlockState().setValue(CagedLampBlock.LIT, false)));
	}

	@Test
	void shelfNeedsAWallBehindItAndItsShapeHugsThatWall() {
		BlockPos shelf = new BlockPos(0, 64, 0);
		Map<BlockPos, BlockState> blocks = new HashMap<>();
		FakeWorld world = new FakeWorld(blocks);
		for (Direction facing : Direction.Plane.HORIZONTAL) {
			blocks.clear();
			assertFalse(MetalShelfBlock.hasWall(world, shelf, facing), facing + " in the air");
			blocks.put(shelf.relative(facing), BackroomsL1.CONCRETE_WALL.defaultBlockState());
			assertFalse(MetalShelfBlock.hasWall(world, shelf, facing), facing + " wall in front is not support");
			blocks.put(shelf.relative(facing.getOpposite()), BackroomsL1.CONCRETE_WALL.defaultBlockState());
			assertTrue(MetalShelfBlock.hasWall(world, shelf, facing), facing + " wall behind");

			BlockState state = BackroomsL1.METAL_SHELF.defaultBlockState().setValue(MetalShelfBlock.FACING, facing);
			AABB box = state.getShape(world, shelf, CollisionContext.empty()).bounds();
			// The back of the shelf touches the wall side; it reaches 10 px out of the block.
			Direction back = facing.getOpposite();
			double backEdge = back.getAxisDirection() == Direction.AxisDirection.POSITIVE ? box.max(back.getAxis())
					: 1.0 - box.min(back.getAxis());
			assertEquals(1.0, backEdge, 1e-6, facing + " back edge");
			assertEquals(10.0 / 16.0, box.max(back.getAxis()) - box.min(back.getAxis()), 1e-6, facing + " depth");
			assertEquals(1.0, box.max(facing.getClockWise().getAxis()) - box.min(facing.getClockWise().getAxis()), 1e-6);

			for (int crates = 0; crates <= MetalShelfBlock.MAX_CRATES; crates++) {
				AABB withCrates = state.setValue(MetalShelfBlock.CRATES, crates)
						.getShape(world, shelf, CollisionContext.empty()).bounds();
				assertEquals(crates == 0 ? 0.5 : crates == 1 ? 14.0 / 16.0 : 14.0 / 16.0, withCrates.maxY, 1e-6);
			}
		}
	}
}
