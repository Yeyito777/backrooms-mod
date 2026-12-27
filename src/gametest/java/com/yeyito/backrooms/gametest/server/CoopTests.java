package com.yeyito.backrooms.gametest.server;

import com.mojang.authlib.GameProfile;
import com.yeyito.backrooms.block.level0.Level0Storage;
import com.yeyito.backrooms.block.level1.FreightLiftBlockEntity;
import com.yeyito.backrooms.block.level1.LiftGateBlock;
import com.yeyito.backrooms.curio.CraftingPack;
import com.yeyito.backrooms.entity.Custodian;
import com.yeyito.backrooms.entity.Level2Spawner;
import com.yeyito.backrooms.entity.SeatEntity;
import com.yeyito.backrooms.health.Carry;
import com.yeyito.backrooms.inventory.PlayerStorage;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.item.Lights;
import com.yeyito.backrooms.player.Run;
import com.yeyito.backrooms.player.Vitals;
import com.yeyito.backrooms.sleep.Rest;
import com.yeyito.backrooms.sleep.Sleep;
import com.yeyito.backrooms.sleep.SleepQuality;
import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Layout;
import com.yeyito.backrooms.world.Level1Power;
import com.yeyito.backrooms.world.Level1Props;
import com.yeyito.backrooms.world.Level2;
import com.yeyito.backrooms.world.Levels;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.FurnaceMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.storage.TagValueOutput;

/** Two people playing together: the same exit takes both to the same place, the lift carries everyone aboard, the Key to the Exit takes whoever is near, sleep waits for both. */
public class CoopTests {
	/** The same client can close one integrated server and start another without restarting the game. */
	@GameTest(environment = "backrooms-gametest:coop")
	public void closedWorld(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel l0 = Headless.level0(helper);
		ServerLevel l2 = Headless.server(helper).getLevel(Level2.LEVEL);
		ServerPlayer p = Headless.player(helper, l2, 4.5, 2, 4.5);
		p.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
		new Steps(helper, c).idle(5).then(() -> {
			Custodian.Trail.add(l0, new Custodian.Trail.Spot(p.position(), l0.getGameTime(), p.getUUID()));
			c.check(Custodian.Trail.count() > 0 && Level2Spawner.stay(l2, p) > 0, "coop: a blood trail and a Level 2 stay");
			ServerLevelEvents.UNLOAD.invoker().onLevelUnload(l0.getServer(), l0);
			c.check(Custodian.Trail.count() == 0, "coop: no blood trail survives a closed world");
			c.check(Level2Spawner.stay(l2, p) > 0, "coop: Level 2 still has its own clock");
			ServerLevelEvents.UNLOAD.invoker().onLevelUnload(l2.getServer(), l2);
			c.check(Level2Spawner.stay(l2, p) == 0, "coop: a fresh Level 2 gets a fresh stay");
		}).run(() -> Headless.leave(p));
	}

