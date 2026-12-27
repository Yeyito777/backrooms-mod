package com.yeyito.backrooms.gametest.server;

import com.yeyito.backrooms.block.level1.BoltSealBlock;
import com.yeyito.backrooms.block.level1.Level1WorldBlocks;
import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.entity.Burnout;
import com.yeyito.backrooms.entity.Level1Spawner;
import com.yeyito.backrooms.entity.Shipment;
import com.yeyito.backrooms.entity.ShipmentData;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Health;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.item.WaybillItem;
import com.yeyito.backrooms.world.Level1;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * The Shipment (ShipmentQa keeps the pictures): its container's slot (once per world, 450-1100 blocks out, clear in
 * front of the doors), stamped only when a player comes near; the knocking; the seal (three pulls, or one with a
 * crowbar); packed until you come close or a while passes; it tears free, comes, winds up and strikes without killing; a
 * step back makes it miss; left far behind it is redelivered near you out of sight; left behind unloaded, a copy is
 * redelivered with its health and the stale one is not current; killed, it is done for the world and leaves the
 * Waybill, which delivers whoever holds it, and whoever stands with them, to the dispatch bay.
 */
public class ShipmentTests {
	@GameTest(maxTicks = 600)
	public void slot(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = Headless.server(helper).getLevel(Level1.LEVEL);
		int[] s = Level1.layout(level).shipmentSlot();
		c.check(s != null, "shipment: the world has a slot for its container");
		if (s == null) {
			c.done();
			return;
		}
		double cx = (s[0] + s[2]) / 2.0, cz = (s[1] + s[3]) / 2.0, d = Math.hypot(cx, cz);
		boolean ax = s[2] - s[0] > s[3] - s[1];
		// the yard's middle is 450-1100 out; the slot sits up to ~70 blocks off that middle
		c.check(d >= 380 && d <= 1170, "shipment: its slot is in a yard 450-1100 blocks from the origin (" + Math.round(d) + ")");
		c.check(Math.max(s[2] - s[0], s[3] - s[1]) == 11 && Math.min(s[2] - s[0], s[3] - s[1]) == 2, "shipment: its slot is 3 x 12");
		c.check((s[4] == 1 || s[4] == 3) == ax, "shipment: its doors are at one end, along its length");
		System.out.println("[headless] shipment slot " + s[0] + "," + s[1] + " .. " + s[2] + "," + s[3] + " facing " + s[4] + ", " + Math.round(d) + " from the origin");
		Headless.loadChunks(level, (int) cx, (int) cz, 48);
		ShipmentData data = ShipmentData.get(level);
		// Another test may already have passed the yard. Its seal sticks out one block
		// into the aisle, and resetting the delivery record alone leaves it there.
		BlockPos previousSeal = ShipmentData.sealPos(level, s);
		if (data.stage() == ShipmentData.SEALED && level.getBlockState(previousSeal).is(BoltSealBlock.BLOCK))
			level.removeBlock(previousSeal, false);
		data.reset();
		int fx = (int) cx + 300, fz = (int) cz;
		Headless.loadChunks(level, fx, fz, 16);
		ServerPlayer p = Headless.player(helper, level, fx + 0.5, Level1Spawner.floorY(level, fx, fz), fz + 0.5);
		Direction f = ShipmentData.facing(s);
		Steps steps = new Steps(helper, c);
		// far off: nothing is stamped yet
		steps.idle(90).then(() -> {
			c.check(data.stage() == ShipmentData.NONE, "shipment: its container isn't put in its slot while no one is near");
			BlockPos door = ShipmentData.doorPos(level, s);
			boolean clear = true;
			for (int k = 1; k <= 4; k++) {
				BlockPos q = door.relative(f, k);
				if (!level.getBlockState(q).isAir() || !level.getBlockState(q.above()).isAir()) clear = false;
			}
			c.check(clear, "shipment: the floor in front of its doors is clear (4 blocks)");
			p.teleportTo(level, door.getX() + 0.5 + f.getStepX() * 40, door.getY(), door.getZ() + 0.5 + f.getStepZ() * 40, Set.of(), 0, 0, false);
		}).waitFor(120, () -> data.stage() == ShipmentData.SEALED, stamped -> {
			c.check(stamped, "shipment: a player coming within " + (int) ShipmentData.STAMP_NEAR + " blocks puts its sealed container in the slot");
			BlockPos far = ShipmentData.doorPos(level, s).relative(f.getOpposite(), 11).above();
			c.check(level.getBlockState(far).is(Level1WorldBlocks.SHIPPING_CONTAINER), "shipment: its container's far end is shipping container steel");
			c.check(level.getBlockState(ShipmentData.doorPos(level, s)).is(Level1WorldBlocks.CONTAINER_DOORS), "shipment: its door end is container doors");
			BlockState seal = level.getBlockState(ShipmentData.sealPos(level, s));
			c.check(seal.is(BoltSealBlock.BLOCK), "shipment: a bolt seal hangs on its doors");
		}).then(() -> {
			// the Waybill is only paper outside Level 1
			ItemStack wb = new ItemStack(BackroomsItems.WAYBILL);
			ServerPlayer p0 = Headless.playerAtSpawn(helper);
			wb.finishUsingItem(p0.level(), p0);
			c.check(wb.getCount() == 1, "waybill: read outside Level 1, it does nothing and is kept");
			Headless.leave(p0);
		}).run(() -> {
			Headless.leave(p);
			data.reset();
		});
	}

