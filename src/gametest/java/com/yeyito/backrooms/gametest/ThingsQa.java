package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.block.level1.BreakerBoxBlock;
import com.yeyito.backrooms.block.level1.ConveyorBlock;
import com.yeyito.backrooms.block.level1.Level1Things;
import com.yeyito.backrooms.block.level1.ToolCageBlock;
import com.yeyito.backrooms.block.level1.VendingMachineBlock;
import com.yeyito.backrooms.block.level1.WorkLightBlock;
import com.yeyito.backrooms.item.Level1Items;
import com.yeyito.backrooms.item.Lights;
import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Details;
import com.yeyito.backrooms.world.Level1Layout;
import com.yeyito.backrooms.world.Level1Power;
import com.yeyito.backrooms.world.Level1Props;
import java.util.EnumMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * BACKROOMS_QA=things: Level 1's details, furnishings and items in the running game (the behaviour itself is checked
 * headless in Level1ThingsTests). Pictures of each furnishing where the generator put it (its district lit for the
 * picture), the wall things on pillars, a faulty breaker sparking, a master fuse and jumper cables on boxes, the
 * multimeter's reading, the road flare held and thrown in the dark, a work light set down in the dark, a vending
 * machine dropping a drink, a tool cage snipped open, a ride along a running conveyor, and the items in the hotbar.
 */
final class ThingsQa {
	private ThingsQa() {}

