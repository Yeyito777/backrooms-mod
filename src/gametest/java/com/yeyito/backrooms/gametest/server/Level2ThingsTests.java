package com.yeyito.backrooms.gametest.server;

import com.yeyito.backrooms.block.level0.Level0Storage;
import com.yeyito.backrooms.block.level0.StorageBlockEntity;
import com.yeyito.backrooms.block.level2.CrackedJointBlock;
import com.yeyito.backrooms.block.level2.FloorHatchBlock;
import com.yeyito.backrooms.block.level2.GateValveBlock;
import com.yeyito.backrooms.block.level2.Level2Blocks;
import com.yeyito.backrooms.block.level2.Level2Things;
import com.yeyito.backrooms.block.level2.Level2WorldBlocks;
import com.yeyito.backrooms.block.level2.LineColour;
import com.yeyito.backrooms.block.level2.PressureDoorBlock;
import com.yeyito.backrooms.block.level2.ReliefValveBlock;
import com.yeyito.backrooms.block.level2.ShowerBlock;
import com.yeyito.backrooms.block.level2.SumpPumpBlock;
import com.yeyito.backrooms.block.level2.ToolCribBlock;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Health;
import com.yeyito.backrooms.item.Level2Items;
import com.yeyito.backrooms.item.PressureGaugeItem;
import com.yeyito.backrooms.player.Vitals;
import com.yeyito.backrooms.world.Level2;
import com.yeyito.backrooms.world.Level2Details;
import com.yeyito.backrooms.world.Level2Heat;
import com.yeyito.backrooms.world.Level2Layout;
import com.yeyito.backrooms.world.Level2Pressure;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Level 2's things (the things lane, design/levels/level2/THINGS.md): each item and fixture doing its job against
 * Level2Pressure and the heat, the details as generated, the census of their tiers and the new loot tables. Pictures:
 * Level2ThingsQa (scripts/qa level2things).
 */
public class Level2ThingsTests {
	static ServerLevel level(GameTestHelper helper) {
		return Headless.server(helper).getLevel(Level2.LEVEL);
	}

	static Level2Layout layout(ServerLevel level) {
		return Level2Pressure.layout(level);
	}

	/** A plain node's centre in sector (sx, sz), its chunks loaded, a 5 x 5 x 3 space cleared round it: somewhere to put things down. */
	static BlockPos roomCentre(ServerLevel level, int sx, int sz) {
		Level2Layout l = layout(level);
		Level2Layout.Sector s = l.sector(sx, sz);
		for (int i = 0; i < Level2Layout.N; i++) {
			for (int j = 0; j < Level2Layout.N; j++) {
				int x = s.originX() + i * Level2Layout.GRID + 4, z = s.originZ() + j * Level2Layout.GRID + 4;
				if (l.kindAt(x, z) != Level2Layout.K_PLAIN || !l.nodeOpen(Math.floorDiv(x, 8), Math.floorDiv(z, 8))) continue;
				Headless.loadChunks(level, x, z, 20);
				BlockPos p = new BlockPos(x, Level2Layout.FLOOR_Y + 1, z);
				for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int dy = 0; dy < 3; dy++)
					level.setBlock(p.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
				return p;
			}
		}
		return null;
	}

	static BlockHitResult hit(BlockPos p) {
		return new BlockHitResult(Vec3.atCenterOf(p), Direction.UP, p, false);
	}

	static void use(ServerLevel level, ServerPlayer p, BlockPos pos, ItemStack stack) {
		p.setItemInHand(InteractionHand.MAIN_HAND, stack);
		BlockState s = level.getBlockState(pos);
		var r = s.useItemOn(stack, level, p, InteractionHand.MAIN_HAND, hit(pos));
		if (r instanceof net.minecraft.world.InteractionResult.TryEmptyHandInteraction) s.useWithoutItem(level, p, hit(pos));
	}