	private record S(byte state, int woke, int windups, int strikes, int redeliveries) {}

	@GameTest(environment = "backrooms-gametest:creature_behaviour", maxTicks = 2600)
	public void behaviour(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = Headless.server(helper).getLevel(Level1.LEVEL);
		int[] s = Level1.layout(level).shipmentSlot();
		c.check(s != null, "shipment: the world has a slot for its container");
		if (s == null) {
			c.done();
			return;
		}
		ShipmentData data = ShipmentData.get(level);
		data.reset();
		level.getEntities(BackroomsEntities.SHIPMENT, e -> true).forEach(Entity::discard);
		Direction f = ShipmentData.facing(s);
		int cx = (s[0] + s[2]) / 2, cz = (s[1] + s[3]) / 2;
		Headless.loadChunks(level, cx, cz, 96);
		BlockPos door = ShipmentData.doorPos(level, s);
		BlockPos stand = door.relative(f, 10);
		ServerPlayer[] p = {Headless.player(helper, level, stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5)};
		Shipment[] w = new Shipment[1];
		S[] st = new S[2];
		float[][] body = new float[2][];
		UUID[] old = new UUID[1];
		float[] hp = new float[1];
		long[] opened = new long[1];
		Steps steps = new Steps(helper, c);
		steps.waitFor(300, () -> level.isPositionEntityTicking(door) && level.isPositionEntityTicking(stand), ready -> {
			c.check(ready, "shipment: the yard round its slot is loaded and ticking");
			c.check(data.stamp(level, s), "shipment: its container is stamped into the slot");
			BlockPos in = door.relative(f.getOpposite(), 9);
			c.check(level.getBlockState(in).isAir() && level.getBlockState(in.above()).isAir() && !level.getBlockState(in.above(2)).isAir(),
					"shipment: inside, a passage two high down its middle");
			look(p[0], door);
		})
		// ---- 1. knocking, the seal ----
		.waitFor(300, () -> data.knocks > 0, knocked -> c.check(knocked, "shipment: something inside knocks while a player is near"))
		.then(() -> {
			data.tug(level, p[0], false);
			data.tug(level, p[0], false);
			c.check(data.stage() == ShipmentData.SEALED && level.getBlockState(ShipmentData.sealPos(level, s)).is(BoltSealBlock.BLOCK),
					"shipment: two pulls at the seal don't break it");
			int k = data.knocks;
			st[0] = new S((byte) 0, k, 0, 0, 0);
		}).idle(260).then(() -> {
			c.check(data.knocks == st[0].woke(), "shipment: once its seal is touched the knocking stops");
			data.tug(level, p[0], false);
			opened[0] = level.getGameTime();
			c.check(data.stage() == ShipmentData.OPEN && level.getBlockState(ShipmentData.sealPos(level, s)).isAir(),
					"shipment: the third pull snaps the seal");
			c.check(level.getBlockState(door).isAir() && level.getBlockState(door.above()).isAir() && level.getBlockState(door.above(2)).is(Level1WorldBlocks.CONTAINER_DOORS),
					"shipment: the doors open: a doorway two high in the door end");
			w[0] = data.entity() == null ? null : (Shipment) level.getEntity(data.entity());
			c.check(w[0] != null && w[0].state() == Shipment.PACKED && p[0].getUUID().equals(w[0].consignee()),
					"shipment: it is inside, packed, addressed to the one who opened it");
		})
		// ---- 2. packed until a while passes (the player is 10 off); then it tears free ----
		.idle(60).then(() -> c.check(w[0] != null && w[0].state() == Shipment.PACKED, "shipment: it stays packed a while with no one close"))
		.waitFor(Shipment.WAKE_AFTER + 40, () -> w[0] != null && w[0].state() != Shipment.PACKED, woke -> {
			long after = level.getGameTime() - opened[0];
			c.check(woke && after >= Shipment.WAKE_AFTER - 2, "shipment: it tears free " + after + " ticks after its doors open");
		}).waitFor(Shipment.TEAR + 10, () -> w[0].state() == Shipment.DELIVERING, out -> c.check(out, "shipment: torn free, it comes"))
		// ---- 3. it comes out and strikes without killing ----
		.then(() -> body[0] = body(p[0]))
		.waitFor(500, () -> w[0].strikes > 0, struck -> {
			c.check(w[0].windups > 0, "shipment: in reach both arms go up first");
			c.check(struck, "shipment: it comes out of its container to the player and strikes");
		}).idle(3).then(() -> {
			float[] b1 = body(p[0]);
			String hurt = "";
			for (BodyPart bp : BodyPart.values()) if (b1[bp.ordinal()] < body[0][bp.ordinal()]) hurt += (hurt.isEmpty() ? "" : ", ") + bp;
			c.check(!hurt.isEmpty() && !hurt.contains("LEG") && !hurt.contains("FOOT"), "shipment: the blow lands on the head, torso or an arm (" + (hurt.isEmpty() ? "no wound" : hurt) + ")");
			c.check(p[0].isAlive(), "shipment: one blow doesn't kill from full");
			st[1] = state(w[0]);
		})
		// ---- 4. a step back during the wind-up: it misses ----
		.waitFor(160, () -> w[0].state() == Shipment.WINDING && w[0].windups > st[1].windups(), wound -> {
			if (wound) {
				BlockPos back = away(level, p[0], w[0], 5);
				if (back != null) p[0].teleportTo(level, back.getX() + 0.5, back.getY(), back.getZ() + 0.5, Set.of(), 0, 0, false);
			}
			body[1] = body(p[0]);
			c.check(wound, "shipment: winds up again after its pause");
		}).idle(Shipment.WINDUP + 4).then(() -> {
			float[] b2 = body(p[0]);
			boolean unhurt = true;
			for (int i = 0; i < b2.length; i++) if (b2[i] < body[1][i] - 0.5f) unhurt = false;
			c.check(w[0].strikes == st[1].strikes() && unhurt, "shipment: stepping out of reach during the wind-up makes it miss");
		})
		// ---- 5. far away: redelivered near you, out of sight ----
		.then(() -> {
			BlockPos far = away(level, p[0], w[0], 70);
			c.check(far != null, "shipment: somewhere 70 blocks off to run to");
			if (far != null) p[0].teleportTo(level, far.getX() + 0.5, far.getY(), far.getZ() + 0.5, Set.of(), 0, 0, false);
			data.nextRedeliver(0);
			st[1] = state(w[0]);
		}).waitFor(80, () -> w[0].redeliveries > st[1].redeliveries(), moved -> {
			double dist = Math.hypot(w[0].getX() - p[0].getX(), w[0].getZ() - p[0].getZ());
			boolean seen = Burnout.seen(p[0], w[0].blockPosition());
			c.check(moved, "shipment: left more than " + (int) Shipment.FAR + " blocks behind, it is redelivered");
			c.check(dist >= Shipment.DELIVER_MIN - 1 && dist <= Shipment.DELIVER_MAX + 1 && !seen,
					"shipment: set down " + Math.round(dist) + " blocks from the player, out of their sight");
			c.check(level.getGameTime() < data.nextRedeliver() && data.nextRedeliver() - level.getGameTime() > Shipment.REDELIVER_GAP - 100,
					"shipment: not again for " + Shipment.REDELIVER_GAP / 20 + " s");
		})
		// ---- 6. left behind unloaded: a copy is redelivered with its health; the old one is stale ----
		.then(() -> {
			w[0].hurtServer(level, level.damageSources().generic(), 20);
			hp[0] = w[0].getHealth();
			c.check(data.health() == hp[0], "shipment: a save before unloading remembers its wounds");
			old[0] = w[0].getUUID();
			// PersistentEntitySectionManager unloads through setRemoved, not remove.
			hp[0] -= 2;
			w[0].setHealth(hp[0]);
			w[0].setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
			data.nextRedeliver(0);
		}).waitFor(60, () -> data.entity() != null && !data.entity().equals(old[0]) && level.getEntity(data.entity()) instanceof Shipment, again -> {
			Shipment n = again ? (Shipment) level.getEntity(data.entity()) : null;
			c.check(again, "shipment: left behind in an unloaded chunk, it is redelivered to its consignee");
			if (n != null) {
				double dist = Math.hypot(n.getX() - p[0].getX(), n.getZ() - p[0].getZ());
				c.check(Math.abs(n.getHealth() - hp[0]) < 1 && dist >= Shipment.DELIVER_MIN - 1 && dist <= Shipment.DELIVER_MAX + 1,
						"shipment: the copy comes " + Math.round(dist) + " blocks off with the health it had (" + n.getHealth() + " of " + hp[0] + ")");
				c.check(level.getEntities(BackroomsEntities.SHIPMENT, e -> e.isAlive()).size() == 1, "shipment: only ever one about");
				w[0] = n;
			}
		})
		// ---- 7. killed: done for the world, the Waybill ----
		.then(() -> w[0].hurtServer(level, level.damageSources().playerAttack(p[0]), 1000))
		.waitFor(40, () -> data.stage() == ShipmentData.DONE, done -> {
			c.check(done, "shipment: killed, it is delivered for good (this world has no other)");
			var drops = level.getEntitiesOfClass(ItemEntity.class, w[0].getBoundingBox().inflate(4), e -> e.getItem().is(BackroomsItems.WAYBILL));
			c.check(drops.size() == 1, "shipment: it leaves the Waybill");
			drops.forEach(Entity::discard);
		}).idle(60).then(() -> {
			c.check(data.stage() == ShipmentData.DONE && level.getEntities(BackroomsEntities.SHIPMENT, e -> e.isAlive()).isEmpty(),
					"shipment: none comes again after");
			// ---- 8. the Waybill: delivers the holder and whoever stands with them to the dispatch bay ----
			double[] to = WaybillItem.destination(level);
			ItemStack wb = new ItemStack(BackroomsItems.WAYBILL);
			if (to == null) {
				System.out.println("[headless] waybill: this world has no dispatch bay");
				wb.finishUsingItem(level, p[0]);
				c.check(wb.getCount() == 1, "waybill: with no dispatch bay it is only paper");
				return;
			}
			ServerPlayer friend = Headless.player(helper, level, p[0].getX() + 2, p[0].getY(), p[0].getZ());
			ServerPlayer stranger = Headless.player(helper, level, p[0].getX() + 12, p[0].getY(), p[0].getZ());
			wb.finishUsingItem(level, p[0]);
			c.check(wb.isEmpty(), "waybill: used up when read through");
			c.check(Math.hypot(p[0].getX() - to[0], p[0].getZ() - to[2]) < 0.6 && Math.abs(p[0].getY() - to[1]) < 0.6,
					"waybill: delivers its holder to the dispatch bay");
			c.check(Math.hypot(friend.getX() - to[0], friend.getZ() - to[2]) < 2.5, "waybill: someone standing with them goes too");
			c.check(Math.hypot(stranger.getX() - to[0], stranger.getZ() - to[2]) > 20, "waybill: someone 12 blocks off doesn't");
			Headless.leave(friend);
			Headless.leave(stranger);
		}).run(() -> {
			Headless.leave(p[0]);
			level.getEntities(BackroomsEntities.SHIPMENT, e -> true).forEach(Entity::discard);
			level.getEntities(BackroomsEntities.BURNOUT, new AABB(cx - 128, -32, cz - 128, cx + 128, 64, cz + 128), e -> true).forEach(Entity::discard);
			data.reset();
		});
	}