	private static void check(boolean ok, String what) {
		ClickQa.check(ok, "things: " + what);
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		long seed = server.computeOnServer(s -> s.overworld().getSeed());
		Level1Props props = Level1.props(seed);
		Level1Layout l = props.layout();
		server.runCommand("gamemode creative @a");
		server.runCommand("time set midnight");
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });

		// each furnishing kind: the nearest one the plan put down, its district lit for the picture
		Map<Level1Details.Furnishing, Level1Details.Placed> first = new EnumMap<>(Level1Details.Furnishing.class);
		for (int r = 0; r < 14 && first.size() < Level1Details.Furnishing.values().length - 1; r++) {
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
					for (var p : Level1Details.plan(props, dx, dz)) first.putIfAbsent(p.what(), p);
				}
			}
		}
		for (var e : first.entrySet()) {
			var p = e.getValue();
			int dx = Level1Layout.district(p.x0()), dz = Level1Layout.district(p.z0());
			server.runOnServer(s -> Level1Power.get(level(s)).set(level(s), dx, dz, true, new BlockPos(p.x0(), 1, p.z0())));
			// stand off the bay's long side, looking across at it
			double ax = p.x0() + 0.5 + (p.alongX() ? 1 : 0), az = p.z0() + 0.5 + (p.alongX() ? 0 : 1);
			int back = e.getKey() == Level1Details.Furnishing.TRAILER || e.getKey() == Level1Details.Furnishing.BOOTH ? 9 : 5;
			if (e.getKey() == Level1Details.Furnishing.TRAILER) ax += p.alongX() ? 2 : 0;
			if (e.getKey() == Level1Details.Furnishing.TRAILER) az += p.alongX() ? 0 : 2;
			double sx = ax + (p.alongX() ? 0 : back), sz = az + (p.alongX() ? back : 0);
			float yaw = p.alongX() ? 180 : 90;
			tp(ctx, world, l, sx, sz, yaw, 25);
			ctx.waitTicks(60);
			String name = e.getKey().name().toLowerCase();
			Block want = switch (e.getKey()) {
				case CARDBOARD -> Level1Things.CARDBOARD_HEAP;
				case PALLET_JACK -> Level1Things.PALLET_JACK;
				case FORKLIFT -> Level1Things.FORKLIFT;
				case SCISSOR_LIFT -> Level1Things.SCISSOR_LIFT;
				case CONVEYOR -> Level1Things.CONVEYOR;
				case GENERATOR -> null;
				case VENDING -> Level1Things.VENDING_MACHINE;
				case TRAILER, BOOTH -> Level1Things.TRAILER_SIDING;
				case NONE -> null;
			};
			if (want != null) {
				boolean there = server.computeOnServer(s -> level(s).getBlockState(new BlockPos(p.x0(), l.floorY(p.x0(), p.z0()) + 1, p.z0())).is(want));
				check(there, name + " generated where the plan says (" + p.x0() + ", " + p.z0() + ")");
			}
			Qa.shot(ctx, "things-" + name);
		}

		// a district to work in: dark, beside a lit landing
		int[] d = null;
		for (int sx = 0; sx < 6 && d == null; sx++) {
			int[] s = l.sector(sx * Level1Layout.SECTOR, 0);
			for (int[] n : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
				int dx = s[0] + n[0], dz = s[1] + n[1];
				if (d == null && !l.litAtStart(dx, dz) && !l.lift(dx, dz) && !l.landing(dx, dz)) d = new int[] {dx, dz};
			}
		}
		if (d == null) {
			check(false, "a dark district beside a landing");
			return;
		}
		int ddx = d[0], ddz = d[1];
		int[] b = props.breaker(ddx, ddz);
		BlockPos box = new BlockPos(b[0], l.floorY(b[0], b[2]) + b[1], b[2]);
		Direction bf = Direction.from2DDataValue(b[3]);
		BlockPos stand = box.relative(bf, 2);
		// room in front of the box, whatever the district stood there (a rack run, a cage)
		server.runOnServer(s -> {
			Direction side = bf.getClockWise();
			for (int i = 1; i <= 3; i++) {
				for (int j = -1; j <= 1; j++) {
					BlockPos c = box.relative(bf, i).relative(side, j);
					if (l.pillar(c.getX(), c.getZ()) || l.onWallLine(c.getX(), c.getZ())) continue;
					int fy = l.floorY(c.getX(), c.getZ());
					for (int y = fy + 1; y <= fy + 3; y++) level(s).setBlock(new BlockPos(c.getX(), y, c.getZ()), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
				}
			}
		});

		// a faulty box, sparking
		tp(ctx, world, l, stand.getX() + 0.5, stand.getZ() + 0.5, bf.getOpposite().toYRot(), 10);
		server.runOnServer(s -> level(s).setBlock(box, level(s).getBlockState(box).setValue(BreakerBoxBlock.FAULTY, true)
				.setValue(BreakerBoxBlock.FUSES, 0).setValue(BreakerBoxBlock.NEED, 2), Block.UPDATE_ALL));
		server.runCommand("item replace entity @p weapon.mainhand with backrooms:road_flare");
		ctx.waitTicks(5);
		server.runOnServer(s -> Level1Items.ROAD_FLARE.use(level(s), player(s), InteractionHand.MAIN_HAND));
		ctx.waitTicks(30);
		Qa.shot(ctx, "things-breaker-faulty");
		// the multimeter's reading, with the HUD on
		server.runCommand("item replace entity @p weapon.offhand with backrooms:multimeter");
		server.runCommand("item replace entity @p weapon.mainhand with backrooms:multimeter");
		ctx.waitTicks(5);
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		use(ctx, box, bf);
		ctx.waitTicks(4);
		String bar = ctx.computeOnClient(mc -> {
			try {
				var f = mc.gui.hud.getClass().getDeclaredField("overlayMessageString");
				f.setAccessible(true);
				Object o = f.get(mc.gui.hud);
				return o == null ? "" : ((net.minecraft.network.chat.Component) o).getString();
			} catch (ReflectiveOperationException e) {
				return "unreadable: " + e;
			}
		});
		check(bar.contains("0 / 2") && bar.contains("faulty"), "the multimeter reads the faulty box: '" + bar + "'");
		Qa.shot(ctx, "things-multimeter");
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });

		// a master fuse in, then jumper cables on a fresh box off the lit landing
		server.runCommand("item replace entity @p weapon.mainhand with backrooms:master_fuse");
		server.runCommand("item replace entity @p weapon.offhand with backrooms:work_gloves");
		ctx.waitTicks(5);
		use(ctx, box, bf);
		check(server.computeOnServer(s -> level(s).getBlockState(box).getValue(BreakerBoxBlock.MASTER)), "the master fuse seats from the client");
		server.runCommand("item replace entity @p weapon.mainhand with air");
		ctx.waitTicks(3);
		use(ctx, box, bf);
		check(server.computeOnServer(s -> Level1Power.get(level(s)).powered(l, ddx, ddz)), "thrown on with the master fuse, the district lights");
		ctx.waitTicks(80);
		Qa.shot(ctx, "things-master-fuse");
		server.runOnServer(s -> {
			BreakerBoxBlock.pull(level(s), box);
			level(s).setBlock(box, level(s).getBlockState(box).setValue(BreakerBoxBlock.FAULTY, false), Block.UPDATE_ALL);
		});
		server.runCommand("item replace entity @p weapon.mainhand with backrooms:jumper_cables");
		ctx.waitTicks(5);
		use(ctx, box, bf);
		check(server.computeOnServer(s -> level(s).getBlockState(box).getValue(BreakerBoxBlock.JUMPED)
				&& Level1Power.get(level(s)).powered(l, ddx, ddz)), "jumper cables power the dark district off the landing");
		ctx.waitTicks(80);
		tp(ctx, world, l, stand.getX() + 0.5 - bf.getStepX() * 0.8, stand.getZ() + 0.5 - bf.getStepZ() * 0.8, bf.getOpposite().toYRot(), 20);
		Qa.shot(ctx, "things-jumper-cables");
		// sneak-use with the gloves still on takes the cables back
		server.runCommand("item replace entity @p weapon.offhand with backrooms:work_gloves");
		ctx.waitTicks(3);
		ctx.runOnClient(mc -> mc.options.keyShift.setDown(true));
		ctx.waitTicks(3);
		// what a right click does: the main hand (sneaking with the gloves on: the box), then the off hand
		use(ctx, box, bf);
		ctx.runOnClient(mc -> mc.gameMode.useItemOn(mc.player, InteractionHand.OFF_HAND,
				new BlockHitResult(Vec3.atCenterOf(box).add(bf.getStepX() * 0.4, 0, bf.getStepZ() * 0.4), bf, box, false)));
		ctx.waitTicks(8);
		ctx.runOnClient(mc -> mc.options.keyShift.setDown(false));
		check(!server.computeOnServer(s -> Level1Power.get(level(s)).powered(l, ddx, ddz)), "cables off, the district is dark again");
		ctx.waitTicks(40);

		// in the dark: a road flare held, then thrown; a work light set down and switched on
		int x0 = ddx * Level1Layout.DISTRICT + 30, z0 = ddz * Level1Layout.DISTRICT + 31;
		// a clear patch to work in, whatever the district put there (racks, cages); pillars and their boxes stay
		server.runOnServer(s -> {
			for (int x = x0 - 8; x <= x0 + 8; x++) {
				for (int z = z0 - 8; z <= z0 + 8; z++) {
					if (l.pillar(x, z) || l.onWallLine(x, z)) continue;
					int fy = l.floorY(x, z);
					for (int y = fy + 1; y <= fy + 4; y++) level(s).setBlock(new BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
				}
			}
		});
		server.runCommand("gamemode survival @a");
		server.runCommand("item replace entity @p weapon.offhand with air");
		server.runCommand("item replace entity @p weapon.mainhand with backrooms:road_flare 2");
		tp(ctx, world, l, x0 + 0.5, z0 + 0.5, 0, 10);
		ctx.waitTicks(5);
		server.runOnServer(s -> Level1Items.ROAD_FLARE.use(level(s), player(s), InteractionHand.MAIN_HAND));
		ctx.waitTicks(40);
		int held = server.computeOnServer(s -> level(s).getMaxLocalRawBrightness(BlockPos.containing(player(s).getEyePosition())));
		check(held >= Lights.FLARE_LEVEL - 1, "a held flare lights its holder (" + held + ")");
		Qa.shot(ctx, "things-flare-held");
		server.runOnServer(s -> Level1Items.ROAD_FLARE.use(level(s), player(s), InteractionHand.MAIN_HAND));
		ctx.waitTicks(60);
		tp(ctx, world, l, x0 + 0.5, z0 - 2.5, 0, 25);
		ctx.waitTicks(20);
		Qa.shot(ctx, "things-flare-thrown");
		ctx.waitTicks(20);
		server.runCommand("kill @e[type=item]");
		ctx.waitTicks(40);
		BlockPos lamp = new BlockPos(x0 + 1, l.floorY(x0 + 1, z0 + 4) + 1, z0 + 4);
		server.runOnServer(s -> level(s).setBlock(lamp, Level1Things.WORK_LIGHT.defaultBlockState().setValue(WorkLightBlock.FACING, Direction.NORTH), Block.UPDATE_ALL));
		server.runCommand("item replace entity @p weapon.mainhand with air");
		tp(ctx, world, l, x0 + 0.5, z0 + 1.5, -10, 25);
		use(ctx, lamp, Direction.NORTH);
		check(server.computeOnServer(s -> level(s).getBlockState(lamp).getValue(WorkLightBlock.LIT)), "a work light switches on from the client");
		ctx.waitTicks(30);
		Qa.shot(ctx, "things-work-light");

		// a vending machine with power drops a drink; a tool cage snipped open
		BlockPos vend = new BlockPos(x0 - 4, l.floorY(x0 - 4, z0 + 4) + 1, z0 + 4);
		server.runOnServer(s -> {
			BlockState v = Level1Things.VENDING_MACHINE.defaultBlockState().setValue(VendingMachineBlock.FACING, Direction.NORTH)
					.setValue(VendingMachineBlock.STOCK, 3).setValue(VendingMachineBlock.LIT, true);
			level(s).setBlock(vend, v, Block.UPDATE_ALL);
			level(s).setBlock(vend.above(), v.setValue(VendingMachineBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
		});
		tp(ctx, world, l, vend.getX() + 0.5, vend.getZ() - 2.5, 0, 15);
		use(ctx, vend, Direction.NORTH);
		ctx.waitTicks(20);
		int drinks = server.computeOnServer(s -> level(s).getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
				new net.minecraft.world.phys.AABB(vend).inflate(3)).size());
		check(drinks >= 1, "a press on a lit vending machine drops a drink (" + drinks + ")");
		Qa.shot(ctx, "things-vending");
		BlockPos cage = vend.east(2);
		server.runOnServer(s -> level(s).setBlock(cage, Level1Things.TOOL_CAGE.defaultBlockState().setValue(ToolCageBlock.FACING, Direction.NORTH), Block.UPDATE_ALL));
		server.runCommand("item replace entity @p weapon.mainhand with backrooms:bolt_cutters");
		tp(ctx, world, l, cage.getX() + 0.5, cage.getZ() - 2.5, 0, 20);
		Qa.shot(ctx, "things-tool-cage-locked");
		use(ctx, cage, Direction.NORTH);
		check(!server.computeOnServer(s -> level(s).getBlockState(cage).getValue(ToolCageBlock.LOCKED)), "bolt cutters snip the tool cage's padlock");
		server.runCommand("item replace entity @p weapon.mainhand with air");
		ctx.waitTicks(3);
		use(ctx, cage, Direction.NORTH);
		ctx.waitTicks(10);
		boolean open = ctx.computeOnClient(mc -> mc.player.containerMenu != mc.player.inventoryMenu);
		check(open, "the snipped cage opens");
		ctx.runOnClient(mc -> mc.gui.setScreen(null));
		ctx.waitTicks(5);

		// ride a running conveyor
		BlockPos belt = new BlockPos(x0 + 6, l.floorY(x0 + 6, z0 - 6) + 1, z0 - 6);
		server.runOnServer(s -> {
			Level1Power.get(level(s)).set(level(s), ddx, ddz, true, belt);
			for (int i = 0; i < 6; i++) level(s).setBlock(belt.south(i), Level1Things.CONVEYOR.defaultBlockState()
					.setValue(ConveyorBlock.FACING, Direction.SOUTH).setValue(ConveyorBlock.RUNNING, true), Block.UPDATE_ALL);
		});
		world.getServer().runCommand("execute in backrooms:level_1 run tp @p " + (belt.getX() + 0.5) + " " + (belt.getY() + 0.7) + " " + (belt.getZ() + 0.5) + " 0 20");
		ctx.waitTicks(10);
		double z1 = ctx.computeOnClient(mc -> mc.player.getZ());
		ctx.waitTicks(30);
		double z2 = ctx.computeOnClient(mc -> mc.player.getZ());
		check(z2 - z1 > 1.5, "riding a running conveyor carries you along it (" + String.format("%.1f", z2 - z1) + " blocks)");

		// the items in the hotbar
		String[] items = {"wire_spool", "work_gloves", "road_flare", "work_light", "multimeter", "jumper_cables", "bolt_cutters", "master_fuse"};
		for (int i = 0; i < items.length; i++) server.runCommand("item replace entity @p hotbar." + i + " with backrooms:" + items[i]);
		server.runCommand("item replace entity @p hotbar.8 with air");
		tp(ctx, world, l, x0 + 0.5, z0 + 0.5, 0, 10);
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); mc.player.getInventory().setSelectedSlot(8); });
		ctx.waitTicks(10);
		Qa.shot(ctx, "things-hotbar");
	}

	private static void use(ClientGameTestContext ctx, BlockPos pos, Direction face) {
		ctx.runOnClient(mc -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(pos).add(face.getStepX() * 0.4, 0, face.getStepZ() * 0.4), face, pos, false)));
		ctx.waitTicks(8);
	}

	private static ServerPlayer player(MinecraftServer s) {
		return s.getPlayerList().getPlayers().get(0);
	}

	private static ServerLevel level(MinecraftServer s) {
		return s.getLevel(Level1.LEVEL);
	}

	static void tp(ClientGameTestContext ctx, TestSingleplayerContext world, Level1Layout l, double x, double z, float yaw, float pitch) {
		int y = l.floorY((int) Math.floor(x), (int) Math.floor(z)) + 1;
		world.getServer().runCommand("execute in backrooms:level_1 run tp @p " + x + " " + y + " " + z + " " + yaw + " " + pitch);
		ctx.waitTicks(10);
		world.getConnection().waitForChunksRender();
		ctx.waitTicks(10);
	}
}
