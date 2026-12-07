package dev.backrooms;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.SharedConstants;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelDispatcher;
import net.minecraft.client.resources.model.cuboid.CuboidModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** Parses every shipped blockstate/model with Minecraft's own 26.3 codecs and checks the pipe joining rules. */
public class ResourcesTest {
	static final Path ASSETS = Path.of("src/main/resources/assets/backrooms");
	static final Map<String, Block> BLOCKS = new HashMap<>();

	static Block make(String name, Function<BlockBehaviour.Properties, Block> f) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Backrooms.id(name));
		Block b = f.apply(BlockBehaviour.Properties.of().setId(key));
		BLOCKS.put(name, b);
		return b;
	}

	@BeforeAll
	static void boot() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		try { // the built-in block registry is frozen after bootstrap; let our test blocks take intrusive holders
			var reg = net.minecraft.core.registries.BuiltInRegistries.BLOCK;
			var f = net.minecraft.core.MappedRegistry.class.getDeclaredField("unregisteredIntrusiveHolders");
			f.setAccessible(true);
			f.set(reg, new java.util.IdentityHashMap<>());
			var frozen = net.minecraft.core.MappedRegistry.class.getDeclaredField("frozen");
			frozen.setAccessible(true);
			frozen.setBoolean(reg, false);
		} catch (ReflectiveOperationException e) {
			throw new RuntimeException(e);
		}
		for (String s : List.of("wallpaper", "wallpaper_baseboard", "moist_carpet", "moist_carpet_puddle",
				"soaked_carpet", "ceiling_tile", "level2_concrete")) make(s, Block::new);
		make("fluorescent_light", FluorescentLightBlock::new);
		make("pipe", PipeBlock::new);
		make("pipe_valve", PipeValveBlock::new);
		make("pipe_gauge", PipeGaugeBlock::new);
	}

	@Test
	void blockstatesParseAndCoverEveryState() throws Exception {
		try (Stream<Path> files = Files.list(ASSETS.resolve("blockstates"))) {
			for (Path p : files.toList()) {
				String name = p.getFileName().toString().replace(".json", "");
				Block block = BLOCKS.get(name);
				assertNotNull(block, "blockstate without a block: " + name);
				JsonElement json = JsonParser.parseString(Files.readString(p));
				BlockStateModelDispatcher def = BlockStateModelDispatcher.CODEC.parse(JsonOps.INSTANCE, json)
						.getOrThrow(e -> new AssertionError(name + ": " + e));
				var map = def.instantiate(block.getStateDefinition(), () -> name);
				assertEquals(block.getStateDefinition().getPossibleStates().size(), map.size(), name + " states covered");
				def.multiPart().ifPresent(mp -> mp.selectors().forEach(sel -> {
					var pred = sel.instantiate(block.getStateDefinition());
					assertTrue(block.getStateDefinition().getPossibleStates().stream().anyMatch(pred),
							name + ": selector never matches: " + sel.condition());
				}));
			}
		}
		assertEquals(BLOCKS.size(), Files.list(ASSETS.resolve("blockstates")).count());
	}

	@Test
	void modelsParseAndTexturesExist() throws Exception {
		try (Stream<Path> files = Files.walk(ASSETS.resolve("models"))) {
			for (Path p : files.filter(f -> f.toString().endsWith(".json")).toList()) {
				try (Reader r = Files.newBufferedReader(p)) {
					CuboidModel m = CuboidModel.fromStream(r);
					assertNotNull(m, p.toString());
				}
				String text = Files.readString(p);
				var matcher = java.util.regex.Pattern.compile("\"backrooms:block/([a-z0-9_]+)\"").matcher(text);
				while (matcher.find()) {
					String id = matcher.group(1);
					boolean tex = Files.exists(ASSETS.resolve("textures/block/" + id + ".png"));
					boolean mod = Files.exists(ASSETS.resolve("models/block/" + id + ".json"));
					assertTrue(tex || mod, p + " references missing " + id);
				}
			}
		}
	}

	/** A tiny world: a map of positions, air elsewhere. */
	static final class World implements BlockGetter {
		final Map<BlockPos, BlockState> blocks = new HashMap<>();

		@Override public BlockEntity getBlockEntity(BlockPos pos) { return null; }
		@Override public BlockState getBlockState(BlockPos pos) { return blocks.getOrDefault(pos, Blocks.AIR.defaultBlockState()); }
		@Override public FluidState getFluidState(BlockPos pos) { return Fluids.EMPTY.defaultFluidState(); }
		@Override public int getHeight() { return 384; }
		@Override public int getMinY() { return -64; }

		BlockState join(BlockPos pos) {
			BlockState s = blocks.get(pos);
			BasePipeBlock b = (BasePipeBlock) s.getBlock();
			BlockState out = b.connect(this, pos, s, null);
			blocks.put(pos, out);
			return out;
		}
	}

	@Test
	void pipesJoinNeighboursAndWalls() {
		World w = new World();
		Block pipe = BLOCKS.get("pipe");
		BlockState stone = Blocks.STONE.defaultBlockState();
		// wall at x=-1, a run x=0..5 at z=0, then a turn north at x=5
		for (int y = 0; y < 3; y++) w.blocks.put(new BlockPos(-1, y, 0), stone);
		for (int x = 0; x <= 5; x++) w.blocks.put(new BlockPos(x, 1, 0), pipe.defaultBlockState());
		w.blocks.put(new BlockPos(5, 1, -1), pipe.defaultBlockState());
		w.blocks.put(new BlockPos(2, 1, 1), pipe.defaultBlockState());     // tee branch south at x=2
		w.blocks.keySet().stream().filter(p -> w.blocks.get(p).getBlock() == pipe).toList().forEach(w::join);

		BlockState end = w.blocks.get(new BlockPos(0, 1, 0));
		assertEquals(PipeSide.WALL, end.getValue(BasePipeBlock.WEST), "run ends into the wall");
		assertEquals(PipeSide.PIPE, end.getValue(BasePipeBlock.EAST));
		assertEquals(PipeJoint.COLLAR, end.getValue(PipeBlock.JOINT), "x=0 gets a collar (every 4)");
		BlockState mid = w.blocks.get(new BlockPos(1, 1, 0));
		assertEquals(PipeJoint.STRAIGHT, mid.getValue(PipeBlock.JOINT));
		BlockState tee = w.blocks.get(new BlockPos(2, 1, 0));
		assertEquals(PipeSide.PIPE, tee.getValue(BasePipeBlock.SOUTH));
		assertEquals(PipeJoint.FITTING, tee.getValue(PipeBlock.JOINT));
		BlockState elbow = w.blocks.get(new BlockPos(5, 1, 0));
		assertEquals(PipeSide.PIPE, elbow.getValue(BasePipeBlock.NORTH));
		assertEquals(PipeSide.PIPE, elbow.getValue(BasePipeBlock.WEST));
		assertEquals(PipeSide.NONE, elbow.getValue(BasePipeBlock.EAST));
		assertEquals(PipeJoint.FITTING, elbow.getValue(PipeBlock.JOINT));
		BlockState dead = w.blocks.get(new BlockPos(2, 1, 1));
		assertEquals(PipeJoint.FITTING, dead.getValue(PipeBlock.JOINT), "open end gets a cap fitting");
		// a valve in the run still counts as pipe for its neighbours
		w.blocks.put(new BlockPos(3, 1, 0), BLOCKS.get("pipe_valve").defaultBlockState());
		w.join(new BlockPos(3, 1, 0));
		assertEquals(PipeSide.PIPE, w.join(new BlockPos(4, 1, 0)).getValue(BasePipeBlock.WEST));
		BlockState valve = w.blocks.get(new BlockPos(3, 1, 0));
		assertEquals(PipeSide.PIPE, valve.getValue(BasePipeBlock.EAST));
		assertEquals(PipeSide.PIPE, valve.getValue(BasePipeBlock.WEST));
		// a lone pipe under a ceiling hangs from it
		w.blocks.put(new BlockPos(10, 6, 10), stone);
		w.blocks.put(new BlockPos(10, 5, 10), pipe.defaultBlockState());
		assertEquals(PipeSide.WALL, w.join(new BlockPos(10, 5, 10)).getValue(BasePipeBlock.UP));
	}
}