	/** Both step through the same Level 0 exit: they wake side by side on Level 1; then the freight lift takes both down together. */
	@GameTest(maxTicks = 1200)
	public void exitsTogether(GameTestHelper helper) {
		Checks c = new Checks(helper);
		long seed = Headless.seed(helper);
		ServerPlayer a = Headless.playerAtSpawn(helper);
		ServerPlayer b = Headless.player0(helper, a.getX() + 0.6, a.getZ(), 16);
		boolean down = Levels.descend(a) & Levels.descend(b);
		ServerLevel l1 = Headless.server(helper).getLevel(Level1.LEVEL);
		c.check(down && a.level() == l1 && b.level() == l1, "coop: both go down through the same exit");
		c.check(a.position().distanceTo(b.position()) < 2, "coop: they wake side by side on Level 1 (" + String.format("%.1f", a.position().distanceTo(b.position())) + " apart)");
		c.check(Vitals.thirst(a) == Vitals.thirst(b) && a.getId() != b.getId(), "coop: each has their own vitals");
		if (a.level() != l1 || b.level() != l1) {
			Headless.leave(a);
			Headless.leave(b);
			c.done();
			return;
		}
		Level1Layout l = Level1.layout(l1);
		int dx = Level1Layout.district((int) Math.floor(a.getX())), dz = Level1Layout.district((int) Math.floor(a.getZ()));
		int[] lift = {l.sector(dx, dz)[2], l.sector(dx, dz)[3]};
		int[] lc = Level1Layout.liftCentre(lift[0], lift[1]);
		Level1Props props = Level1.props(seed);
		int[] call = props.liftCall(lift[0], lift[1]);
		BlockPos callAt = new BlockPos(call[0], call[1], call[2]);
		Headless.loadChunks(l1, lc[0], lc[1], 24);
		Level1Power.get(l1).set(l1, lift[0], lift[1], true, callAt);
		int carriedBefore = FreightLiftBlockEntity.carried;
		new Steps(helper, c)
				.idle(70)   // the arrival's portal cooldown
				.then(() -> {
					a.teleportTo(l1, lc[0] - 0.3, Level1Layout.FLOOR_Y + 1, lc[1] + 0.5, java.util.Set.of(), 0, 0, false);
					b.teleportTo(l1, lc[0] + 1.3, Level1Layout.FLOOR_Y + 1, lc[1] + 0.5, java.util.Set.of(), 0, 0, false);
					c.check(l1.getBlockEntity(callAt) instanceof FreightLiftBlockEntity, "coop: the lift's call button at " + callAt.toShortString());
					if (l1.getBlockEntity(callAt) instanceof FreightLiftBlockEntity e) e.call(l1);
				})
				.waitFor(600, () -> a.level().dimension() == Level2.LEVEL && b.level().dimension() == Level2.LEVEL,
						ok -> c.check(ok && FreightLiftBlockEntity.carried - carriedBefore == 2, "coop: the freight lift carries both riders to Level 2 ("
								+ a.level().dimension().identifier() + ", " + b.level().dimension().identifier() + ")"))
				.then(() -> c.check(a.level() == b.level() && a.position().distanceTo(b.position()) < 4,
						"coop: they get out of the lift together (" + String.format("%.1f", a.position().distanceTo(b.position())) + " apart)"))
				.run(() -> {
					Headless.leave(a);
					Headless.leave(b);
				});
	}

	/** A lost connection after boarding can leave the player in a locked car with the call button outside. */
	@GameTest(maxTicks = 300)
	public void rejoinLift(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = Headless.server(helper).getLevel(Level1.LEVEL);
		Level1Layout layout = Level1.layout(level);
		int[] sector = layout.sector(40, 40);
		int dx = sector[2], dz = sector[3];
		int[] centre = Level1Layout.liftCentre(dx, dz);
		int[] button = Level1.props(Headless.seed(helper)).liftCall(dx, dz);
		BlockPos call = new BlockPos(button[0], button[1], button[2]);
		int[] front = Level1Props.liftXZ(button[3], 0, 2);
		BlockPos gate = new BlockPos(centre[0] + front[0], 1, centre[1] + front[1]);
		Headless.loadChunks(level, centre[0], centre[1], 16);
		FreightLiftBlockEntity lift = (FreightLiftBlockEntity) level.getBlockEntity(call);
		Level1Power.get(level).set(level, dx, dz, true, call);
		var rider = Headless.player(helper, level, centre[0] + 0.5, 1, centre[1] + 0.5);
		lift.call(level);
		// Run the controller through boarding, then lose the connection with the gate shut.
		for (int i = 0; i < 100 && lift.phase() == FreightLiftBlockEntity.Phase.OPEN; i++) lift.tick(level);
		c.check(lift.phase() == FreightLiftBlockEntity.Phase.CLOSING, "coop: the gate shuts on the rider");
		rider.disconnect();
		Headless.leave(rider);
		for (int i = 0; i < 200 && lift.phase() != FreightLiftBlockEntity.Phase.IDLE; i++) lift.tick(level);
		c.check(lift.phase() == FreightLiftBlockEntity.Phase.IDLE, "coop: the empty car finishes descending");
		Level1Power.get(level).set(level, dx, dz, false, call);
		ServerPlayer back = Headless.rejoin(rider);
		c.check(lift.riders(level).contains(back), "coop: the player rejoins inside the car");
		new Steps(helper, c)
				.waitFor(120, () -> level.getBlockState(gate).getValue(LiftGateBlock.OPEN),
						ok -> c.check(ok, "coop: the gate lets a returning rider out even with the breaker off"))
				.idle(50)
				.then(() -> c.check(lift.phase() == FreightLiftBlockEntity.Phase.IDLE && back.level() == level,
						"coop: no free ride with the power off"))
				.then(() -> back.teleportTo(level, button[0] + 0.5, 1, button[2] + 0.5, java.util.Set.of(), 0, 0, false))
				.waitFor(40, () -> !level.getBlockState(gate).getValue(LiftGateBlock.OPEN),
						ok -> c.check(ok, "coop: the unpowered gate shuts once the car empties"))
				.then(() -> {
					Level1Power.get(level).set(level, dx, dz, true, call);
					back.teleportTo(level, centre[0] + 0.5, 1, centre[1] + 0.5, java.util.Set.of(), 0, 0, false);
				})
				.waitFor(40, () -> lift.phase() == FreightLiftBlockEntity.Phase.OPEN,
						ok -> c.check(ok && level.getBlockState(gate).getValue(LiftGateBlock.OPEN),
								"coop: finding a rider in the powered car restarts boarding"))
				.run(() -> Headless.leave(back));
	}

