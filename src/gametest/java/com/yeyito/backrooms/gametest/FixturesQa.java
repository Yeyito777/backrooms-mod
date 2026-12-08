package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.block.BackroomsBlocks;
import com.yeyito.backrooms.block.FluorescentLightBlock;
import com.yeyito.backrooms.block.level0.Level0Storage;
import com.yeyito.backrooms.block.level0.OfficeChairBlock;
import com.yeyito.backrooms.entity.SeatEntity;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level0Layout;
import com.yeyito.backrooms.world.Level0Props;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * BACKROOMS_QA=fixtures: Level 0's props doing things. Sits on a generated office chair (through the client, as a
 * player's right click), stands up with sneak and gets thrown off when the chair breaks; puts the lights out around
 * a generated light and back (shots lit and dark, block light measured); breaks a generated barricade by hand and
 * with the crowbar and checks the crowbar is much faster.
 */
final class FixturesQa {
	private FixturesQa() {}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		long seed = world.getServer().computeOnServer(s -> s.overworld().getSeed());
		Level0Props props = new Level0Props(new Level0Layout(seed));
		int[] spawn = Level0.spawnColumn(seed);
		world.getServer().runCommand("gamemode survival @a");
		String sounds = ctx.computeOnClient(mc -> {
			for (String id : new String[] {"block.fluorescent_light.flicker", "block.electrical_outlet.zap", "block.air_vent.draft", "item.crowbar.pry", "item.box_cutter.slice"}) {
				if (mc.getSoundManager().getSoundEvent(net.minecraft.resources.Identifier.fromNamespaceAndPath("backrooms", id)) == null) return "sounds.json has no " + id;
			}
			return null;
		});
		if (sounds != null) throw new AssertionError(sounds);
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		chair(ctx, world, props, spawn);
		lights(ctx, world, props, spawn);
		crowbar(ctx, world, props, spawn);
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
	}

	// ---- chair ----

	private static void chair(ClientGameTestContext ctx, TestSingleplayerContext world, Level0Props props, int[] spawn) {
		int[] c = find(props, spawn, Level0Props.Kind.CHAIR, true);
		if (c == null) throw new AssertionError("no generated chair near the spawn");
		BlockPos pos = new BlockPos(c[0], c[2], c[1]);
		Direction facing = world.getServer().computeOnServer(s -> s.getLevel(Level0.LEVEL).getBlockState(pos).getValue(OfficeChairBlock.FACING));
		int[] stand = beside(props, c, facing);
		face(ctx, world, stand, pos);
		Qa.shot(ctx, "fixtures-chair-0-empty");

		use(ctx, pos);
		String seated = seated(world, pos, facing);
		if (seated != null) throw new AssertionError(seated);
		float clientYaw = ctx.computeOnClient(mc -> mc.player.isPassenger() ? mc.player.getYRot() : Float.NaN);
		if (Float.isNaN(clientYaw)) throw new AssertionError("client does not see the player seated");
		if (Math.abs(net.minecraft.util.Mth.wrapDegrees(clientYaw - facing.toYRot())) > 1) {
			throw new AssertionError("seated facing " + clientYaw + ", chair faces " + facing.toYRot());
		}
		ctx.runOnClient(mc -> mc.player.setXRot(10));
		Qa.shot(ctx, "fixtures-chair-1-seated");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		Qa.shot(ctx, "fixtures-chair-2-seated-back");
		// head turned to the side (the body stays with the chair), so the camera behind it sees the chair side on
		for (float turn : new float[] {90, -90}) {
			ctx.runOnClient(mc -> {
				mc.player.setYRot(facing.toYRot() + turn);
				mc.player.setYHeadRot(facing.toYRot() + turn);
				mc.player.setXRot(15);
			});
			Qa.shot(ctx, "fixtures-chair-3-seated-side" + (turn > 0 ? "-left" : "-right"));
		}
		ctx.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			mc.player.setYRot(facing.toYRot());
		});

		// sneak to stand up
		ctx.getInput().holdKey(o -> o.keyShift);
		ctx.waitTicks(5);
		ctx.getInput().releaseKey(o -> o.keyShift);
		ctx.waitTicks(5);
		String stood = standing(world, pos);
		if (stood != null) throw new AssertionError("after sneaking: " + stood);

		// the chair breaking under you throws you off
		use(ctx, pos);
		if (seated(world, pos, facing) != null) throw new AssertionError("could not sit down a second time");
		BlockState chair = world.getServer().computeOnServer(s -> s.getLevel(Level0.LEVEL).getBlockState(pos));
		world.getServer().runOnServer(s -> s.getLevel(Level0.LEVEL).destroyBlock(pos, false));
		ctx.waitTicks(5);
		String broken = standing(world, pos);
		if (broken != null) throw new AssertionError("after the chair broke: " + broken);
		world.getServer().runOnServer(s -> s.getLevel(Level0.LEVEL).setBlockAndUpdate(pos, chair));
		System.out.println("[FixturesQa] chair at " + pos.toShortString() + " facing " + facing + ": sit, sneak up, thrown off on break OK");
	}

	/** Right-clicks the top of the block at pos through the client's game mode (the packet path a server sees). */
	private static void use(ClientGameTestContext ctx, BlockPos pos) {
		ctx.runOnClient(mc -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
		ctx.waitTicks(10);
	}

	private static String seated(TestSingleplayerContext world, BlockPos pos, Direction facing) {
		return world.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().get(0);
			if (!(p.getVehicle() instanceof SeatEntity seat)) return "not seated after using the chair (vehicle " + p.getVehicle() + ")";
			if (!seat.blockPosition().equals(pos)) return "seat at " + seat.blockPosition() + ", chair at " + pos;
			double want = pos.getY() + OfficeChairBlock.SEAT_HEIGHT - 0.6;
			if (Math.abs(p.getY() - want) > 0.01) return "seated at y " + p.getY() + ", expected " + want;
			if (Math.abs(net.minecraft.util.Mth.wrapDegrees(seat.getYRot() - facing.toYRot())) > 0.5) return "seat faces " + seat.getYRot();
			return null;
		});
	}

	private static String standing(TestSingleplayerContext world, BlockPos pos) {
		return world.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().get(0);
			if (p.isPassenger()) return "still riding " + p.getVehicle();
			List<SeatEntity> left = s.getLevel(Level0.LEVEL).getEntitiesOfClass(SeatEntity.class, new AABB(pos).inflate(2));
			if (!left.isEmpty()) return left.size() + " seat entities left behind";
			if (p.getY() < pos.getY() - 0.01) return "stood up into the floor at y " + p.getY();
			return null;
		});
	}

	// ---- lights ----

	private static void lights(ClientGameTestContext ctx, TestSingleplayerContext world, Level0Props props, int[] spawn) {
		Level0Layout l = props.layout();
		int[] at = null;
		for (int r = 0; r < 80 && at == null; r++) {
			for (int x = spawn[0] - r; x <= spawn[0] + r && at == null; x++) {
				for (int z = spawn[1] - r; z <= spawn[1] + r && at == null; z++) {
					if (l.ceiling(x, z) == Level0Layout.Ceiling.LIGHT && l.floorY(x, z) == Level0Layout.FLOOR_Y
							&& l.ceilingY(x, z) == Level0Layout.CEILING_Y && open(props, x, z)) at = new int[] {x, z};
				}
			}
		}
		if (at == null) throw new AssertionError("no light near the spawn with room to stand under it");
		BlockPos light = new BlockPos(at[0], Level0Layout.CEILING_Y, at[1]);
		BlockPos floor = new BlockPos(at[0], Level0Layout.FLOOR_Y + 1, at[1]);
		Level0Qa.tp(ctx, world, at[0] + 0.5, at[1] + 4.5, 180, -15);
		int litLight = world.getServer().computeOnServer(s -> s.getLevel(Level0.LEVEL).getBrightness(LightLayer.BLOCK, floor));
		Qa.shot(ctx, "fixtures-light-0-lit");

		// every light within 10 blocks out for 6 s, as one dropout
		List<BlockPos> out = new ArrayList<>();
		world.getServer().runOnServer(s -> {
			ServerLevel level = s.getLevel(Level0.LEVEL);
			for (BlockPos p : BlockPos.betweenClosed(light.offset(-10, 0, -10), light.offset(10, 0, 10))) {
				BlockState st = level.getBlockState(p);
				if (st.is(BackroomsBlocks.FLUORESCENT_LIGHT) && st.getValue(FluorescentLightBlock.TUBE) == FluorescentLightBlock.Tube.WORN) {
					FluorescentLightBlock.blackout(level, p.immutable(), st, 120);
					out.add(p.immutable());
				}
			}
		});
		ctx.waitTicks(6);
		int darkLight = world.getServer().computeOnServer(s -> s.getLevel(Level0.LEVEL).getBrightness(LightLayer.BLOCK, floor));
		Qa.shot(ctx, "fixtures-light-1-out");
		if (darkLight > litLight - 5) throw new AssertionError("block light under the light only fell " + litLight + " -> " + darkLight);
		ctx.waitTicks(130);
		String back = world.getServer().computeOnServer(s -> {
			ServerLevel level = s.getLevel(Level0.LEVEL);
			for (BlockPos p : out) if (!level.getBlockState(p).getValue(FluorescentLightBlock.LIT)) return "light at " + p.toShortString() + " did not come back on";
			int now = level.getBrightness(LightLayer.BLOCK, floor);
			return now == litLight ? null : "block light back to " + now + ", was " + litLight;
		});
		if (back != null) throw new AssertionError(back);
		Qa.shot(ctx, "fixtures-light-2-back");

		// a real flicker sequence runs and always ends lit, with nothing left ticking
		world.getServer().runOnServer(s -> {
			ServerLevel level = s.getLevel(Level0.LEVEL);
			for (int i = 0; i < Math.min(6, out.size()); i++) {
				BlockPos p = out.get(i);
				FluorescentLightBlock.flicker(level, p, level.getBlockState(p), level.getRandom());
			}
		});
		ctx.waitTicks(4);
		Qa.shot(ctx, "fixtures-light-3-flickering");
		ctx.waitTicks(160);
		String settled = world.getServer().computeOnServer(s -> {
			ServerLevel level = s.getLevel(Level0.LEVEL);
			for (BlockPos p : out) {
				BlockState st = level.getBlockState(p);
				if (!st.getValue(FluorescentLightBlock.LIT) || st.getValue(FluorescentLightBlock.FLICKER) != 0) return "light at " + p.toShortString() + " ended " + st;
				if (level.getBlockTicks().hasScheduledTick(p, st.getBlock())) return "light at " + p.toShortString() + " still has a tick scheduled";
			}
			return null;
		});
		if (settled != null) throw new AssertionError(settled);
		System.out.println("[FixturesQa] lights at " + light.toShortString() + ": block light " + litLight + " -> " + darkLight + " -> back; " + out.size() + " lights, flicker ends lit");
	}

	// ---- crowbar ----

	private static void crowbar(ClientGameTestContext ctx, TestSingleplayerContext world, Level0Props props, int[] spawn) {
		int[] b = find(props, spawn, Level0Props.Kind.BARRICADE, false);
		if (b == null) throw new AssertionError("no generated barricade near the spawn");
		BlockPos pos = new BlockPos(b[0], b[2], b[1]);
		BlockState barricade = world.getServer().computeOnServer(s -> s.getLevel(Level0.LEVEL).getBlockState(pos));
		Direction facing = barricade.getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING);
		int[] stand = null;
		for (Direction d : new Direction[] {facing, facing.getOpposite()}) {
			int x = b[0] + d.getStepX(), z = b[1] + d.getStepZ();
			if (!props.layout().wall(x, z) && props.column(x, z)[1] == null && props.column(x, z)[2] == null) stand = new int[] {x, z};
		}
		if (stand == null) throw new AssertionError("no room beside the barricade at " + pos.toShortString());
		face(ctx, world, stand, pos);
		Direction face = Direction.getApproximateNearest(stand[0] - b[0], 0, stand[1] - b[1]);

		hold(world, ItemStack.EMPTY);
		int byHand = mine(ctx, world, pos, face);
		world.getServer().runOnServer(s -> s.getLevel(Level0.LEVEL).setBlockAndUpdate(pos, barricade));
		ctx.waitTicks(5);
		hold(world, new ItemStack(BackroomsItems.CROWBAR));
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		ctx.waitTicks(5);
		Qa.shot(ctx, "fixtures-crowbar-0-held");
		int withCrowbar = mine(ctx, world, pos, face);
		System.out.println("[FixturesQa] barricade by hand " + byHand + " ticks, with the crowbar " + withCrowbar + " ticks");
		if (withCrowbar * 3 > byHand) throw new AssertionError("crowbar not much faster: " + withCrowbar + " vs " + byHand + " ticks by hand");
		world.getServer().runOnServer(s -> s.getLevel(Level0.LEVEL).setBlockAndUpdate(pos, barricade));

		String rest = world.getServer().computeOnServer(s -> {
			ServerLevel level = s.getLevel(Level0.LEVEL);
			ServerPlayer p = s.getPlayerList().getPlayers().get(0);
			double dmg = p.getAttributeValue(Attributes.ATTACK_DAMAGE);
			if (dmg < 3 || dmg > 6) return "crowbar attack damage " + dmg + ", want a weak weapon (3..6)";
			// the box cutter on cardboard, by per-tick destroy progress
			BlockState box = Level0Storage.CARDBOARD_BOX.defaultBlockState();
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			float hand = box.getDestroyProgress(p, level, pos);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BackroomsItems.BOX_CUTTER));
			float cutter = box.getDestroyProgress(p, level, pos);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BackroomsItems.CROWBAR));
			float crowbarOnBox = box.getDestroyProgress(p, level, pos);
			System.out.println("[FixturesQa] cardboard progress per tick: hand " + hand + ", box cutter " + cutter + ", crowbar " + crowbarOnBox
					+ "; crowbar attack damage " + dmg);
			if (cutter < hand * 4) return "box cutter not fast on cardboard: " + cutter + " vs " + hand;
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			return null;
		});
		if (rest != null) throw new AssertionError(rest);
	}

	private static void hold(TestSingleplayerContext world, ItemStack stack) {
		world.getServer().runOnServer(s -> s.getPlayerList().getPlayers().get(0).setItemInHand(InteractionHand.MAIN_HAND, stack.copy()));
	}

	/** Mines the block at pos as a survival player would, through the client's game mode; returns the ticks it took. */
	private static int mine(ClientGameTestContext ctx, TestSingleplayerContext world, BlockPos pos, Direction face) {
		ctx.waitTicks(10); // past the game mode's delay after the last break
		ctx.runOnClient(mc -> mc.gameMode.startDestroyBlock(pos, face));
		for (int t = 1; t < 600; t++) {
			ctx.runOnClient(mc -> {
				mc.gameMode.continueDestroyBlock(pos, face);
			});
			ctx.waitTick();
			if (world.getServer().computeOnServer(s -> s.getLevel(Level0.LEVEL).getBlockState(pos).isAir())) return t;
		}
		throw new AssertionError("could not break " + pos.toShortString() + " in 600 ticks");
	}

	// ---- helpers ----

	/** Room to stand 4 blocks south of (x, z) and look north past it down an open room (5 wide, 9 long). */
	private static boolean open(Level0Props props, int x, int z) {
		for (int dz = -4; dz <= 4; dz++) for (int dx = -2; dx <= 2; dx++) if (props.layout().wall(x + dx, z + dz)) return false;
		return props.clear(x, z + 4);
	}

	/** Stands at the column {x, z} looking at pos. */
	private static void face(ClientGameTestContext ctx, TestSingleplayerContext world, int[] stand, BlockPos pos) {
		double dx = pos.getX() + 0.5 - (stand[0] + 0.5), dz = pos.getZ() + 0.5 - (stand[1] + 0.5);
		double dy = pos.getY() + 0.5 - (Level0Qa.standY(world, stand[0] + 0.5, stand[1] + 0.5) + 1.62);
		float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
		float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
		Level0Qa.tp(ctx, world, stand[0] + 0.5, stand[1] + 0.5, yaw, pitch);
	}

	/** A free column two (or one) blocks in front of c, else beside it. */
	private static int[] beside(Level0Props props, int[] c, Direction facing) {
		List<Direction> order = new ArrayList<>(List.of(facing, facing.getClockWise(), facing.getCounterClockWise(), facing.getOpposite()));
		for (int dist : new int[] {2, 1}) {
			for (Direction d : order) {
				int x = c[0] + d.getStepX() * dist, z = c[1] + d.getStepZ() * dist;
				if (props.clear(x, z) && (dist == 1 || !props.layout().wall(c[0] + d.getStepX(), c[1] + d.getStepZ()))) return new int[] {x, z};
			}
		}
		throw new AssertionError("no room around the chair at " + c[0] + "," + c[1]);
	}

	/** Nearest generated prop of this kind: {x, z, y}; with needRoom, only one with a clear column around it. */
	private static int[] find(Level0Props props, int[] from, Level0Props.Kind kind, boolean needRoom) {
		for (int r = 2; r < 320; r++) {
			for (int i = -r; i <= r; i++) {
				int[][] cs = {{from[0] + i, from[1] - r}, {from[0] + i, from[1] + r}, {from[0] - r, from[1] + i}, {from[0] + r, from[1] + i}};
				for (int[] c : cs) {
					if (props.layout().wall(c[0], c[1])) continue;
					Level0Props.Prop[] col = props.column(c[0], c[1]);
					for (int y = 1; y < col.length; y++) {
						if (col[y] == null || col[y].kind() != kind) continue;
						if (needRoom) {
							boolean room = false;
							for (Direction d : Direction.Plane.HORIZONTAL) room |= props.clear(c[0] + d.getStepX() * 2, c[1] + d.getStepZ() * 2);
							if (!room) continue;
						}
						return new int[] {c[0], c[1], y};
					}
				}
			}
		}
		return null;
	}
}
