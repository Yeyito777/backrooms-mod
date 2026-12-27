package com.yeyito.backrooms.gametest.server;

import com.yeyito.backrooms.block.level0.ChainLinkFenceBlock;
import com.yeyito.backrooms.block.level0.Level0Barriers;
import com.yeyito.backrooms.block.level1.BreakerBoxBlock;
import com.yeyito.backrooms.block.level1.ConveyorBlock;
import com.yeyito.backrooms.block.level1.IndustrialLampBlock;
import com.yeyito.backrooms.block.level1.Level1Blocks;
import com.yeyito.backrooms.block.level1.Level1Things;
import com.yeyito.backrooms.block.level1.PortableGeneratorBlock;
import com.yeyito.backrooms.block.level1.ToolCageBlock;
import com.yeyito.backrooms.block.level1.VendingMachineBlock;
import com.yeyito.backrooms.block.level1.WorkLightBlock;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.item.Level1Items;
import com.yeyito.backrooms.item.Lights;
import com.yeyito.backrooms.item.RoadFlareItem;
import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Details;
import com.yeyito.backrooms.world.Level1LandmarkBlocks;
import com.yeyito.backrooms.world.Level1Layout;
import com.yeyito.backrooms.world.Level1Loot;
import com.yeyito.backrooms.world.Level1Power;
import com.yeyito.backrooms.world.Level1Props;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Level 1's things (the things lane): the items at a breaker box (master fuse, jumper cables, a faulty box's shock and
 * work gloves, multimeter), the fixtures (portable generator, vending machine, tool cage and bolt cutters, conveyor,
 * work light), the road flare's light, the details plan's tiers and the loot tables. Screens and pictures:
 * ThingsQa (scripts/qa things).
 */
public class Level1ThingsTests {
	/** A dark district beside the first sector's landing (lit), not a lift: {dx, dz, landing dx, landing dz}. */
	/** The nth dark district beside a landing: each test its own, since the tests run at once and power is per district. */
	static int[] darkBesideLanding(Level1Layout l, int nth) {
		for (int sx = 0; sx < 6; sx++) {
			for (int sz = 0; sz < 6; sz++) {
				int[] s = l.sector(sx * Level1Layout.SECTOR, sz * Level1Layout.SECTOR);
				int[][] n = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
				for (int[] d : n) {
					int dx = s[0] + d[0], dz = s[1] + d[1];
					if (!l.litAtStart(dx, dz) && !l.lift(dx, dz) && !l.landing(dx, dz) && nth-- == 0) return new int[] {dx, dz, s[0], s[1]};
				}
			}
		}
		return null;
	}

	static BlockPos breaker(ServerLevel level, Level1Props props, int dx, int dz) {
		int[] b = props.breaker(dx, dz);
		Headless.loadChunks(level, b[0], b[2], 20);
		return new BlockPos(b[0], props.layout().floorY(b[0], b[2]) + b[1], b[2]);
	}

	static BlockHitResult hit(BlockPos p) {
		return new BlockHitResult(Vec3.atCenterOf(p), Direction.UP, p, false);
	}

	/** A fresh box (no fuses, needs 2, off) at {@code pos}, and its district's power reset to the box's. */
	static BlockState freshBox(ServerLevel level, BlockPos pos, boolean faulty) {
		BlockState s = level.getBlockState(pos).setValue(BreakerBoxBlock.FUSES, 0).setValue(BreakerBoxBlock.NEED, 2)
				.setValue(BreakerBoxBlock.POWERED, false).setValue(BreakerBoxBlock.MASTER, false).setValue(BreakerBoxBlock.JUMPED, false)
				.setValue(BreakerBoxBlock.FAULTY, faulty);
		level.setBlock(pos, s, Block.UPDATE_ALL);
		Level1Power.get(level).jump(level, Level1Layout.district(pos.getX()), Level1Layout.district(pos.getZ()), null, pos);
		Level1Power.get(level).set(level, Level1Layout.district(pos.getX()), Level1Layout.district(pos.getZ()), false, pos);
		return s;
	}

	/** Burns over every part of the body: a shock burns the arm that touched the box. */
	private static float burns(ServerPlayer p) {
		var b = com.yeyito.backrooms.health.Health.body(p);
		float sum = 0;
		for (var bp : com.yeyito.backrooms.health.BodyPart.values()) sum += b.part(bp).burn;
		return sum;
	}

	static void use(ServerLevel level, ServerPlayer p, BlockPos pos, ItemStack stack) {
		p.setItemInHand(InteractionHand.MAIN_HAND, stack);
		BlockState s = level.getBlockState(pos);
		var r = s.useItemOn(stack, level, p, InteractionHand.MAIN_HAND, hit(pos));
		if (r instanceof net.minecraft.world.InteractionResult.TryEmptyHandInteraction) s.useWithoutItem(level, p, hit(pos));
	}