	/** A standable cell about {@code r} blocks from the player, on the side away from the Shipment, or null. */
	private static BlockPos away(ServerLevel level, ServerPlayer p, Shipment w, int r) {
		double a0 = Math.atan2(p.getZ() - w.getZ(), p.getX() - w.getX());
		for (int i = 0; i < 200; i++) {
			double a = a0 + (level.getRandom().nextDouble() - 0.5) * (i < 100 ? 1.2 : 3.0);
			double rr = r + (level.getRandom().nextDouble() - 0.5) * 4;
			int x = (int) Math.floor(p.getX() + Math.cos(a) * rr), z = (int) Math.floor(p.getZ() + Math.sin(a) * rr);
			BlockPos cell = new BlockPos(x, Level1Spawner.floorY(level, x, z), z);
			if (level.hasChunkAt(cell) && level.isPositionEntityTicking(cell) && Burnout.standable(level, cell)) return cell;
		}
		return null;
	}

	private static void look(ServerPlayer p, BlockPos at) {
		float yaw = (float) (Math.atan2(at.getZ() + 0.5 - p.getZ(), at.getX() + 0.5 - p.getX()) * 180 / Math.PI) - 90;
		p.teleportTo(p.level(), p.getX(), p.getY(), p.getZ(), Set.of(), yaw, 0, false);
	}

	private static S state(Shipment w) {
		return new S(w.state(), w.woke, w.windups, w.strikes, w.redeliveries);
	}

	private static float[] body(ServerPlayer p) {
		var b = Health.body(p);
		float[] out = new float[BodyPart.values().length];
		for (BodyPart bp : BodyPart.values()) out[bp.ordinal()] = b.part(bp).skin + b.part(bp).muscle;
		return out;
	}
}
