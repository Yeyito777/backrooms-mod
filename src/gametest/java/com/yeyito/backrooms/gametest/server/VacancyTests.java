package com.yeyito.backrooms.gametest.server;

import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.entity.VacancyHeartItem;
import com.yeyito.backrooms.entity.VacancyRoom;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level0Layout;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The Vacancy Heart read off the server (moved from VacancyQa.heartItem, which keeps the picture of the open wall). */
public class VacancyTests {
	/**
	 * Held to a room's north wall the heart opens a doorway two high through it and rests; someone standing in the
	 * doorway past its time keeps it open, and once they step out it grows shut exactly as it was. The room is the
	 * client QA's (the second smallest a Vacancy could take within 60 blocks of (470, 60) off the spawn) or, where its
	 * north wall takes no doorway on this seed, the next that does.
	 */
	@GameTest(environment = "backrooms-gametest:creature_behaviour", maxTicks = VacancyHeartItem.OPEN + 400)
	public void heartDoor(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel l = Headless.level0(helper);
		int[] spawn = Level0.spawnColumn(Headless.seed(helper));
		double fx = spawn[0] + 470.5, fz = spawn[1] + 60.5;
		Headless.loadChunks(l, (int) fx, (int) fz, 72);
		List<int[]> rooms = rooms(l, fx, fz);
		c.check(!rooms.isEmpty(), "vacancy: rooms it can take out there (" + rooms.size() + " within 60 blocks)");
		// the client QA's room (the second smallest) first, then the others, until one's north wall takes a doorway
		if (rooms.size() > 1) rooms.addFirst(rooms.remove(1));
		int pick = -1;
		for (int i = 0; i < rooms.size() && pick < 0; i++) {
			int[] room = rooms.get(i);
			if (VacancyHeartItem.doorway(l, new BlockPos((int) Math.floor((room[0] + room[2] + 1) / 2.0), room[4] + 2, room[1] - 1), Direction.SOUTH) != null) pick = i;
		}
		c.check(pick >= 0, "vacancy: the heart opens the north wall of a room" + (pick < 0 ? " (no doorway fits in " + rooms.size() + " rooms)" : ""));
		if (pick < 0) {
			c.done();
			return;
		}
		int[] r = rooms.get(pick);
		l.getEntities(BackroomsEntities.VACANCY, e -> true).forEach(Entity::discard);
		// stand in the room by its north wall, facing it, the heart in hand
		double cx = (r[0] + r[2] + 1) / 2.0;
		ServerPlayer p = Headless.player(helper, l, cx, r[4] + 1, r[1] + 0.7);
		p.setYRot(180);
		p.setYHeadRot(180);
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BackroomsItems.VACANCY_HEART));
		BlockPos wall = new BlockPos((int) Math.floor(cx), r[4] + 2, r[1] - 1);
		List<BlockPos> door = VacancyHeartItem.doorway(l, wall, Direction.SOUTH);
		List<BlockState> was = new ArrayList<>();
		for (BlockPos b : door) was.add(l.getBlockState(b));
		var res = p.getMainHandItem().useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(wall), Direction.SOUTH, wall, false)));
		boolean open = true;
		for (BlockPos b : door) open &= l.getBlockState(b).isAir();
		c.check(res.consumesAction() && open && p.getCooldowns().isOnCooldown(p.getMainHandItem()),
				"vacancy: the heart held to a wall opens a doorway two high through it (" + door.size() / 2 + " thick) and rests");
		// stand in the doorway past its time: it waits; step out and it grows shut
		BlockPos d0 = door.getFirst();
		p.teleportTo(l, d0.getX() + 0.5, d0.getY(), d0.getZ() + 0.5, Set.of(), 180, 0, false);
		boolean[] waited = new boolean[1];
		new Steps(helper, c)
				.idle(VacancyHeartItem.OPEN + 20)
				.then(() -> {
					waited[0] = l.getBlockState(d0).isAir();
					p.teleportTo(l, cx, r[4] + 1, r[1] + 2.5, Set.of(), 180, 0, false);
				})
				.idle(25)
				.then(() -> {
					boolean closed = true;
					for (int i = 0; i < door.size(); i++) if (l.getBlockState(door.get(i)) != was.get(i)) closed = false;
					c.check(waited[0] && closed, "vacancy: the doorway waits while someone stands in it, then grows shut as it was (" + waited[0] + ", " + closed + ")");
				})
				.run(() -> Headless.leave(p));
	}

	/** VacancyQa's rooms: every room a Vacancy could take within 60 blocks of (fx, fz), smallest first. */
	private static List<int[]> rooms(ServerLevel l, double fx, double fz) {
		Level0Layout layout = new Level0Layout(l.getSeed());
		Set<Long> seen = new HashSet<>();
		List<int[]> out = new ArrayList<>();
		for (int x = (int) fx - 60; x <= fx + 60; x += 2) {
			for (int z = (int) fz - 60; z <= fz + 60; z += 2) {
				VacancyRoom room = VacancyRoom.at(l, layout, x, z);
				if (room == null || !seen.add(((long) room.x0() << 32) ^ room.z0())) continue;
				out.add(new int[] {room.x0(), room.z0(), room.x1(), room.z1(), room.floor(), room.openings().size()});
			}
		}
		out.sort((a, b) -> (a[2] - a[0]) * (a[3] - a[1]) - (b[2] - b[0]) * (b[3] - b[1]));
		return out;
	}
}
