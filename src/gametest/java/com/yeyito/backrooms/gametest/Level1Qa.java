package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.block.level1.BreakerBoxBlock;
import com.yeyito.backrooms.block.level1.FreightLiftBlockEntity;
import com.yeyito.backrooms.block.level1.IndustrialLampBlock;
import com.yeyito.backrooms.block.level1.Level1Blocks;
import com.yeyito.backrooms.block.level1.LiftGateBlock;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.player.Vitals;
import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Layout;
import com.yeyito.backrooms.world.Level1Power;
import com.yeyito.backrooms.world.Level1Props;
import com.yeyito.backrooms.world.Levels;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * BACKROOMS_QA=level1: Level 1 in the running game. Goes down from Level 0 (Levels.descend) and lands in the lit
 * landing; views of the landing, racks, cages and the lift in the dark; then the verb and the exit: fuses into the
 * lift district's breaker (refused short of fuses), the handle thrown, the lamps sweeping on, sanity draining in the
 * dark and coming back in the light, a fuse pulled and put back on the landing's box, the lift called (refused
 * without power), boarded, its gate closing and the descent (into Level 2 when it exists, else descend was called).
 */
final class Level1Qa {
	private Level1Qa() {}

	private static void check(boolean ok, String what) {
		ClickQa.check(ok, "level1: " + what);
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		long seed = server.computeOnServer(s -> s.overworld().getSeed());
		Level1Props props = Level1.props(seed);
		Level1Layout l = props.layout();

		// Down from Level 0, from the spawn column.
		int[] spawn = server.computeOnServer(s -> {
			ServerPlayer p = player(s);
			BlockPos from = p.blockPosition();
			return Levels.descend(p) ? new int[] {from.getX(), from.getZ()} : null;
		});
		check(spawn != null, "Levels.descend from Level 0 goes somewhere");
		if (spawn == null) return;
		ctx.waitTicks(20);
		world.getConnection().waitForChunksRender();
		ctx.waitTicks(80);
		String dim = server.computeOnServer(s -> player(s).level().dimension().identifier().toString());
		check(dim.equals(Level1.ID.toString()), "arrived in " + dim);
		if (!dim.equals(Level1.ID.toString())) return;
		Vec3 at = server.computeOnServer(s -> player(s).position());
		Levels.Landing want = Level1.arrival(seed, spawn[0], spawn[1]);
		check(at.distanceTo(want.feet()) < 1.5, "landed at the sector's landing " + fmt(at) + " (want " + fmt(want.feet()) + ")");
		int dx = Level1Layout.district((int) Math.floor(at.x)), dz = Level1Layout.district((int) Math.floor(at.z));
		check(l.landing(dx, dz), "the landing district is the sector's landing");
		int light = server.computeOnServer(s -> level(s).getMaxLocalRawBrightness(BlockPos.containing(player(s).getEyePosition())));
		check(light > Vitals.DARK_LIGHT, "the landing is lit (light " + light + " at the eyes)");
		String hum = ctx.computeOnClient(mc -> {
			var loop = mc.level.environmentAttributes().getValue(EnvironmentAttributes.AMBIENT_SOUNDS, mc.player.position()).loop();
			return loop.isPresent() ? loop.get().value().location().toString() : "none";
		});
		check(hum.equals("backrooms:ambient.level_1.hum"), "the ambient loop is Level 1's drone (" + hum + ")");
		boolean campFuse = server.computeOnServer(s -> {
			int[] c = Level1Layout.CAMP[0];
			BlockPos p = new BlockPos(dx * Level1Layout.DISTRICT + c[0], 1, dz * Level1Layout.DISTRICT + c[1]);
			return level(s).getBlockState(p).is(Level1Blocks.PALLET_CRATE);
		});
		check(campFuse, "the camp's first pallet crate stands by the middle pillar");

		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		tp(ctx, world, at.x, at.z, want.yaw(), 5);
		Qa.shot(ctx, "level1-0-arrival");
		tp(ctx, world, at.x, at.z, want.yaw() + 180, 0);
		Qa.shot(ctx, "level1-1-arrival-back");
		tp(ctx, world, at.x - 3, at.z + 2, want.yaw() + 20, -40);
		Qa.shot(ctx, "level1-2-lamps");

		int[] lift = {l.sector(dx, dz)[2], l.sector(dx, dz)[3]};
		int[] lc = Level1Layout.liftCentre(lift[0], lift[1]);
		int f = l.liftFacing(lift[0], lift[1]);
		int[] front = clearView(l, lc, f);
		float faceLift = Direction.from2DDataValue(f).getOpposite().toYRot();
		tp(ctx, world, lc[0] + front[0] + 0.5, lc[1] + front[1] + 0.5, faceLift, -6);
		Qa.shot(ctx, "level1-3-lift-dark-far");
		int[] near = Level1Props.liftXZ(f, 0, 6);
		tp(ctx, world, lc[0] + near[0] + 0.5, lc[1] + near[1] + 0.5, faceLift, -3);
		Qa.shot(ctx, "level1-4-lift-dark-near");
		int[] known = null;
		for (int i = 0; i < 200 && known == null; i += 10) {
			ctx.waitTicks(10);
			known = ctx.computeOnClient(mc -> com.yeyito.backrooms.client.level.KnownExits.rows(mc.level.dimension().identifier()).stream()
					.filter(r -> r.name().equals("Freight lift")).map(r -> r.at()).findFirst().orElse(null));
		}
		check(known != null && known[0] == lc[0] && known[1] == lc[1],
				"the Level tab knows the freight lift once its beacons are in view (" + (known == null ? "none" : known[0] + "," + known[1]) + ")");

		districtShot(ctx, world, l, dx, dz, Level1Layout.Kind.RACKS, "level1-5-racks");
		districtShot(ctx, world, l, dx, dz, Level1Layout.Kind.CAGES, "level1-6-cages");
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });

		server.runCommand("gamemode survival @a");
		sanityDark(ctx, world, lc, near);

		// The lift district's breaker: three fuses, refused short of them.
		int[] b = props.liftBreaker(lift[0], lift[1]);
		BlockPos box = new BlockPos(b[0], b[1], b[2]);
		Direction bf = Direction.from2DDataValue(b[3]);
		BlockState s0 = server.computeOnServer(s -> level(s).getBlockState(box));
		check(s0.is(Level1Blocks.BREAKER_BOX) && s0.getValue(BreakerBoxBlock.NEED) == 3 && s0.getValue(BreakerBoxBlock.FUSES) == 0
				&& !s0.getValue(BreakerBoxBlock.POWERED), "the lift's breaker takes 3 fuses and starts empty (" + s0 + ")");
		BlockPos stand = box.relative(bf, 2);
		tp(ctx, world, stand.getX() + 0.5, stand.getZ() + 0.5, bf.getOpposite().toYRot(), 15);
		BlockPos call = new BlockPos(props.liftCall(lift[0], lift[1])[0], 2, props.liftCall(lift[0], lift[1])[2]);
		use(ctx, call, bf);
		check(server.computeOnServer(s -> lift(s, call).phase()) == FreightLiftBlockEntity.Phase.IDLE, "the lift won't come without power");

		server.runCommand("item replace entity @p weapon.mainhand with backrooms:fuse 2");
		ctx.waitTicks(5);
		use(ctx, box, bf);
		use(ctx, box, bf);
		check(server.computeOnServer(s -> level(s).getBlockState(box).getValue(BreakerBoxBlock.FUSES)) == 2, "two fuses seated");
		check(server.computeOnServer(s -> player(s).getMainHandItem().isEmpty()), "the fuses left the hand");
		use(ctx, box, bf);
		check(!server.computeOnServer(s -> level(s).getBlockState(box).getValue(BreakerBoxBlock.POWERED)), "a breaker short of fuses won't throw");
		Qa.shot(ctx, "level1-7-breaker-two-fuses");
		server.runCommand("item replace entity @p weapon.mainhand with backrooms:fuse 1");
		ctx.waitTicks(5);
		use(ctx, box, bf);
		use(ctx, box, bf);
		BlockState s1 = server.computeOnServer(s -> level(s).getBlockState(box));
		check(s1.getValue(BreakerBoxBlock.FUSES) == 3 && s1.getValue(BreakerBoxBlock.POWERED), "three fuses and the handle thrown: " + s1);
		check(server.computeOnServer(s -> Level1Power.get(level(s)).powered(l, lift[0], lift[1])), "the lift's district has power");
		Qa.shot(ctx, "level1-8-breaker-thrown");
		ctx.waitTicks(100);
		int[] lamps = server.computeOnServer(s -> lamps(level(s), l, lift[0], lift[1]));
		check(lamps[0] > 0 && lamps[0] == lamps[1], "the district's loaded lamps came on: " + lamps[0] + " of " + lamps[1]);
		int floorLight = server.computeOnServer(s -> level(s).getMaxLocalRawBrightness(new BlockPos(lc[0] + near[0], 2, lc[1] + near[1])));
		check(floorLight > Vitals.DARK_LIGHT, "in front of the lift is lit now (" + floorLight + ")");
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		int[] mid = Level1Props.liftXZ(f, 0, 9);
		tp(ctx, world, lc[0] + mid[0] + 0.5, lc[1] + mid[1] + 0.5, faceLift, -4);
		Qa.shot(ctx, "level1-9-lift-lit");
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		sanityLight(ctx, world, lc, near);

		pullFuse(ctx, world, props, dx, dz);

		// Call the lift and ride it.
		tp(ctx, world, stand.getX() + 0.5, stand.getZ() + 0.5, bf.getOpposite().toYRot(), 15);
		server.runCommand("item replace entity @p weapon.mainhand with air");
		ctx.waitTicks(5);
		use(ctx, call, bf);
		check(server.computeOnServer(s -> lift(s, call).phase()) == FreightLiftBlockEntity.Phase.OPEN, "the call button opens the gate");
		BlockPos gate = new BlockPos(lc[0] + Level1Props.liftXZ(f, 0, 2)[0], 1, lc[1] + Level1Props.liftXZ(f, 0, 2)[1]);
		check(server.computeOnServer(s -> level(s).getBlockState(gate).getValue(LiftGateBlock.OPEN)), "the gate is open");
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		tp(ctx, world, stand.getX() + 0.5 + bf.getStepX() * 3, stand.getZ() + 0.5 + bf.getStepZ() * 3, faceLift + 25, 0);
		Qa.shot(ctx, "level1-10-gate-open");
		int descents = FreightLiftBlockEntity.descents;
		tp(ctx, world, lc[0] + 0.5, lc[1] + 0.5, Direction.from2DDataValue(f).toYRot(), 0);
		ctx.waitTicks(55);
		check(!server.computeOnServer(s -> level(s).getBlockState(gate).getValue(LiftGateBlock.OPEN)), "the gate closes behind the rider");
		Qa.shot(ctx, "level1-11-in-the-car");
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		boolean deeper = Levels.get(2) != null;
		for (int i = 0; i < 40 && FreightLiftBlockEntity.descents == descents; i++) ctx.waitTicks(5);
		check(FreightLiftBlockEntity.descents == descents + 1, "the lift went down (descend called)");
		ctx.waitTicks(20);
		String after = server.computeOnServer(s -> player(s).level().dimension().identifier().toString());
		if (deeper) {
			check(!after.equals(Level1.ID.toString()), "the rider is on Level 2 now (" + after + ")");
			ctx.waitTicks(60);
			world.getConnection().waitForChunksRender();
			Qa.shot(ctx, "level1-12-arrived-below");
		} else {
			check(after.equals(Level1.ID.toString()) && server.computeOnServer(s -> level(s).getBlockState(gate).getValue(LiftGateBlock.OPEN)),
					"no Level 2 yet: the car stalls and the gate opens again");
		}
		server.runCommand("gamemode creative @a");
	}

	/** The landing's own breaker: thrown off (dark), a fuse pulled, put back, thrown on (lit). */
	private static void pullFuse(ClientGameTestContext ctx, TestSingleplayerContext world, Level1Props props, int dx, int dz) {
		var server = world.getServer();
		int[] b = props.breaker(dx, dz);
		BlockPos box = new BlockPos(b[0], b[1], b[2]);
		Direction bf = Direction.from2DDataValue(b[3]);
		BlockState s0 = server.computeOnServer(s -> level(s).getBlockState(box));
		int need = s0.getValue(BreakerBoxBlock.NEED);
		check(s0.getValue(BreakerBoxBlock.POWERED) && s0.getValue(BreakerBoxBlock.FUSES) == need, "the landing's breaker starts on and full");
		BlockPos stand = box.relative(bf, 2);
		tp(ctx, world, stand.getX() + 0.5, stand.getZ() + 0.5, bf.getOpposite().toYRot(), 15);
		server.runCommand("item replace entity @p weapon.mainhand with air");
		sneakUse(server, box, bf);
		ctx.waitTicks(40);
		check(!server.computeOnServer(s -> level(s).getBlockState(box).getValue(BreakerBoxBlock.POWERED)), "sneak-use throws it off");
		int[] lamps = server.computeOnServer(s -> lamps(level(s), props.layout(), dx, dz));
		check(lamps[0] == 0 && lamps[1] > 0, "the landing went dark (" + lamps[0] + " of " + lamps[1] + " lamps lit)");
		Qa.shot(ctx, "level1-13-landing-dark");
		sneakUse(server, box, bf);
		ctx.waitTicks(5);
		int fuses = server.computeOnServer(s -> player(s).getInventory().countItem(BackroomsItems.FUSE));
		check(fuses == 1 && server.computeOnServer(s -> level(s).getBlockState(box).getValue(BreakerBoxBlock.FUSES)) == need - 1,
				"sneak-use again pulls a fuse into the inventory");
		server.runCommand("item replace entity @p weapon.mainhand with backrooms:fuse 1");
		server.runCommand("clear @p backrooms:fuse");
		server.runCommand("item replace entity @p weapon.mainhand with backrooms:fuse 1");
		ctx.waitTicks(5);
		use(ctx, box, bf);
		use(ctx, box, bf);
		ctx.waitTicks(80);
		lamps = server.computeOnServer(s -> lamps(level(s), props.layout(), dx, dz));
		check(lamps[0] == lamps[1], "back on: " + lamps[0] + " of " + lamps[1] + " lamps lit");
	}

	/** Sanity drains standing in the dark of Level 1 (the lift's district before it has power). */
	private static void sanityDark(ClientGameTestContext ctx, TestSingleplayerContext world, int[] lc, int[] near) {
		tp(ctx, world, lc[0] + near[0] + 0.5, lc[1] + near[1] + 0.5, 0, 0);
		float[] r = world.getServer().computeOnServer(s -> {
			ServerPlayer p = player(s);
			Vitals.setSanity(p, 0.5f);
			Vitals.resetClocks(p);
			boolean dark = Vitals.inDark(p);
			for (int i = 0; i < 1200; i++) Vitals.tick(p);
			return new float[] {dark ? 1 : 0, Vitals.sanity(p)};
		});
		check(r[0] == 1 && r[1] < 0.5f - 0.08f, "a minute in Level 1's dark costs sanity (0.5 -> " + r[1] + ")");
	}

	private static void sanityLight(ClientGameTestContext ctx, TestSingleplayerContext world, int[] lc, int[] near) {
		tp(ctx, world, lc[0] + near[0] + 0.5, lc[1] + near[1] + 0.5, 0, 0);
		float[] r = world.getServer().computeOnServer(s -> {
			ServerPlayer p = player(s);
			float before = Vitals.sanity(p);
			Vitals.resetClocks(p);
			boolean dark = Vitals.inDark(p);
			for (int i = 0; i < 1200; i++) Vitals.tick(p);
			return new float[] {dark ? 1 : 0, before, Vitals.sanity(p)};
		});
		check(r[0] == 0 && r[2] > r[1], "a minute in the light gives it back (" + r[1] + " -> " + r[2] + ")");
	}

	private static void districtShot(ClientGameTestContext ctx, TestSingleplayerContext world, Level1Layout l, int dx, int dz,
			Level1Layout.Kind kind, String name) {
		for (int r = 1; r <= 3; r++) {
			for (int i = -r; i <= r; i++) {
				for (int j = -r; j <= r; j++) {
					if (Math.max(Math.abs(i), Math.abs(j)) != r || l.kind(dx + i, dz + j) != kind) continue;
					int x0 = (dx + i) * Level1Layout.DISTRICT, z0 = (dz + j) * Level1Layout.DISTRICT;
					if (kind == Level1Layout.Kind.RACKS) {
						boolean ax = l.racksAlongX(dx + i, dz + j);
						// stand in an aisle (across offset 3 of 6) at the run's start, looking along it
						double x = ax ? x0 + 6.5 : x0 + 15 + 0.5, z = ax ? z0 + 15 + 0.5 : z0 + 6.5;
						tp(ctx, world, x, z, ax ? -90 : 0, 2);
					} else {
						tp(ctx, world, x0 + 14.5, z0 + 2.5, -30, 4);
					}
					Qa.shot(ctx, name + "-dark");
					world.getServer().runOnServer(s -> {
						ServerLevel level = level(s);
						Level1Power.get(level).set(level, Level1Layout.district((int) player(s).getX()), Level1Layout.district((int) player(s).getZ()), true,
								player(s).blockPosition());
					});
					ctx.waitTicks(90);
					Qa.shot(ctx, name + "-lit");
					return;
				}
			}
		}
		System.out.println("[level1] no " + kind + " district near the landing");
	}

	/** A spot 14-18 blocks in front of the lift with nothing solid between it and the gate. */
	private static int[] clearView(Level1Layout l, int[] lc, int f) {
		for (int v = 16; v >= 10; v--) {
			for (int u : new int[] {0, 1, -1, 3, -3}) {
				boolean clear = true;
				for (int k = 3; k <= v && clear; k++) {
					int[] r = Level1Props.liftXZ(f, u * k / v, k);
					clear = !l.solid(lc[0] + r[0], lc[1] + r[1]) && !l.rack(lc[0] + r[0], lc[1] + r[1]);
				}
				if (clear) return Level1Props.liftXZ(f, u, v);
			}
		}
		return Level1Props.liftXZ(f, 0, 14);
	}

	/** {lit, loaded} lamps of a district. */
	private static int[] lamps(ServerLevel level, Level1Layout l, int dx, int dz) {
		int lit = 0, loaded = 0;
		for (int x = dx * Level1Layout.DISTRICT + 3; x < (dx + 1) * Level1Layout.DISTRICT; x += 6) {
			for (int z = dz * Level1Layout.DISTRICT + 3; z < (dz + 1) * Level1Layout.DISTRICT; z += 6) {
				BlockPos p = new BlockPos(x, Level1Layout.LAMP_Y, z);
				if (!l.lamp(x, z) || !level.isLoaded(p)) continue;
				BlockState s = level.getBlockState(p);
				if (!s.is(Level1Blocks.INDUSTRIAL_LAMP)) continue;
				loaded++;
				if (s.getValue(IndustrialLampBlock.LIT)) lit++;
			}
		}
		return new int[] {lit, loaded};
	}

	/** Right-click the front of a fixture facing {@code face} through the client (the packet path). */
	private static void use(ClientGameTestContext ctx, BlockPos pos, Direction face) {
		ctx.runOnClient(mc -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(pos).add(face.getStepX() * 0.3, 0, face.getStepZ() * 0.3), face, pos, false)));
		ctx.waitTicks(8);
	}

	/** A sneaking right-click with an empty hand, server side (what the server does with the packet while sneaking). */
	private static void sneakUse(MinecraftServer server, BlockPos pos, Direction face) {
		ServerPlayer p = player(server);
		p.setShiftKeyDown(true);
		p.gameMode.useItemOn(p, level(server), ItemStack.EMPTY, InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(pos), face, pos, false));
		p.setShiftKeyDown(false);
	}

	private static void sneakUse(net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server, BlockPos pos, Direction face) {
		server.runOnServer(s -> sneakUse(s, pos, face));
	}

	private static FreightLiftBlockEntity lift(MinecraftServer s, BlockPos call) {
		return (FreightLiftBlockEntity) level(s).getBlockEntity(call);
	}

	private static ServerPlayer player(MinecraftServer s) {
		return s.getPlayerList().getPlayers().get(0);
	}

	private static ServerLevel level(MinecraftServer s) {
		return s.getLevel(Level1.LEVEL);
	}

	private static String fmt(Vec3 v) {
		return String.format("%.1f %.1f %.1f", v.x, v.y, v.z);
	}

	static void tp(ClientGameTestContext ctx, TestSingleplayerContext world, double x, double z, float yaw, float pitch) {
		world.getServer().runCommand("execute in backrooms:level_1 run tp @p " + x + " " + (Level1Layout.FLOOR_Y + 1) + " " + z + " " + yaw + " " + pitch);
		ctx.waitTicks(10);
		world.getConnection().waitForChunksRender();
		ctx.waitTicks(10);
	}
}