	/** Master fuse, jumper cables, multimeter, a faulty box and work gloves, all at one district's breaker box. */
	@GameTest
	public void breakerItems(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = Headless.server(helper).getLevel(Level1.LEVEL);
		Level1Props props = Level1.props(level.getSeed());
		Level1Layout l = props.layout();
		int[] d = darkBesideLanding(l, 0);
		c.check(d != null, "things: a dark district beside a landing");
		if (d == null) { c.done(); return; }
		BlockPos box = breaker(level, props, d[0], d[1]);
		c.check(level.getBlockState(box).getBlock() instanceof BreakerBoxBlock, "things: the district's breaker box is where Level1Props says");
		ServerPlayer p = Headless.player(helper, level, box.getX() + 0.5, box.getY() - 1, box.getZ() + 0.5);
		p.hasChangedDimension();   // what a client's first move does: until then a player arriving in a level can't be hurt
		Level1Power power = Level1Power.get(level);

		// master fuse: one fills a box that needs two; thrown on, the district lights; pulled, the master comes back
		freshBox(level, box, false);
		use(level, p, box, new ItemStack(Level1Items.MASTER_FUSE));
		BlockState s = level.getBlockState(box);
		c.check(s.getValue(BreakerBoxBlock.MASTER) && BreakerBoxBlock.full(s), "things: a master fuse fills a box that needs 2");
		use(level, p, box, ItemStack.EMPTY);
		c.check(power.powered(l, d[0], d[1]), "things: thrown on with the master fuse in, the district has power");
		ItemStack out = BreakerBoxBlock.pull(level, box);
		c.check(out.is(Level1Items.MASTER_FUSE) && !power.powered(l, d[0], d[1]), "things: pull() turns it off and gives the master fuse back");
		c.check(BreakerBoxBlock.pull(level, box).isEmpty(), "things: pull() on an empty box gives nothing");

		// Another lit neighbour may be chosen before the landing. Switch the one the cables actually drew from.
		freshBox(level, box, false);
		c.check(power.powered(l, d[2], d[3]), "things: the landing next door is lit");
		use(level, p, box, new ItemStack(Level1Items.JUMPER_CABLES));
		Long source = power.jumpedFrom(d[0], d[1]);
		c.check(source != null && level.getBlockState(box).getValue(BreakerBoxBlock.JUMPED) && power.powered(l, d[0], d[1]),
				"things: jumper cables clipped on a dark box beside a lit district power it");
		c.check(p.getMainHandItem().isEmpty(), "things: the cables stay on the box");
		if (source != null) {
			int sx = Level1Layout.keyX(source), sz = Level1Layout.keyZ(source);
			c.check(Math.abs(sx - d[0]) + Math.abs(sz - d[1]) == 1 && power.powered(l, sx, sz), "things: the source is a lit neighbour");
			BlockPos sourceBox = breaker(level, props, sx, sz);
			BreakerBoxBlock.turn(level, sourceBox, level.getBlockState(sourceBox), false);
			c.check(!power.powered(l, d[0], d[1]), "things: the lit neighbour thrown off, the cabled district goes dark too");
			BreakerBoxBlock.turn(level, sourceBox, level.getBlockState(sourceBox), true);
			c.check(power.powered(l, d[0], d[1]), "things: and comes back with it");
		}
		p.setShiftKeyDown(true);
		use(level, p, box, ItemStack.EMPTY);
		p.setShiftKeyDown(false);
		c.check(!level.getBlockState(box).getValue(BreakerBoxBlock.JUMPED) && !power.powered(l, d[0], d[1])
				&& p.getInventory().contains(new ItemStack(Level1Items.JUMPER_CABLES)), "things: sneak-use takes the cables back and the district is dark");
		p.getInventory().clearContent();

		// multimeter: reads without changing anything
		BlockState before = freshBox(level, box, true);
		use(level, p, box, new ItemStack(Level1Items.MULTIMETER));
		c.check(level.getBlockState(box) == before, "things: the multimeter reads a box without changing it");

		// Straddle the 60% cutoff. Twelve random touches can give only two shocks even on a working box.
		long resume = level.getRandom().nextLong();
		long bite = 1728, miss = 1708; // first nextFloat: 0.5991 and 0.6009
		int shocked = 0;
		boolean matched = true;
		for (int i = 0; i < 12; i++) {
			freshBox(level, box, true);
			p.damageCooldownTime = 0;
			float was = burns(p);
			boolean expect = (i & 1) == 0;
			level.getRandom().setSeed(expect ? bite : miss);
			use(level, p, box, new ItemStack(BackroomsItems.FUSE));
			boolean burnt = burns(p) > was;
			if (burnt) shocked++;
			if (burnt != expect) matched = false;
		}
		c.check(matched, "things: a faulty box shocked a bare hand only below 60% (" + shocked + " times in 12)");
		c.check(level.getBlockState(box).getValue(BreakerBoxBlock.FUSES) == 1, "things: the fuse still went in through the shock");
		ItemStack gloves = new ItemStack(Level1Items.WORK_GLOVES);
		p.setItemInHand(InteractionHand.OFF_HAND, gloves);
		int hurt = 0;
		for (int i = 0; i < 12; i++) {
			freshBox(level, box, true);
			p.damageCooldownTime = 0;
			float was = burns(p);
			level.getRandom().setSeed(bite);
			use(level, p, box, new ItemStack(BackroomsItems.FUSE));
			if (burns(p) > was) hurt++;
		}
		level.getRandom().setSeed(resume);
		c.check(hurt == 0, "things: with work gloves in the off hand, no shocks (" + hurt + ")");
		c.check(p.getOffhandItem().getDamageValue() > 0, "things: the gloves wear");
		// sneaking with a flashlight in the off hand still works a box (vanilla skips the block when a hand holds anything)
		freshBox(level, box, false);
		level.setBlock(box, level.getBlockState(box).setValue(BreakerBoxBlock.FUSES, 1), Block.UPDATE_ALL);
		p.getInventory().clearContent();
		p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(BackroomsItems.FLASHLIGHT));
		p.setShiftKeyDown(true);
		p.gameMode.useItemOn(p, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(box), Direction.UP, box, false));
		p.gameMode.useItemOn(p, level, p.getOffhandItem(), InteractionHand.OFF_HAND, new BlockHitResult(Vec3.atCenterOf(box), Direction.UP, box, false));
		p.setShiftKeyDown(false);
		c.check(level.getBlockState(box).getValue(BreakerBoxBlock.FUSES) == 0 && p.getInventory().countItem(BackroomsItems.FUSE) == 1,
				"things: a sneak-use with a flashlight in the off hand pulls the fuse");
		p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
		freshBox(level, box, false);
		Headless.leave(p);
		c.done();
	}

	/** A generator ran while this chunk was saved, then stopped while the chunk was away. */
	@GameTest
	public void powerOnReload(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = Headless.server(helper).getLevel(Level1.LEVEL);
		Level1Layout l = Level1.layout(level);
		int[] d = darkBesideLanding(l, 12);
		c.check(d != null, "power: a dark district for the reload");
		if (d == null) { c.done(); return; }
		int x = d[0] * 48 + 3, z = d[1] * 48 + 3;
		c.check(l.lamp(x, z), "power: a lamp site near the corner");
		BlockPos lamp = new BlockPos(x, l.lampY(x, z), z);
		BlockPos vend = lamp.atY(l.floorY(x, z) + 1);
		Headless.loadChunks(level, x, z, 1);
		// Simulate the saved block states, with power now back to the district's original setting.
		level.setBlock(lamp, Level1Blocks.INDUSTRIAL_LAMP.defaultBlockState().setValue(IndustrialLampBlock.LIT, true), Block.UPDATE_CLIENTS);
		BlockState machine = Level1Things.VENDING_MACHINE.defaultBlockState().setValue(VendingMachineBlock.LIT, true);
		level.setBlock(vend, machine, Block.UPDATE_CLIENTS);
		level.setBlock(vend.above(), machine.setValue(VendingMachineBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS);
		ServerChunkEvents.CHUNK_LOAD.invoker().onChunkLoad(level, level.getChunkAt(lamp), false);
		new Steps(helper, c).idle(3).then(() -> {
			c.check(!level.getBlockState(lamp).getValue(IndustrialLampBlock.LIT), "power: a saved lamp goes dark again on load");
			c.check(!level.getBlockState(vend).getValue(VendingMachineBlock.LIT)
					&& !level.getBlockState(vend.above()).getValue(VendingMachineBlock.LIT),
					"power: both halves of a saved vending machine also go dark");
		}).run(() -> {});
	}

	/** Each generator supplies the district, and its fuel lasts a minute from startup. */
	@GameTest(maxTicks = 3900)
	public void generators(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = Headless.server(helper).getLevel(Level1.LEVEL);
		Level1Layout l = Level1.layout(level);
		int[] d = darkBesideLanding(l, 11);
		if (d == null) { c.check(false, "generators: a dark district"); c.done(); return; }
		int x = d[0] * 48 + 16, z = d[1] * 48 + 16;
		BlockPos a = new BlockPos(x, l.floorY(x, z) + 1, z), b = a.east(3);
		Headless.loadChunks(level, x, z, 24);
		ServerPlayer p = Headless.player(helper, level, x + 1.5, a.getY(), z + 0.5);
		p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
		var power = Level1Power.get(level);
		var unit = Level1Things.PORTABLE_GENERATOR.defaultBlockState().setValue(PortableGeneratorBlock.FUEL, 1);
		level.setBlock(a, unit, Block.UPDATE_ALL);
		level.setBlock(b, unit, Block.UPDATE_ALL);
		int minute = PortableGeneratorBlock.MINUTE;
		new Steps(helper, c)
				.waitFor(1600, () -> level.isPositionEntityTicking(a) && level.getGameTime() % minute == minute - 20, ready -> {
					c.check(ready, "generators: the next world minute is about to start");
					PortableGeneratorBlock.start(level, a, unit);
					PortableGeneratorBlock.start(level, b, unit);
				})
				.idle(205).then(() -> {
					var codec = Level1Power.TYPE.codec();
					var ops = net.minecraft.nbt.NbtOps.INSTANCE;
					var tag = codec.encodeStart(ops, power).getOrThrow().asCompound().orElseThrow();
					var saved = codec.parse(ops, tag).getOrThrow();
					saved.feed(level, d[0], d[1], false, a);
					c.check(saved.powered(l, d[0], d[1]), "generators: a reload keeps both sources");
					tag.remove("generators");
					c.check(codec.parse(ops, tag).getOrThrow().powered(l, d[0], d[1]), "generators: older saves still have district power");
					PortableGeneratorBlock.stop(level, a, level.getBlockState(a));
					c.check(power.powered(l, d[0], d[1]), "generators: the second one still supplies the district");
				})
				.idle(minute - 210).then(() -> c.check(level.getBlockState(b).getValue(PortableGeneratorBlock.RUNNING)
						&& power.powered(l, d[0], d[1]), "generators: a unit lasts a full minute from startup"))
				.idle(10).then(() -> c.check(!level.getBlockState(b).getValue(PortableGeneratorBlock.RUNNING)
						&& level.getBlockState(b).getValue(PortableGeneratorBlock.FUEL) == 0
						&& !power.powered(l, d[0], d[1]), "generators: the last one runs dry and the district loses power"))
				.then(() -> PortableGeneratorBlock.start(level, a, level.getBlockState(a)))
				.idle(minute - 205).then(() -> c.check(level.getBlockState(a).getValue(PortableGeneratorBlock.RUNNING),
						"generators: a stopped engine burns no fuel"))
				.idle(10).then(() -> c.check(!level.getBlockState(a).getValue(PortableGeneratorBlock.RUNNING)
						&& !power.powered(l, d[0], d[1]), "generators: restarting uses only the fuel left"))
				.run(() -> {
					for (BlockPos pos : List.of(a, b)) level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
					Headless.leave(p);
				});
	}

	/** A portable generator powers its district while it runs; a vending machine works only with power. */
	@GameTest(maxTicks = 40)
	public void poweredFixtures(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = Headless.server(helper).getLevel(Level1.LEVEL);
		Level1Props props = Level1.props(level.getSeed());
		Level1Layout l = props.layout();
		int[] d = darkBesideLanding(l, 1);
		if (d == null) { c.check(false, "things: a dark district beside a landing"); c.done(); return; }
		int x0 = d[0] * Level1Layout.DISTRICT + 30, z0 = d[1] * Level1Layout.DISTRICT + 30;
		Headless.loadChunks(level, x0, z0, 16);
		int y = l.floorY(x0, z0) + 1;
		Level1Power power = Level1Power.get(level);
		BlockPos box = breaker(level, props, d[0], d[1]);
		freshBox(level, box, false);

		BlockPos gen = new BlockPos(x0, y, z0);
		level.setBlock(gen, Level1Things.PORTABLE_GENERATOR.defaultBlockState().setValue(PortableGeneratorBlock.FUEL, 2), Block.UPDATE_ALL);
		BlockPos vend = gen.offset(3, 0, 0);
		BlockState v = Level1Things.VENDING_MACHINE.defaultBlockState().setValue(VendingMachineBlock.STOCK, 2);
		// A sunken dock can put the test machine's front hard against solid concrete.
		BlockPos front = vend.relative(v.getValue(VendingMachineBlock.FACING));
		BlockState oldFront = level.getBlockState(front);
		level.setBlock(front, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		level.setBlock(vend, v, Block.UPDATE_ALL);
		level.setBlock(vend.above(), v.setValue(VendingMachineBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
		c.check(VendingMachineBlock.press(level, vend) == null, "things: a dark vending machine gives nothing");

		PortableGeneratorBlock.start(level, gen, level.getBlockState(gen));
		c.check(power.powered(l, d[0], d[1]), "things: a running generator powers its dark district");
		Headless.settle(level);
		// powered followers get a scheduled tick; run it now
		((VendingMachineBlock) Level1Things.VENDING_MACHINE).follow(level, vend, level.getBlockState(vend), true);
		c.check(level.getBlockState(vend).getValue(VendingMachineBlock.LIT), "things: the vending machine lights with the district");
		new Steps(helper, c)
				.waitFor(20, () -> level.getBrightness(LightLayer.BLOCK, front) >= VendingMachineBlock.LIGHT - 1,
						ok -> c.check(ok, "things: its front gives real light (" + level.getBrightness(LightLayer.BLOCK, front) + ")"))
				.then(() -> {
					ItemStack a = VendingMachineBlock.press(level, vend), b = VendingMachineBlock.press(level, vend), e = VendingMachineBlock.press(level, vend);
					c.check(a != null && b != null && e == null, "things: a lit machine with 2 in stock gives 2 drinks, then nothing");
					c.check(a != null && (a.is(BackroomsItems.BOTTLED_WATER) || a.is(BackroomsItems.ENERGY_DRINK) || a.is(BackroomsItems.ALMOND_WATER)),
							"things: what drops is a drink");
					PortableGeneratorBlock.stop(level, gen, level.getBlockState(gen));
					c.check(!power.powered(l, d[0], d[1]), "things: stopped, the district falls back to its own (dark) breaker");
				})
				.run(() -> {
					for (BlockPos q : List.of(gen, vend, vend.above())) level.setBlock(q, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
					level.setBlock(front, oldFront, Block.UPDATE_ALL);
					for (ItemEntity it : level.getEntitiesOfClass(ItemEntity.class, new AABB(vend).inflate(4))) it.discard();
				});
	}

	/** Bolt cutters: a locked tool cage only rattles until they snip it; they cut chain-link fast. */
	@GameTest
	public void boltCutters(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = Headless.server(helper).getLevel(Level1.LEVEL);
		Level1Layout l = Level1.layout(level);
		int[] d = darkBesideLanding(l, 2);
		int x0 = d[0] * Level1Layout.DISTRICT + 33, z0 = d[1] * Level1Layout.DISTRICT + 33;
		Headless.loadChunks(level, x0, z0, 8);
		BlockPos pos = new BlockPos(x0, l.floorY(x0, z0) + 1, z0);
		level.setBlock(pos, Level1Things.TOOL_CAGE.defaultBlockState(), Block.UPDATE_ALL);
		ServerPlayer p = Headless.player(helper, level, x0 + 0.5, pos.getY(), z0 - 1.5);
		use(level, p, pos, ItemStack.EMPTY);
		c.check(level.getBlockState(pos).getValue(ToolCageBlock.LOCKED), "things: a locked tool cage stays shut to a bare hand");
		use(level, p, pos, new ItemStack(BackroomsItems.CROWBAR));
		c.check(level.getBlockState(pos).getValue(ToolCageBlock.LOCKED), "things: a crowbar doesn't open it");
		ItemStack cutters = new ItemStack(Level1Items.BOLT_CUTTERS);
		use(level, p, pos, cutters);
		c.check(!level.getBlockState(pos).getValue(ToolCageBlock.LOCKED), "things: bolt cutters snip the padlock");
		c.check(cutters.getDamageValue() == 1, "things: the cutters wear by one");
		BlockState fence = Level0Barriers.CHAIN_LINK_FENCE.defaultBlockState();
		c.check(cutters.getDestroySpeed(fence) > 5 && new ItemStack(BackroomsItems.CROWBAR).getDestroySpeed(fence) <= 1,
				"things: bolt cutters cut chain-link fast (" + cutters.getDestroySpeed(fence) + ")");
		level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		Headless.leave(p);
		c.done();
	}

	/** Work light: lit, real light; runs down step by step and goes out; a battery fills it. Conveyor: carries things. */
	@GameTest(maxTicks = 900)
	public void workLightAndConveyor(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = Headless.server(helper).getLevel(Level1.LEVEL);
		Level1Layout l = Level1.layout(level);
		int[] d = darkBesideLanding(l, 3);
		int x0 = d[0] * Level1Layout.DISTRICT + 32, z0 = d[1] * Level1Layout.DISTRICT + 40;
		Headless.loadChunks(level, x0, z0, 16);
		int y = l.floorY(x0, z0) + 1;
		BlockPos lamp = new BlockPos(x0, y, z0);
		level.setBlock(lamp, Level1Things.WORK_LIGHT.defaultBlockState().setValue(WorkLightBlock.CHARGE, 1), Block.UPDATE_ALL);
		ServerPlayer p = Headless.player(helper, level, x0 + 0.5, y, z0 - 1.5);
		use(level, p, lamp, ItemStack.EMPTY);
		c.check(level.getBlockState(lamp).getValue(WorkLightBlock.LIT), "things: the work light switches on");
		// a conveyor 3 long, running east on its district's power, with a dropped thing on it
		BlockPos belt = new BlockPos(x0 - 6, y, z0);
		Level1Power.get(level).set(level, d[0], d[1], true, belt);
		// a clear strip for it, whatever the district put here (a rack, a pillar)
		for (int dx = -1; dx <= 4; dx++) for (int dz = -1; dz <= 1; dz++) for (int dy = 0; dy < 3; dy++)
			level.setBlock(belt.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		for (int i = 0; i < 3; i++) {
			level.setBlock(belt.east(i), Level1Things.CONVEYOR.defaultBlockState().setValue(ConveyorBlock.FACING, Direction.EAST)
					.setValue(ConveyorBlock.RUNNING, true), Block.UPDATE_ALL);
		}
		ItemEntity[] item = new ItemEntity[1];
		double startX = belt.getX() + 0.5;
		new Steps(helper, c)
				.waitFor(20, () -> level.getBrightness(LightLayer.BLOCK, lamp.above()) >= WorkLightBlock.DIM - 1,
						ok -> c.check(ok, "things: a lit work light is real block light (" + level.getBrightness(LightLayer.BLOCK, lamp.above()) + ")"))
				// once the chunk ticks its entities (a moment after the player arrives), a dropped thing on the belt
				.waitFor(400, () -> level.isPositionEntityTicking(belt), ok -> c.check(ok, "things: the belt's chunk ticks its entities"))
				.then(() -> {
					item[0] = new ItemEntity(level, startX, y + 0.7, belt.getZ() + 0.5, new ItemStack(BackroomsItems.SCRAP_METAL));
					item[0].setPickUpDelay(32767);
					item[0].setDeltaMovement(0, 0, 0);
					level.addFreshEntity(item[0]);
				})
				.waitFor(80, () -> item[0].getX() - startX > 1.5, ok -> c.check(ok, "things: the running conveyor carries a dropped thing east ("
						+ String.format("%.1f", item[0].getX() - startX) + " blocks, at " + item[0].position() + ")"))
				.waitFor(800, () -> !level.getBlockState(lamp).getValue(WorkLightBlock.LIT), ok ->
						c.check(ok && level.getBlockState(lamp).getValue(WorkLightBlock.CHARGE) == 0, "things: on its last step of charge it goes out in 30 s"))
				.then(() -> {
					ItemStack battery = new ItemStack(BackroomsItems.BATTERY);
					use(level, p, lamp, battery);
					c.check(level.getBlockState(lamp).getValue(WorkLightBlock.CHARGE) == 8 && battery.isEmpty(), "things: a battery fills it");
				})
				.run(() -> {
					if (item[0] != null) item[0].discard();
					for (int i = 0; i < 3; i++) level.setBlock(belt.east(i), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
					level.setBlock(lamp, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
					Level1Power.get(level).set(level, d[0], d[1], false, belt);
					Headless.leave(p);
				});
	}

	/** A struck road flare is light 15 held and where it lands when thrown, and burns out. */
	@GameTest(maxTicks = 400)
	public void roadFlare(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = Headless.server(helper).getLevel(Level1.LEVEL);
		Level1Layout l = Level1.layout(level);
		int[] d = darkBesideLanding(l, 4);
		int x0 = d[0] * Level1Layout.DISTRICT + 34, z0 = d[1] * Level1Layout.DISTRICT + 34;
		Headless.loadChunks(level, x0, z0, 16);
		ServerPlayer p = Headless.player(helper, level, x0 + 0.5, l.floorY(x0, z0) + 1, z0 + 0.5);
		ItemStack flares = new ItemStack(Level1Items.ROAD_FLARE, 3);
		p.setItemInHand(InteractionHand.MAIN_HAND, flares);
		Level1Items.ROAD_FLARE.use(level, p, InteractionHand.MAIN_HAND);
		ItemStack lit = p.getMainHandItem();
		c.check(Lights.lit(lit) && lit.getCount() == 1 && p.getInventory().countItem(Level1Items.ROAD_FLARE) == 3,
				"things: striking one flare lights just that one; the rest go back to the inventory");
		final ItemEntity[] thrown = new ItemEntity[1];
		new Steps(helper, c)
				.waitFor(40, () -> level.getBrightness(LightLayer.BLOCK, BlockPos.containing(p.getEyePosition())) >= Lights.FLARE_LEVEL - 1,
						ok -> c.check(ok, "things: a held struck flare lights its holder's head at " + Lights.FLARE_LEVEL))
				.then(() -> {
					p.setYRot(0);
					p.setXRot(10);
					Level1Items.ROAD_FLARE.use(level, p, InteractionHand.MAIN_HAND);
					var found = level.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(3), e -> e.getItem().is(Level1Items.ROAD_FLARE));
					thrown[0] = found.isEmpty() ? null : found.get(0);
					c.check(thrown[0] != null && !p.getMainHandItem().is(Level1Items.ROAD_FLARE), "things: using a lit flare throws it");
				})
				.waitFor(80, () -> thrown[0] != null && thrown[0].onGround()
						&& level.getBrightness(LightLayer.BLOCK, thrown[0].blockPosition()) >= Lights.FLARE_LEVEL - 1,
						ok -> c.check(ok, "things: the thrown flare lies burning, light " + Lights.FLARE_LEVEL + " where it lands ("
								+ (thrown[0] == null ? "none" : thrown[0].onGround() + " " + thrown[0].blockPosition() + " "
								+ level.getBrightness(LightLayer.BLOCK, thrown[0].blockPosition())) + ")"))
				.then(() -> {
					if (thrown[0] != null) thrown[0].getItem().setDamageValue(Level1Items.FLARE_SECONDS - 2);
				})
				.waitFor(120, () -> thrown[0] == null || !thrown[0].isAlive(), ok -> c.check(ok, "things: a flare burns out and is gone"))
				.run(() -> {
					p.getInventory().clearContent();
					Headless.leave(p);
				});
	}

	/**
	 * The details plan over 48 x 48 districts: each furnishing's spacing (one per N blocks, sqrt(area / count)) sits in
	 * its tier (design/rarity/WORLD.md), and a generated chunk holds what the plan says.
	 */
	@GameTest
	public void detailTiers(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = Headless.server(helper).getLevel(Level1.LEVEL);
		Level1Props props = Level1.props(level.getSeed());
		Level1Layout l = props.layout();
		// design/levels/level1/THINGS.md measures seed 0. Other regions deliberately favour different things.
		Level1Props census = new Level1Props(new Level1Layout(0));
		Map<Level1Details.Furnishing, Integer> count = new EnumMap<>(Level1Details.Furnishing.class);
		int n = 48;
		int[] firstForklift = null;
		for (int dx = -n / 2; dx < n / 2; dx++) {
			for (int dz = -n / 2; dz < n / 2; dz++) {
				for (var pl : Level1Details.plan(census, dx, dz)) count.merge(pl.what(), 1, Integer::sum);
				// Check a generated forklift against the running world's own plan.
				if (firstForklift == null) for (var pl : Level1Details.plan(props, dx, dz)) {
					if (pl.what() == Level1Details.Furnishing.FORKLIFT) {
						firstForklift = new int[] {pl.x0(), pl.z0()};
						break;
					}
				}
			}
		}
		double area = (double) n * n * Level1Layout.DISTRICT * Level1Layout.DISTRICT;
		Object[][] tiers = {
				{Level1Details.Furnishing.CARDBOARD, 24.0, 64.0}, {Level1Details.Furnishing.PALLET_JACK, 24.0, 64.0},
				{Level1Details.Furnishing.FORKLIFT, 24.0, 64.0}, {Level1Details.Furnishing.SCISSOR_LIFT, 24.0, 64.0},
				{Level1Details.Furnishing.CONVEYOR, 24.0, 64.0}, {Level1Details.Furnishing.TRAILER, 24.0, 64.0},
				{Level1Details.Furnishing.GENERATOR, 64.0, 160.0}, {Level1Details.Furnishing.VENDING, 64.0, 160.0},
				{Level1Details.Furnishing.BOOTH, 64.0, 160.0}};
		for (Object[] t : tiers) {
			int k = count.getOrDefault((Level1Details.Furnishing) t[0], 0);
			double spacing = k == 0 ? Double.POSITIVE_INFINITY : Math.sqrt(area / k);
			c.check(spacing >= (double) t[1] && spacing <= (double) t[2], "things: " + t[0] + " one per " + Math.round(spacing)
					+ " blocks (" + t[1] + "-" + t[2] + ", " + k + " in " + n + "x" + n + " districts)");
		}
		// the common details, column by column over 12 x 12 districts (tool cages, extinguishers, first aid on pillars too)
		Map<Level1Details.Thing, Integer> per = new EnumMap<>(Level1Details.Thing.class);
		int m = 12;
		long t0 = System.nanoTime();
		for (int x = 0; x < m * Level1Layout.DISTRICT; x++) {
			for (int z = 0; z < m * Level1Layout.DISTRICT; z++) {
				java.util.EnumSet<Level1Details.Thing> here = java.util.EnumSet.noneOf(Level1Details.Thing.class);
				for (Level1Props.Prop pr : census.column(x, z)) {
					if (pr != null && pr.kind() == Level1Props.Kind.DETAIL) here.add(Level1Details.Thing.values()[pr.variant() & 0xFF]);
				}
				for (var t : here) per.merge(t, 1, Integer::sum);
			}
		}
		double colArea = (double) m * m * Level1Layout.DISTRICT * Level1Layout.DISTRICT;
		System.out.println("[headless] things: props.column " + (System.nanoTime() - t0) / (long) colArea + " ns a column (with details)");
		Object[][] common = {
				{Level1Details.Thing.OIL_STAIN, 8.0, 24.0}, {Level1Details.Thing.FLOOR_DRAIN, 8.0, 24.0},
				{Level1Details.Thing.CHAIN, 8.0, 24.0}, {Level1Details.Thing.CARDBOARD_HEAP, 8.0, 24.0},
				{Level1Details.Thing.EXTINGUISHER, 24.0, 64.0}, {Level1Details.Thing.TOOL_CAGE, 24.0, 64.0},
				{Level1Details.Thing.FIRST_AID, 64.0, 160.0}};
		for (Object[] t : common) {
			int k = per.getOrDefault((Level1Details.Thing) t[0], 0);
			double spacing = k == 0 ? Double.POSITIVE_INFINITY : Math.sqrt(colArea / k);
			c.check(spacing >= (double) t[1] && spacing <= (double) t[2], "things: " + t[0] + " one per " + Math.round(spacing)
					+ " blocks (" + t[1] + "-" + t[2] + ", " + k + " columns in " + m + "x" + m + " districts)");
		}
		c.check(firstForklift != null, "things: the plan holds a forklift");
		if (firstForklift != null) {
			Headless.loadChunks(level, firstForklift[0], firstForklift[1], 4);
			BlockPos at = new BlockPos(firstForklift[0], l.floorY(firstForklift[0], firstForklift[1]) + 1, firstForklift[1]);
			c.check(level.getBlockState(at).is(Level1Things.FORKLIFT), "things: the generated world has the forklift where the plan put it (" + at.toShortString() + ")");
		}
		c.done();
	}

	/**
	 * The trailer camp and the sorting line (Level1Landmarks, built by Level1LandmarkBlocks): the camp's trailer with its
	 * door and a work light left on; the line's belt running in a dark district, fed at its start, emptied by the
	 * sorter at its end, and still running when the district's power is thrown off.
	 */
	@GameTest(maxTicks = 660)
	public void campAndLine(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = Headless.server(helper).getLevel(Level1.LEVEL);
		Level1Props props = Level1.props(level.getSeed());
		Level1Layout l = props.layout();
		var camp = props.landmarks().nearest(com.yeyito.backrooms.world.Level1Landmarks.Kind.TRAILER_CAMP, 0, 0, 40);
		var line = props.landmarks().nearest(com.yeyito.backrooms.world.Level1Landmarks.Kind.SORTING_LINE, 0, 0, 40);
		c.check(camp != null && line != null, "things: a trailer camp and a sorting line within 40 districts");
		if (camp == null || line == null) { c.done(); return; }
		Headless.loadChunks(level, camp.centreX(), camp.centreZ(), 1);
		int cf = l.floorY(camp.x0(), camp.z0());
		int doorX = camp.x0() + 4, doorZ = camp.z0() + com.yeyito.backrooms.world.Level1Landmarks.TRAILER_V1 - 2;
		c.check(level.getBlockState(new BlockPos(doorX, cf + 1, doorZ)).is(Level1Things.TRAILER_DOOR), "things: the camp's trailer has its door");
		c.check(level.getBlockState(new BlockPos(camp.x0(), cf + 1, doorZ)).is(Level1Things.TRAILER_SIDING), "things: and its siding");
		BlockPos lamp = new BlockPos(camp.x0() + 1, cf + 1, camp.z0() + com.yeyito.backrooms.world.Level1Landmarks.TRAILER_V0 - 1);
		c.check(level.getBlockState(lamp).is(Level1Things.WORK_LIGHT) && level.getBlockState(lamp).getValue(WorkLightBlock.LIT),
				"things: a work light left on inside");

		int x0 = line.dx() * Level1Layout.DISTRICT, z0 = line.dz() * Level1Layout.DISTRICT;
		BlockPos feed = new BlockPos(x0 + com.yeyito.backrooms.world.Level1Landmarks.LINE_U0, 0, z0 + com.yeyito.backrooms.world.Level1Landmarks.LINE_V);
		feed = feed.atY(l.floorY(feed.getX(), feed.getZ()) + 1);
		BlockPos end = feed.east(com.yeyito.backrooms.world.Level1Landmarks.LINE_U1 - com.yeyito.backrooms.world.Level1Landmarks.LINE_U0);
		Headless.loadChunks(level, feed.getX() + 19, feed.getZ(), 2);
		ServerPlayer p = Headless.player(helper, level, feed.getX() + 6.5, feed.getY(), feed.getZ() + 3.5);
		BlockPos f0 = feed;
		c.check(level.getBlockState(feed).is(Level1Things.CONVEYOR) && level.getBlockState(feed).getValue(ConveyorBlock.RUNNING)
				&& level.getBlockState(end).is(Level1Things.CONVEYOR), "things: the sorting line's belt, running");
		Level1Power.get(level).set(level, line.dx(), line.dz(), true, feed);
		Level1Power.get(level).set(level, line.dx(), line.dz(), false, feed);
		ItemEntity[] probe = {null};
		new Steps(helper, c)
				.waitFor(400, () -> level.isPositionEntityTicking(f0) && level.isPositionEntityTicking(end), ok -> {})
				.then(() -> {
					((ConveyorBlock) Level1Things.CONVEYOR).follow(level, f0, level.getBlockState(f0), false);
					c.check(level.getBlockState(f0).getValue(ConveyorBlock.RUNNING), "things: thrown off, the sorting line still runs");
					level.scheduleTick(f0, Level1Things.CONVEYOR, 1);
				})
				// The power sweep can have started the feed already. A second scheduleTick doesn't
				// override a pending drop, which can be up to 159 ticks away.
				.waitFor(160, () -> !level.getEntitiesOfClass(ItemEntity.class, new AABB(f0).inflate(1.5)).isEmpty(),
						ok -> c.check(ok, "things: the feed drops something on the belt"))
				.then(() -> {
					ItemEntity it = new ItemEntity(level, end.getX() + 0.3, end.getY() + 0.7, end.getZ() + 0.5, new ItemStack(BackroomsItems.SCRAP_METAL));
					it.setDeltaMovement(0, 0, 0);
					probe[0] = it;
					level.addFreshEntity(it);
				})
				// Other cargo may be arriving at the same time. The sorter must actually take this one.
				.waitFor(60, () -> probe[0].isRemoved(),
						ok -> c.check(ok, "things: what rides off the end goes into the sorter"))
				.run(() -> {
					for (ItemEntity it : level.getEntitiesOfClass(ItemEntity.class, new AABB(f0).inflate(48))) it.discard();
					Headless.leave(p);
				});
	}

	/** Every Level 1 container table rolls something real, and the tool cage's is never empty. */
	@GameTest
	public void lootTables(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = Headless.server(helper).getLevel(Level1.LEVEL);
		for (Level1Loot.Table t : Level1Loot.Table.values()) {
			var table = level.getServer().reloadableRegistries().getLootTable(t.key);
			int empty = 0, total = 0;
			for (int i = 0; i < 200; i++) {
				LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).create(LootContextParamSets.CHEST);
				var items = table.getRandomItems(params, i);
				if (items.isEmpty()) empty++;
				total += items.size();
			}
			c.check(total > 0, "things: loot table " + t.name().toLowerCase() + " gives something (" + total + " stacks in 200 rolls)");
			if (t == Level1Loot.Table.TOOL_CAGE || t == Level1Loot.Table.TOOL_CAGE_MACHINE) c.check(empty == 0, "things: a tool cage is never empty");
			if (t.withFuse != null) {
				var fused = level.getServer().reloadableRegistries().getLootTable(t.withFuse);
				LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).create(LootContextParamSets.CHEST);
				c.check(fused.getRandomItems(params, 7).stream().anyMatch(it -> it.is(BackroomsItems.FUSE)),
						"things: loot table " + t.name().toLowerCase() + "_fuse holds a fuse");
			}
		}
		c.done();
	}

	/**
	 * No container in a landing's district or its eight neighbours holds a fuse, besides the camp's first pallet (one
	 * per landing); further out some do. Every container the generator would fill, props and landmarks, around the
	 * nine landings nearest the origin.
	 */
	@GameTest
	public void fusesAwayFromLandings(GameTestHelper helper) {
		Checks c = new Checks(helper);
		Level1Props props = Level1.props(Headless.server(helper).getLevel(Level1.LEVEL).getSeed());
		Level1Layout l = props.layout();
		int near = 0, nearFuses = 0, far = 0, farFuses = 0;
		for (int sx = -1; sx <= 1; sx++) {
			for (int sz = -1; sz <= 1; sz++) {
				int[] s = l.sector(sx * Level1Layout.SECTOR, sz * Level1Layout.SECTOR);
				for (int dx = s[0] - 1; dx <= s[0] + 1; dx++) {
					for (int dz = s[1] - 1; dz <= s[1] + 1; dz++) {
						// Adjacent sectors can have neighbouring landings. Each has its own guaranteed fuse.
						int camps = 0;
						for (var key : containers(props, dx, dz)) {
							near++;
							if (key.equals(Level1Loot.Table.CAMP.key) && l.landing(dx, dz)) camps++;
							else if (Level1Loot.fuse(key)) nearFuses++;
						}
						if (l.landing(dx, dz)) c.check(camps == 1, "loot: landing " + dx + "," + dz + " has one camp fuse (" + camps + ")");
					}
				}
				if (sx == 0 && sz == 0) {
					for (int dx = s[0] - 3; dx <= s[0] + 3; dx++) {
						for (int dz = s[1] - 3; dz <= s[1] + 3; dz++) {
							if (l.landingRing(dx, dz) < 2) continue;
							for (var key : containers(props, dx, dz)) {
								far++;
								if (Level1Loot.fuse(key)) farFuses++;
							}
						}
					}
				}
			}
		}
		c.check(near > 500 && nearFuses == 0, "loot: no fuses near a landing but the camp's (" + nearFuses + " in " + near + " containers)");
		c.check(farFuses > 0, "loot: fuses further out (" + farFuses + " in " + far + " containers)");
		c.done();
	}

	/** The loot tables of district (dx, dz)'s containers, as the chunk generator gives them. */
	static List<net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable>> containers(Level1Props props, int dx, int dz) {
		Level1Layout l = props.layout();
		var out = new java.util.ArrayList<net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable>>();
		for (int x = dx * Level1Layout.DISTRICT; x < (dx + 1) * Level1Layout.DISTRICT; x++) {
			for (int z = dz * Level1Layout.DISTRICT; z < (dz + 1) * Level1Layout.DISTRICT; z++) {
				int floor = l.floorY(x, z);
				if (props.landmarks().covers(x, z)) {
					for (int h = 0; h < l.ceilingY(x, z) - floor; h++) {
						var key = Level1LandmarkBlocks.loot(props, x, floor + h, z);
						if (key != null) out.add(key);
					}
					continue;
				}
				Level1Props.Prop[] col = props.column(x, z);
				for (int h = 0; h < col.length; h++) {
					if (col[h] == null || col[h].stock() == Level1Props.Stock.NONE) continue;
					var key = Level1Loot.key(l, col[h], x, h, z);
					if (key != null) out.add(key);
				}
			}
		}
		return out;
	}
}