	static ServerPlayer player(GameTestHelper helper, ServerLevel level, BlockPos at) {
		ServerPlayer p = Headless.player(helper, level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		p.hasChangedDimension();
		return p;
	}

	private static float burns(ServerPlayer p, BodyPart... parts) {
		var b = Health.body(p);
		float sum = 0;
		for (BodyPart bp : parts.length == 0 ? BodyPart.values() : parts) sum += b.part(bp).burn;
		return sum;
	}

	/** Steam through Level2Pressure.scald: the steam mask keeps it off the head, the heat suit off the body; bare skin burns. */
	@GameTest
	public void steamGear(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = level(helper);
		BlockPos at = roomCentre(level, 0, 1);
		float[] took = new float[4], body = new float[4];
		float headWithMask = 0;
		for (int kit = 0; kit < 4; kit++) {
			ServerPlayer p = player(helper, level, at);
			if ((kit & 1) != 0) p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Level2Items.STEAM_MASK));
			if ((kit & 2) != 0) p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Level2Items.HEAT_SUIT));
			for (int i = 0; i < 40; i++) {
				p.damageCooldownTime = 0;
				Level2Pressure.scald(level, p, Level2Pressure.steam(level), 1.0F);
			}
			took[kit] = burns(p);
			body[kit] = took[kit] - burns(p, BodyPart.HEAD);
			if (kit == 1) headWithMask = burns(p, BodyPart.HEAD);
			if (kit == 3) c.check(p.getItemBySlot(EquipmentSlot.HEAD).getDamageValue() > 0 && p.getItemBySlot(EquipmentSlot.CHEST).getDamageValue() > 0,
					"things: the mask and the suit wear in steam");
			Headless.leave(p);
		}
		c.check(took[0] > 0, "things: bare, steam burns (" + took[0] + ")");
		c.check(headWithMask == 0, "things: with the steam mask, never on the head");
		c.check(took[1] < took[0] * 0.75F, "things: the steam mask takes a good part off (" + took[1] + " of " + took[0] + ")");
		// the suit leaves the head bare, and which part a hit lands on is random: judge it on the body it covers
		c.check(body[2] < body[0] * 0.5F, "things: the heat suit takes most of it off the body (" + body[2] + " of " + body[0] + ")");
		c.check(took[3] < took[0] * 0.2F, "things: both: steam barely touches you (" + took[3] + " of " + took[0] + ")");
		c.done();
	}

	/** Plumber's tape seals a cracked joint for a while, then pops; a pipe patch still seals it for good. */
	@GameTest
	public void plumbersTape(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = level(helper);
		BlockPos at = roomCentre(level, 1, 1);
		BlockPos joint = at.above(2);
		level.setBlock(joint, Level2Blocks.CRACKED_JOINT.defaultBlockState().setValue(CrackedJointBlock.LIVE, true), Block.UPDATE_ALL);
		ServerPlayer p = player(helper, level, at);
		use(level, p, joint, new ItemStack(Level2Items.PLUMBERS_TAPE, 2));
		BlockState s = level.getBlockState(joint);
		c.check(s.getValue(CrackedJointBlock.TAPED) && !s.getValue(CrackedJointBlock.LIVE) && CrackedJointBlock.sealed(s), "things: tape seals a live joint");
		c.check(p.getMainHandItem().getCount() == 1, "things: one roll used");
		c.check(level.getBlockTicks().hasScheduledTick(joint, Level2Blocks.CRACKED_JOINT), "things: the tape's give is scheduled");
		s.tick(level, joint, level.getRandom());
		s = level.getBlockState(joint);
		c.check(!s.getValue(CrackedJointBlock.TAPED) && !CrackedJointBlock.sealed(s), "things: when it gives, the joint is open again");
		use(level, p, joint, new ItemStack(Level2Items.PLUMBERS_TAPE));
		use(level, p, joint, new ItemStack(com.yeyito.backrooms.item.BackroomsItems.PIPE_PATCH));
		s = level.getBlockState(joint);
		c.check(s.getValue(CrackedJointBlock.PATCHED) && !s.getValue(CrackedJointBlock.TAPED), "things: a patch over tape seals it for good");
		Headless.leave(p);
		c.done();
	}

	/** The pressure gauge reads a line from its pipe; the portable valve handle on a gate valve turns the line. */
	@GameTest
	public void gaugeAndGateValve(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = level(helper);
		BlockPos at = roomCentre(level, 2, 1);
		Level2Layout l = layout(level);
		Level2Layout.Sector s = l.sectorAt(at.getX(), at.getZ());
		Level2Pressure pr = Level2Pressure.get(level);
		int line = 0;
		LineColour colour = LineColour.of(s.lines[line].colour);
		pr.set(s, line, false, 0);
		BlockPos pipe = at.above(2), valve = at.above(2).east();
		level.setBlock(pipe, Level2Blocks.STEAM_PIPE.defaultBlockState().setValue(LineColour.PROPERTY, colour), Block.UPDATE_ALL);
		level.setBlock(valve, Level2Things.GATE_VALVE.defaultBlockState().setValue(LineColour.LINES, colour), Block.UPDATE_ALL);
		ServerPlayer p = player(helper, level, at);
		ItemStack gauge = new ItemStack(Level2Items.PRESSURE_GAUGE);
		p.setItemInHand(InteractionHand.MAIN_HAND, gauge);
		gauge.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, hit(pipe)));
		c.check(PressureGaugeItem.needle(gauge) == 0, "things: the gauge reads a dead line empty");
		use(level, p, valve, ItemStack.EMPTY);
		c.check(!pr.live(s, line), "things: bare hands can't turn a gate valve");
		use(level, p, valve, new ItemStack(Level2Items.PORTABLE_VALVE_HANDLE));
		c.check(pr.live(s, line), "things: the valve handle on a gate valve turns its line live");
		pr.set(s, line, true, 3);
		p.setItemInHand(InteractionHand.MAIN_HAND, gauge);
		gauge.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, hit(valve)));
		c.check(PressureGaugeItem.needle(gauge) == 3, "things: the gauge on the gate valve reads the line's pressure (" + PressureGaugeItem.needle(gauge) + ")");
		c.check(GateValveBlock.turn(level, valve, level.getBlockState(valve)) == false && !pr.live(s, line), "things: and turns it dead again");
		Headless.leave(p);
		c.done();
	}

	/** A relief valve vents its line: no pressure for a while, then it builds back; its blow-down scalds who stands under it. */
	@GameTest(maxTicks = 900)
	public void reliefValve(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = level(helper);
		BlockPos at = roomCentre(level, 3, 1);
		Level2Layout.Sector s = layout(level).sectorAt(at.getX(), at.getZ());
		Level2Pressure pr = Level2Pressure.get(level);
		int line = 1;
		pr.set(s, line, true, Level2Pressure.FULL);
		BlockPos valve = at.above(1).north();
		BlockState st = Level2Things.RELIEF_VALVE.defaultBlockState().setValue(ReliefValveBlock.FACING, Direction.SOUTH)
				.setValue(LineColour.LINES, LineColour.of(s.lines[line].colour));
		level.setBlock(valve, st, Block.UPDATE_ALL);
		ServerPlayer p = player(helper, level, at);
		float before = burns(p);
		c.check(ReliefValveBlock.pull(level, valve, st), "things: pulled on a line with pressure, it blows");
		c.check(pr.pressure(s, line) == 0 && Level2Pressure.venting(level, s, line), "things: the line has nothing left at once");
		new Steps(helper, c)
				.idle(30)
				.then(() -> {
					c.check(burns(p) > before, "things: standing under the horn, the blow-down scalds");
					c.check(pr.pressure(s, line) == 0, "things: while it vents, the pressure stays down");
				})
				.waitFor(ReliefValveBlock.VENT_TICKS + 120, () -> pr.pressure(s, line) == Level2Pressure.FULL,
						ok -> c.check(ok && pr.live(s, line), "things: after the vent the line builds back to full by itself"))
				.run(() -> Headless.leave(p));
	}

	/** The master valve key cranks a pressure door open whatever its line does, for a minute. */
	@GameTest(maxTicks = 1700)
	public void masterValveKey(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = level(helper);
		Level2Layout l = layout(level);
		Level2Layout.Sector s = l.sector(4, 1);
		Level2Layout.Door door = null;
		for (Level2Layout.Door d : s.doors) if (d.line() < 0) door = d;
		c.check(door != null, "things: the boiler room door in sector (4, 1)");
		if (door == null) { c.done(); return; }
		Level2Layout.Door d = door;
		Level2Layout.Sector sec = s;
		for (int line = 0; line < 3; line++) Level2Pressure.get(level).set(sec, line, false, 0);
		Headless.loadChunks(level, d.x(), d.z(), 24);
		BlockPos centre = new BlockPos(d.x(), Level2Layout.FLOOR_Y + 1, d.z());
		ServerPlayer p = player(helper, level, centre.offset(d.alongX() ? 2 : 0, 0, d.alongX() ? 0 : 2));
		new Steps(helper, c)
				.waitFor(60, () -> level.getBlockState(centre).is(Level2Blocks.PRESSURE_DOOR) && level.getBlockState(centre).getValue(PressureDoorBlock.LIFT) == 0,
						ok -> c.check(ok, "things: with the lines dead, the boiler door is shut"))
				.then(() -> use(level, p, centre, new ItemStack(Level2Items.MASTER_VALVE_KEY)))
				.waitFor(80, () -> level.getBlockState(centre).getValue(PressureDoorBlock.LIFT) == 3,
						ok -> c.check(ok, "things: the master valve key cranks it open"))
				.idle(PressureDoorBlock.PROP_TICKS - 200)
				.then(() -> c.check(level.getBlockState(centre).getValue(PressureDoorBlock.LIFT) == 3, "things: it stays up while propped"))
				.waitFor(400, () -> level.getBlockState(centre).getValue(PressureDoorBlock.LIFT) == 0,
						ok -> c.check(ok, "things: after a minute it drops again"))
				.run(() -> Headless.leave(p));
	}

	/** A wet rag cools you; the heat suit is hot; a shower cools you and soaks your rags; Vitals reads it all. */
	@GameTest
	public void heat(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = level(helper);
		BlockPos at = roomCentre(level, 5, 1);
		ServerPlayer p = player(helper, level, at);
		c.check(Math.abs(Vitals.thirstFactor(p) - 1f) < 1e-4, "things: no rag, no suit: thirst at the level's rate");
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Level2Items.WET_RAG));
		var r = p.getMainHandItem().use(level, p, InteractionHand.MAIN_HAND);
		if (r instanceof net.minecraft.world.InteractionResult.Success ok && ok.heldItemTransformedTo() != null) p.setItemInHand(InteractionHand.MAIN_HAND, ok.heldItemTransformedTo());
		c.check(Level2Heat.cooled(p) && Math.abs(Vitals.thirstFactor(p) - 0.5f) < 1e-4, "things: a wrung-out wet rag cools you: thirst halved");
		c.check(p.getMainHandItem().is(Level2Items.RAG), "things: and it's a dry rag again");
		p.setAttached(Level2Heat.COOL_UNTIL, 0L);
		p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Level2Items.HEAT_SUIT));
		c.check(Math.abs(Vitals.thirstFactor(p) - 1.25f) < 1e-4, "things: the heat suit is hot: thirst +25%");
		p.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
		BlockPos head = at.above(2).north();
		level.setBlock(head, Level2Things.SHOWER.defaultBlockState().setValue(ShowerBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
		p.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Level2Items.RAG, 2));
		use(level, p, head, ItemStack.EMPTY);
		BlockState sh = level.getBlockState(head);
		c.check(sh.getValue(ShowerBlock.RUNNING) == ShowerBlock.RUN_STEPS, "things: the chain starts the shower");
		sh.tick(level, head, level.getRandom());
		c.check(Level2Heat.cooled(p), "things: standing under it cools you");
		c.check(p.getOffhandItem().is(Level2Items.WET_RAG) && p.getOffhandItem().getCount() == 2, "things: and soaks your rags (" + p.getOffhandItem() + ")");
		Headless.leave(p);
		c.done();
	}

	/** The sump pump takes away the water it can reach, top first; a hatch and a tool crib need the pipe wrench. */
	@GameTest
	public void pumpHatchCrib(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = level(helper);
		BlockPos at = roomCentre(level, 6, 1);
		BlockPos pump = at.offset(0, 0, -2);
		level.setBlock(pump, Level2Things.SUMP_PUMP.defaultBlockState(), Block.UPDATE_ALL);
		int placed = 0;
		for (int dx = -2; dx <= 2; dx++) for (int dz = -1; dz <= 2; dz++) for (int dy = 0; dy < 2; dy++) {
			BlockPos w = at.offset(dx, dy, dz);
			if (level.getBlockState(w).isAir()) { level.setBlock(w, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL); placed++; }
		}
		c.check(SumpPumpBlock.reach(level, pump).size() >= placed, "things: the pump reaches the pool (" + placed + " blocks)");
		int rounds = 0;
		while (!SumpPumpBlock.reach(level, pump).isEmpty() && rounds++ < 40) SumpPumpBlock.drain(level, pump, SumpPumpBlock.PER_STEP);
		c.check(SumpPumpBlock.reach(level, pump).isEmpty(), "things: it drains it dry (" + rounds + " steps)");
		SumpPumpBlock.pull(level, pump, level.getBlockState(pump), true);
		c.check(level.getBlockState(pump).getValue(SumpPumpBlock.RUNNING), "things: a pull that catches starts it");
		// Restoring a running block without its timer should stop it. Only the original pump has fuel.
		BlockState running = level.getBlockState(pump);
		ServerLevel other = Headless.server(helper).overworld();
		BlockState previous = other.getBlockState(pump);
		other.setBlock(pump, running, Block.UPDATE_ALL);
		running.tick(other, pump, other.getRandom());
		c.check(!other.getBlockState(pump).getValue(SumpPumpBlock.RUNNING), "things: another world cannot inherit the pump timer");
		other.setBlock(pump, previous, Block.UPDATE_ALL);
		running.tick(level, pump, level.getRandom());
		c.check(level.getBlockState(pump).getValue(SumpPumpBlock.RUNNING), "things: the original pump is still running");
		level.setBlock(pump, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		level.setBlock(pump, running, Block.UPDATE_ALL);
		running.tick(level, pump, level.getRandom());
		c.check(!level.getBlockState(pump).getValue(SumpPumpBlock.RUNNING), "things: removing the pump clears its timer");

		BlockPos hatch = at.below().east(2);
		level.setBlock(hatch, Level2Things.FLOOR_HATCH.defaultBlockState(), Block.UPDATE_ALL);
		ServerPlayer p = player(helper, level, at);
		use(level, p, hatch, ItemStack.EMPTY);
		c.check(level.getBlockState(hatch).getValue(FloorHatchBlock.BOLTED) && !level.getBlockState(hatch).getValue(FloorHatchBlock.OPEN), "things: a bolted hatch won't lift");
		use(level, p, hatch, new ItemStack(Level2Items.PIPE_WRENCH));
		c.check(!level.getBlockState(hatch).getValue(FloorHatchBlock.BOLTED), "things: the pipe wrench backs the bolts out");
		use(level, p, hatch, ItemStack.EMPTY);
		c.check(level.getBlockState(hatch).getValue(FloorHatchBlock.OPEN), "things: then it lifts by hand");

		BlockPos crib = at.west(2);
		level.setBlock(crib, Level2Things.TOOL_CRIB.defaultBlockState(), Block.UPDATE_ALL);
		use(level, p, crib, ItemStack.EMPTY);
		c.check(level.getBlockState(crib).getValue(ToolCribBlock.BOLTED), "things: a bolted crib only rattles");
		use(level, p, crib, new ItemStack(Level2Items.PIPE_WRENCH));
		c.check(!level.getBlockState(crib).getValue(ToolCribBlock.BOLTED), "things: the wrench opens the crib");
		Headless.leave(p);
		c.done();
	}

	/** What Level2Details says is in a column is what the generator put there; containers get their tables. */
	@GameTest
	public void generated(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = level(helper);
		Level2Layout l = layout(level);
		Set<Level2Details.Thing> seen = new HashSet<>();
		int checked = 0, wrong = 0;
		String firstWrong = "";
		for (int x = 0; x < 256 && seen.size() < Level2Details.Thing.values().length; x++) {
			for (int z = 0; z < 256; z++) {
				for (Level2Details.Placed pl : Level2Details.column(l, x, z)) {
					if (seen.contains(pl.thing()) && checked > 60) continue;
					Headless.loadChunks(level, x, z, 0);
					BlockPos pos = new BlockPos(x, l.floorY(x, z) + pl.dy(), z);
					BlockState want = com.yeyito.backrooms.world.Level2DetailStates.state(pl);
					BlockState got = level.getBlockState(pos);
					// Level2DetailStates.fill only cuts floor details and hatch cubbies into plain concrete.
					// Keep looking for an eligible example instead of counting a preserved floor as a mismatch.
					if (pl.dy() <= 0) {
						BlockState floor = pl.dy() == 0 ? got : level.getBlockState(pos.above());
						if (floor.is(Level2WorldBlocks.BRICK_SETTS) || floor.is(Level2WorldBlocks.FROSTED_FLOOR) || floor.is(Level2Blocks.FLOOR_GRATE)) {
							if (pl.thing() == Level2Details.Thing.CUBBY) c.check(!got.is(Level0Storage.WOODEN_CRATE), "things: no buried crate without a hatch at " + pos);
							continue;
						}
					}
					checked++;
					if (got.getBlock() != want.getBlock()) {
						wrong++;
						if (firstWrong.isEmpty()) firstWrong = pl.thing() + " at " + pos.toShortString() + " is " + got;
					}
					if (got.getBlock() == want.getBlock()) seen.add(pl.thing());
					if (pl.thing() == Level2Details.Thing.CUBBY && level.getBlockEntity(pos) instanceof StorageBlockEntity be)
						c.check(be.getLootTable() != null && be.getLootTable().identifier().getPath().equals("chests/level_2/cubby"), "things: a cubby crate has the cubby table");
				}
			}
		}
		c.check(wrong <= checked / 20, "things: generated details match the plan (" + wrong + " of " + checked + " off" + (firstWrong.isEmpty() ? "" : "; " + firstWrong) + ")");
		c.check(seen.size() >= 12, "things: " + seen.size() + " kinds of detail generated in 256 x 256: " + seen);
		c.done();
	}

	/**
	 * The census (design/rarity/WORLD.md): one per N blocks, N = sqrt(area / count), over 1024 x 1024 of seed 0's layout
	 * (8 x 8 sectors); each detail and furnishing inside its tier's band. Rooms' furnishings count once a room.
	 */
	@GameTest
	public void detailTiers(GameTestHelper helper) {
		Checks c = new Checks(helper);
		Level2Layout l = new Level2Layout(0);
		int size = 1024;
		Map<Level2Details.Thing, Integer> count = new EnumMap<>(Level2Details.Thing.class);
		for (int x = 0; x < size; x++) for (int z = 0; z < size; z++)
			for (Level2Details.Placed p : Level2Details.column(l, x, z)) {
				if (p.thing() == Level2Details.Thing.FALLEN_PIPE && p.part() != 0) continue;
				count.merge(p.thing(), 1, Integer::sum);
			}
		Map<Level2Details.Furnishing, Integer> rooms = new EnumMap<>(Level2Details.Furnishing.class);
		for (int I = 0; I < size / 8; I++) for (int J = 0; J < size / 8; J++) rooms.merge(Level2Details.furnishing(l, I, J), 1, Integer::sum);
		double area = (double) size * size;
		StringBuilder census = new StringBuilder();
		java.util.function.BiFunction<String, Integer, Double> n = (name, k) -> {
			double v = k == null || k == 0 ? Double.POSITIVE_INFINITY : Math.sqrt(area / k);
			census.append(String.format(" %s %d N=%.0f;", name, k == null ? 0 : k, v));
			return v;
		};
		// common < 24, uncommon 24-64, rare 64-160
		c.check(n.apply("puddle", count.get(Level2Details.Thing.PUDDLE)) < 24, "census: puddles common");
		c.check(n.apply("soot", count.get(Level2Details.Thing.SOOT)) < 24, "census: soot common");
		c.check(n.apply("drain grate", count.get(Level2Details.Thing.DRAIN_GRATE)) < 24, "census: drain grates common");
		c.check(n.apply("rag pile", count.get(Level2Details.Thing.RAG_PILE)) < 24 + 6, "census: rag piles common (at the edge)");
		double gate = n.apply("gate valve", count.get(Level2Details.Thing.GATE_VALVE));
		c.check(gate >= 24 && gate < 64, "census: gate valves uncommon");
		double fallen = n.apply("fallen pipe", count.get(Level2Details.Thing.FALLEN_PIPE));
		c.check(fallen >= 24 && fallen < 64, "census: fallen pipes uncommon");
		double jb = n.apply("junction box", count.get(Level2Details.Thing.JUNCTION_BOX));
		c.check(jb >= 24 && jb < 64, "census: junction boxes uncommon");
		double hatch = n.apply("floor hatch", count.get(Level2Details.Thing.FLOOR_HATCH));
		c.check(hatch >= 24 && hatch < 160, "census: floor hatches uncommon or rare");
		double pump = n.apply("sump pump", count.get(Level2Details.Thing.SUMP_PUMP));
		c.check(pump >= 24 && pump < 160, "census: sump pumps uncommon or rare");
		double relief = n.apply("relief valve", count.get(Level2Details.Thing.RELIEF_VALVE));
		c.check(relief >= 64 && relief < 160, "census: relief valves rare");
		double crib = n.apply("tool crib", count.get(Level2Details.Thing.TOOL_CRIB));
		c.check(crib >= 64 && crib < 160, "census: tool cribs rare");
		double shower = n.apply("shower block", rooms.get(Level2Details.Furnishing.SHOWERS));
		double nodes = Level2Layout.SECTOR / 8.0;
		c.check(shower >= 64 && shower < 160, "census: shower blocks rare");
		// coal heaps lie only in the furnace works: overall rare-ish, common there (the region's own N is in THINGS.md)
		double coal = n.apply("coal heap", count.get(Level2Details.Thing.COAL_HEAP));
		c.check(coal < 160, "census: coal heaps in the furnace works");
		n.apply("nook locker", count.get(Level2Details.Thing.LOCKER));
		for (Level2Details.Furnishing f : Level2Details.Furnishing.values()) if (f != Level2Details.Furnishing.NONE) n.apply("room:" + f, rooms.get(f));
		System.out.println("[level2 census]" + census);
		c.check(true, "census:" + census);
		c.done();
	}

	/** The new tables: the tool crib gives the level's tools (now and then the master valve key), cubbies and lockers aren't always full. */
	@GameTest
	public void lootTables(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = level(helper);
		Map<String, Set<String>> found = new java.util.HashMap<>();
		Map<String, Integer> empty = new java.util.HashMap<>();
		for (String t : new String[] {"tool_crib", "cubby", "lockers", "overseer", "landing", "locker", "stash", "toolbox"}) {
			LootTable table = level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE,
					Identifier.fromNamespaceAndPath("backrooms", "chests/level_2/" + t)));
			Set<String> items = new HashSet<>();
			int none = 0;
			for (int i = 0; i < 400; i++) {
				var got = table.getRandomItems(new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).create(LootContextParamSets.CHEST), i);
				if (got.isEmpty()) none++;
				for (ItemStack s : got) items.add(BuiltInRegistries.ITEM.getKey(s.getItem()).getPath());
			}
			found.put(t, items);
			empty.put(t, none);
		}
		c.check(found.get("tool_crib").containsAll(Set.of("pipe_wrench", "plumbers_tape", "pressure_gauge", "portable_valve_handle", "master_valve_key")),
				"loot: the tool crib holds the level's tools, the master valve key among them " + found.get("tool_crib"));
		c.check(found.get("overseer").contains("master_valve_key") && found.get("overseer").contains("steam_mask"), "loot: the overseer's desk");
		c.check(empty.get("cubby") > 0 && empty.get("lockers") > 0, "loot: some cubbies and lockers are empty (" + empty.get("cubby") + ", " + empty.get("lockers") + " of 400)");
		c.check(found.get("landing").contains("rag") && found.get("landing").contains("valve_key"), "loot: the landing crate always has a rag and a valve key");
		Set<String> all = new HashSet<>();
		found.values().forEach(all::addAll);
		c.check(all.size() >= 30, "loot: " + all.size() + " distinct items across Level 2's tables");
		for (String item : new String[] {"pipe_wrench", "rag", "wet_rag", "plumbers_tape", "pressure_gauge", "heat_suit", "steam_mask", "portable_valve_handle", "master_valve_key"})
			c.check(all.contains(item), "loot: " + item + " turns up in Level 2's containers");
		c.done();
	}
}