	/** The Key to the Exit takes everyone within 8 blocks of the door, and nobody further. */
	@GameTest
	public void keyTakesWhoeverIsNear(GameTestHelper helper) {
		Checks c = new Checks(helper);
		// far from the spawn, where other tests' players stand (the key would take them too)
		ServerPlayer a = Headless.player0(helper, 3000.5, 3000.5, 16);
		ServerPlayer b = Headless.player0(helper, a.getX() + 5, a.getZ(), 16);
		ServerPlayer far = Headless.player0(helper, a.getX() + 12, a.getZ(), 24);
		Run.escape((ServerLevel) a.level(), a.blockPosition());
		c.check(Run.escaped(a) && Run.escaped(b), "coop: the key takes both players within 8 blocks");
		c.check(!Run.escaped(far), "coop: someone 12 blocks off stays behind");
		Headless.leave(a);
		Headless.leave(b);
		Headless.leave(far);
		c.done();
	}

	/** Leaving from the ending saves ESCAPED=1. The next connection still needs the choice to go outside. */
	@GameTest
	public void rejoinAtEnding(GameTestHelper helper) {
		Checks c = new Checks(helper);
		var server = Headless.server(helper);
		var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "returning"), false);
		ServerPlayer p = new ServerPlayer(server, Headless.level0(helper), cookie.gameProfile(), cookie.clientInformation());
		p.setAttached(Run.ESCAPED, 1);
		p.getAbilities().invulnerable = false;   // a new survival connection
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		EmbeddedChannel channel = new EmbeddedChannel(connection);
		server.getPlayerList().placeNewPlayer(connection, p, cookie);
		p.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
		c.check(channel.outboundMessages().stream().anyMatch(packet ->
				packet instanceof ClientboundCustomPayloadPacket message && message.payload() instanceof Run.Escaped),
				"coop: joining at the ending offers Go outside again");
		c.check(p.getAbilities().invulnerable, "coop: still protected while choosing after a reconnect");
		Run.goOutside(p);
		c.check(p.level() == server.overworld() && !p.getAbilities().invulnerable, "coop: outside and vulnerable after a reconnect");
		Headless.leave(p);
		c.done();
	}

	/** A reconnect restores the running quality as well as the number of ticks slept. */
	@GameTest(maxTicks = 60)
	public void rejoinAsleep(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer p = Headless.playerAtSpawn(helper);
		Rest saved = new Rest();
		saved.asleep = true;
		saved.fatigue = 0.6f;
		saved.slept = 1999;
		saved.goal = 6000;
		saved.quality = 1;   // the first 100 samples on a bed, now on the carpet
		p.setAttached(Sleep.REST, Rest.fromList(saved.toList()));
		new Steps(helper, c)
				.waitFor(10, () -> Sleep.rest(p).slept >= 2000, ok -> {
					float quality = Sleep.rest(p).quality;
					c.check(ok && quality > 0.99f && quality < 1, "coop: first sample after rejoining preserves the earlier average (" + quality + ")");
				})
				.run(() -> Headless.leave(p));
	}

	/** A friend can move you off a bed without waking you. The old bed stays where it was. */
	@GameTest(maxTicks = 80)
	public void carriedOffBed(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = Headless.level0(helper);
		BlockPos head = new BlockPos(2640, 2, 2640);
		Headless.loadChunks(level, head.getX(), head.getZ(), 8);
		for (BlockPos at : BlockPos.betweenClosed(head.offset(-1, 0, -1), head.offset(6, 0, 2))) {
			level.setBlockAndUpdate(at.below(), Blocks.STONE.defaultBlockState());
			level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
			level.setBlockAndUpdate(at.above(), Blocks.AIR.defaultBlockState());
		}
		var bed = Blocks.BED.red().defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
		level.setBlockAndUpdate(head.south(), bed.setValue(BedBlock.PART, BedPart.FOOT));
		level.setBlockAndUpdate(head, bed.setValue(BedBlock.PART, BedPart.HEAD));
		ServerPlayer p = Headless.player(helper, level, 2639.5, 2, 2640.5);
		ServerPlayer friend = Headless.player(helper, level, 2641.5, 2, 2640.5);
		Sleep.rest(p).fatigue = 0.8f;
		Sleep.start(p, head, true);
		float first = Sleep.rest(p).quality;
		c.check(p.blockPosition().equals(head) && first > 0.5f, "coop: starts asleep on a bed");
		c.check(Carry.lift(friend, p), "coop: a friend picks up the sleeper");
		friend.snapTo(2645.5, 2, 2640.5, 0, 0);
		Carry.setDown(friend);
		new Steps(helper, c)
				.waitFor(30, () -> Sleep.rest(p).slept >= 20, ok -> {
					float floor = SleepQuality.of(p, null).quality();
					float mean = Sleep.rest(p).quality;
					c.check(ok && floor <= 0.25f && Math.abs(mean - (first + floor) / 2) < 0.001f,
							"coop: the next sample uses the floor under the sleeper (" + first + ", " + floor + ", mean " + mean + ")");
				})
				.run(() -> {
					Headless.leave(p);
					Headless.leave(friend);
				});
	}

	/** A crash restores the last snapshot. Neither a live workbench nor a cursor exists on the next connection. */
	@GameTest
	public void menuAutosave(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer p = Headless.playerAtSpawn(helper);
		p.getInventory().setItem(PlayerStorage.BACKPACK, new ItemStack(BackroomsItems.CRAFTING_BACKPACK));
		CraftingPack.open(p);
		var menu = p.containerMenu;
		menu.getSlot(1).set(new ItemStack(Items.OAK_LOG, 2));
		menu.setCarried(new ItemStack(Items.EMERALD, 13));
		var out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, p.registryAccess());
		p.saveWithoutId(out);
		c.check(menu.getCarried().getCount() == 13 && menu.getSlot(1).getItem().getCount() == 2,
				"coop: autosave leaves the open grid and cursor alone");
		p.doCloseContainer();
		p.disconnect();
		Headless.leave(p);
		ServerPlayer back = Headless.rejoin(p, out.buildResult());
		c.check(CraftingPack.worn(back) && back.getInventory().countItem(Items.OAK_LOG) == 2
				&& back.getInventory().countItem(Items.EMERALD) == 13 && back.getInventory().countItem(Items.OAK_PLANKS) == 0,
				"coop: autosave restores the inputs and cursor once without granting the result");
		back.inventoryMenu.setCarried(new ItemStack(Items.DIAMOND, 17));
		back.disconnect();
		Headless.leave(back);
		ServerPlayer again = Headless.rejoin(back);
		c.check(again.getInventory().countItem(Items.DIAMOND) == 0 && again.getInventory().countItem(Items.EMERALD) == 13
				&& again.getInventory().countItem(Items.OAK_LOG) == 2, "coop: reconnect keeps recovered items without copying the normal logout drop");
		Headless.leave(again);
		c.check(again.hasDisconnected() && !again.connection.isAcceptingMessages(),
				"coop: leaving closes the rejoined player's connection");
		c.done();
	}

	/** An anvil has no storage of its own. A furnace does, so its inputs must not go to the player as well. */
	@GameTest
	public void stationAutosave(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer p = Headless.playerAtSpawn(helper);
		AnvilMenu anvil = new AnvilMenu(1, p.getInventory(), ContainerLevelAccess.create(p.level(), p.blockPosition()));
		p.containerMenu = anvil;
		ItemStack tool = new ItemStack(Items.DIAMOND_PICKAXE);
		tool.setDamageValue(100);
		anvil.getSlot(AnvilMenu.INPUT_SLOT).set(tool);
		anvil.getSlot(AnvilMenu.ADDITIONAL_SLOT).set(new ItemStack(Items.DIAMOND, 3));
		c.check(anvil.getSlot(AnvilMenu.RESULT_SLOT).hasItem(), "coop: anvil shows a possible repair");
		ServerPlayer back = recoverMenu(p);
		c.check(back.getInventory().countItem(Items.DIAMOND_PICKAXE) == 1 && back.getInventory().countItem(Items.DIAMOND) == 3
				&& back.getInventory().contains(s -> s.is(Items.DIAMOND_PICKAXE) && s.getDamageValue() == 100),
				"coop: a crash restores both anvil inputs, without granting the repaired tool");
		back.containerMenu = new FurnaceMenu(2, back.getInventory());
		back.containerMenu.getSlot(0).set(new ItemStack(Items.RAW_GOLD, 8));
		back.containerMenu.setCarried(new ItemStack(Items.IRON_INGOT, 7));
		ServerPlayer again = recoverMenu(back);
		c.check(again.getInventory().countItem(Items.RAW_GOLD) == 0 && again.getInventory().countItem(Items.IRON_INGOT) == 7,
				"coop: the furnace keeps its own contents and the cursor goes back to the player");
		Headless.leave(again);
		c.done();
	}

	private static ServerPlayer recoverMenu(ServerPlayer p) {
		var out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, p.registryAccess());
		p.saveWithoutId(out);
		p.doCloseContainer();
		p.disconnect();
		Headless.leave(p);
		return Headless.rejoin(p, out.buildResult());
	}

	/** An offline player saves the chair as their vehicle. The chair can be taken in the meantime. */
	@GameTest(maxTicks = 350)
	public void chairRejoin(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = Headless.level0(helper);
		BlockPos pos = new BlockPos(2670, 2, 2670);
		Headless.loadChunks(level, pos.getX(), pos.getZ(), 8);
		for (BlockPos at : BlockPos.betweenClosed(pos.offset(-2, 0, -2), pos.offset(2, 0, 2))) {
			level.setBlockAndUpdate(at.below(), Blocks.STONE.defaultBlockState());
			level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
			level.setBlockAndUpdate(at.above(), Blocks.AIR.defaultBlockState());
		}
		var chair = Level0Storage.OFFICE_CHAIR.defaultBlockState();
		level.setBlockAndUpdate(pos, chair);
		ServerPlayer first = Headless.player(helper, level, 2670.5, 2, 2671.5);
		ServerPlayer next = Headless.player(helper, level, 2671.5, 2, 2670.5);
		c.check(SeatEntity.sit(level, pos, chair, first), "chair: first player sits");
		c.check(!SeatEntity.sit(level, pos, chair, next), "chair: one chair has only one sitter");
		if (next.isPassenger()) next.stopRiding();
		first.disconnect();
		Headless.leave(first);
		ServerPlayer[] back = {null};
		new Steps(helper, c)
				.waitFor(300, () -> level.isPositionEntityTicking(pos), ready -> c.check(ready, "chair: the chair is ticking"))
				.then(() -> back[0] = Headless.rejoin(first))
				.idle(5).then(() -> {
					c.check(back[0].getVehicle() instanceof SeatEntity, "chair: returning to an empty chair sits back down");
					back[0].disconnect();
					Headless.leave(back[0]);
					back[0] = null;
				})
				.idle(5).then(() -> {
					c.check(SeatEntity.sit(level, pos, chair, next), "chair: a friend takes the empty chair");
					back[0] = Headless.rejoin(first);
				})
				.idle(5).then(() -> {
					c.check(!back[0].isPassenger() && next.getVehicle() instanceof SeatEntity,
							"chair: returning leaves the new sitter in place");
					next.stopRiding();
				})
				.idle(5).then(() -> c.check(level.getEntitiesOfClass(SeatEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(1)).isEmpty(),
						"chair: no empty seat left behind"))
				.run(() -> {
					if (back[0] != null) Headless.leave(back[0]);
					Headless.leave(next);
				});
	}

	/** A carried light is replaceable. A stationary holder should not lose the light when a cell is reused. */
	@GameTest(maxTicks = 80)
	public void replacedLight(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = Headless.level0(helper);
		BlockPos feet = new BlockPos(2600, 2, 2600);
		BlockPos head = feet.above();
		Headless.loadChunks(level, feet.getX(), feet.getZ(), 4);
		level.setBlock(feet.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
		level.setBlock(feet, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		level.setBlock(head, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		ServerPlayer p = Headless.player(helper, level, feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
		p.getInventory().setItem(PlayerStorage.LIGHT, new ItemStack(Items.LANTERN));
		new Steps(helper, c)
				.waitFor(10, () -> Lights.claimed(level, head), ok -> c.check(ok, "lights: worn lantern shines"))
				.then(() -> level.setBlock(head, Blocks.COBWEB.defaultBlockState(), Block.UPDATE_ALL))
				.waitFor(10, () -> Lights.claimed(level, feet), ok -> c.check(ok && !Lights.claimed(level, head)
						&& level.getBlockState(head).is(Blocks.COBWEB), "lights: move off a replaced cell without touching the new block"))
				.then(() -> level.setBlock(feet, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL))
				.waitFor(10, () -> level.getBlockState(feet).is(Lights.CARRIED_LIGHT),
						ok -> c.check(ok, "lights: the lantern comes back after its cell is cleared"))
				.then(() -> Headless.leave(p))
				.waitFor(10, () -> !Lights.claimed(level, feet) && !Lights.claimed(level, head),
						ok -> c.check(ok && level.getBlockState(feet).isAir(), "lights: no claim left after logout"))
				.run(() -> {
					if (!p.isRemoved()) Headless.leave(p);
				});
	}

	/** One asleep, one awake: the game runs at its pace; both asleep: it runs flat out until the longer sleep is done. */
	@GameTest(environment = "backrooms-gametest:coop", maxTicks = 200)
	public void sleepNeedsEveryone(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer a = Headless.playerAtSpawn(helper);
		ServerPlayer b = Headless.player0(helper, a.getX() + 1, a.getZ(), 16);
		var rate = Headless.server(helper).tickRateManager();
		Sleep.rest(a).fatigue = 0.8f;
		Sleep.rest(b).fatigue = 0.8f;
		new Steps(helper, c)
				.then(() -> Sleep.start(a, null, true))
				.idle(5)
				.then(() -> c.check(Sleep.asleep(a) && !rate.isSprinting(), "coop: one asleep and one awake: time runs as usual"))
				.then(() -> Sleep.start(b, null, true))
				// another test's stand-in still on the server is someone awake: then only the sleepers' side can be checked
				.waitFor(20, () -> rate.isSprinting() || others(a, b) > 0,
						ok -> c.check(ok, "coop: both asleep: the night goes by fast" + (others(a, b) > 0 ? " (or someone else is awake: " + others(a, b) + ")" : "")))
				.then(() -> Sleep.wake(b, false))
				.waitFor(20, () -> !rate.isSprinting(), ok -> c.check(ok, "coop: one wakes: time slows back down"))
				.run(() -> {
					Sleep.wake(a, false);
					if (rate.isSprinting()) rate.stopSprinting();
					Headless.leave(a);
					Headless.leave(b);
				});
	}

	/** One asleep, one in creative (who can't sleep): the creative player doesn't hold the night up. */
	@GameTest(environment = "backrooms-gametest:coop", maxTicks = 200)
	public void creativeDoesNotHoldSleepUp(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer a = Headless.playerAtSpawn(helper);
		ServerPlayer b = Headless.player0(helper, a.getX() + 1, a.getZ(), 16);
		b.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
		var rate = Headless.server(helper).tickRateManager();
		Sleep.rest(a).fatigue = 0.8f;
		new Steps(helper, c)
				.then(() -> Sleep.start(a, null, true))
				.waitFor(20, () -> rate.isSprinting() || others(a, b) > 0,
						ok -> c.check(ok, "coop: one asleep, one in creative: the night goes by fast" + (others(a, b) > 0 ? " (or someone else is awake: " + others(a, b) + ")" : "")))
				.run(() -> {
					Sleep.wake(a, false);
					if (rate.isSprinting()) rate.stopSprinting();
					Headless.leave(a);
					Headless.leave(b);
				});
	}

	/** Players awake on the server besides these two (stand-ins of tests running alongside). */
	private static long others(ServerPlayer a, ServerPlayer b) {
		return a.level().getServer().getPlayerList().getPlayers().stream()
				.filter(p -> p != a && p != b && !p.isSpectator() && !p.isCreative() && !Sleep.asleep(p)).count();
	}
}
