package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.block.BackroomsBlocks;
import com.yeyito.backrooms.block.FluorescentLightBlock;
import com.yeyito.backrooms.client.inventory.PaperDollScreen;
import com.yeyito.backrooms.codex.Codex;
import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.entity.Vacancy;
import com.yeyito.backrooms.entity.VacancyData;
import com.yeyito.backrooms.entity.VacancyHeartItem;
import com.yeyito.backrooms.entity.VacancyRoom;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level0Layout;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The Vacancy in the game (BACKROOMS_QA=vacancy), out past 400 blocks from the spawn. (The spawn rule's gates, how
 * often a try finds a room it can take and how a placed lure is dressed are headless: SpawnTests.vacancy.) Walking in
 * seals it: the
 * doorways grow shut, the heart shows. The first wall slides in and shoves whoever stands there; a blow to the heart
 * stops a slide; the lights go out as the walls come in. Killing the heart drops the Vacancy Heart and puts the room
 * back exactly as it was. Left alone it closes to two by two, squeezes three times (hurts, doesn't kill from full),
 * swallows what you carry (not what you wear) and lets you go. The heart opens a wall (that it rests, and the
 * doorway waiting and growing shut behind you: VacancyTests.heartDoor). The Codex shows it.
 */
final class VacancyQa {
	private VacancyQa() {}

	private static ServerPlayer player(MinecraftServer s) {
		return s.getPlayerList().getPlayers().get(0);
	}

	private static ServerLevel l0(MinecraftServer s) {
		return s.getLevel(Level0.LEVEL);
	}

	private static void cmd(TestSingleplayerContext world, String c) {
		world.getServer().runCommand("execute in backrooms:level_0 run " + c);
	}

	private static void hud(ClientGameTestContext ctx, boolean show) {
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden() == show) mc.gui.hud.toggle(); });
	}

	private static Vacancy vacancy(MinecraftServer s) {
		List<? extends Vacancy> all = l0(s).getEntities(BackroomsEntities.VACANCY, e -> true);
		return all.isEmpty() ? null : all.getFirst();
	}

	/**
	 * The walkthrough, then the player back as it came in: the squeezes bruise and break limbs (a slow walk for whatever
	 * runs next in this world: the Lookalike's chase) and it swallows the inventory.
	 */
	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		String difficulty = server.computeOnServer(s -> s.getWorldData().getDifficulty().getSerializedName());
		var mode = server.computeOnServer(s -> player(s).gameMode());
		var bodyIn = server.computeOnServer(s -> com.yeyito.backrooms.health.Health.body(player(s)).copy());
		List<ItemStack> invIn = server.computeOnServer(s -> {
			Inventory inv = player(s).getInventory();
			List<ItemStack> out = new ArrayList<>();
			for (int i = 0; i < inv.getContainerSize(); i++) out.add(inv.getItem(i).copy());
			return out;
		});
		try {
			walkthrough(ctx, world);
		} finally {
			cmd(world, "kill @e[type=backrooms:vacancy]");
			cmd(world, "kill @e[type=item]");
			cmd(world, "gamemode " + mode.getName() + " @p");
			cmd(world, "difficulty " + difficulty);
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				VacancyData.get(l0(s)).forget(p.getUUID());
				p.setAttached(com.yeyito.backrooms.health.Health.BODY, bodyIn.copy());
				p.setHealth(p.getMaxHealth());
				Inventory inv = p.getInventory();
				for (int i = 0; i < inv.getContainerSize(); i++) inv.setItem(i, invIn.get(i).copy());
			});
		}
	}

	private static void walkthrough(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		long seed = server.computeOnServer(s -> s.overworld().getSeed());
		int[] spawn = Level0.spawnColumn(seed);
		cmd(world, "gamerule spawn_mobs false");
		cmd(world, "difficulty normal");
		cmd(world, "kill @e[type=backrooms:vacancy]");
		cmd(world, "gamemode survival @p");
		server.runOnServer(s -> VacancyData.get(l0(s)).forget(player(s).getUUID()));

		// the gates and how often a try out there finds a room: headless (SpawnTests.vacancy)

		// ---- rooms to use ----
		double fx = spawn[0] + 470.5, fz = spawn[1] + 60.5;
		Level0Qa.tp(ctx, world, fx, fz, 0, 0);
		List<int[]> rooms = server.computeOnServer(s -> {
			ServerLevel l = l0(s);
			Level0Layout layout = new Level0Layout(l.getSeed());
			Set<Long> seen = new HashSet<>();
			List<int[]> out = new ArrayList<>();
			Map<String, Integer> why = new HashMap<>();
			Set<Long> asked = new HashSet<>();
			for (int x = (int) fx - 60; x <= fx + 60; x += 2) {
				for (int z = (int) fz - 60; z <= fz + 60; z += 2) {
					int[] cell = layout.room(x, z);
					if (cell != null && asked.add(((long) cell[0] << 32) ^ cell[2])) why.merge(VacancyRoom.why(l, layout, x, z), 1, Integer::sum);
					VacancyRoom r = VacancyRoom.at(l, layout, x, z);
					if (r == null || !seen.add(((long) r.x0() << 32) ^ r.z0())) continue;
					out.add(new int[] {r.x0(), r.z0(), r.x1(), r.z1(), r.floor(), r.openings().size()});
				}
			}
			System.out.println("[vacancy-qa] rooms by reason " + why);
			out.sort((a, b) -> (a[2] - a[0]) * (a[3] - a[1]) - (b[2] - b[0]) * (b[3] - b[1]));
			return out;
		});
		ClickQa.check(rooms.size() >= 3, "vacancy: rooms it can take out there (" + rooms.size() + " within 60 blocks)");
		if (rooms.size() < 3) return;

		killPath(ctx, world, rooms.get(rooms.size() / 2));
		failPath(ctx, world, rooms.get(0));
		heartItem(ctx, world, rooms.get(1));
		codex(ctx, world);
	}

	/** Every block of the room and its walls, floor to ceiling. */
	private static Map<BlockPos, BlockState> snapshot(ServerLevel l, int[] r) {
		Map<BlockPos, BlockState> out = new HashMap<>();
		for (int x = r[0] - 1; x <= r[2] + 1; x++)
			for (int z = r[1] - 1; z <= r[3] + 1; z++)
				for (int y = r[4]; y <= r[4] + 5; y++) out.put(new BlockPos(x, y, z), l.getBlockState(new BlockPos(x, y, z)));
		return out;
	}

	private static int differ(ServerLevel l, Map<BlockPos, BlockState> snap) {
		int n = 0;
		for (var e : snap.entrySet()) if (l.getBlockState(e.getKey()) != e.getValue()) n++;
		return n;
	}

	/** The doorway columns of the room last claimed. */
	private static List<BlockPos> openings = List.of();

	private static Map<BlockPos, BlockState> claim(ClientGameTestContext ctx, TestSingleplayerContext world, int[] r) {
		var server = world.getServer();
		cmd(world, "kill @e[type=backrooms:vacancy]");
		ctx.waitTicks(3);
		server.runOnServer(s -> VacancyData.get(l0(s)).forget(player(s).getUUID()));
		// stand outside, by the room, so its chunks are loaded
		Level0Qa.tp(ctx, world, r[0] - 3.5, r[1] - 3.5, 0, 0);
		return server.computeOnServer(s -> {
			ServerLevel l = l0(s);
			Map<BlockPos, BlockState> snap = snapshot(l, r);
			VacancyRoom room = VacancyRoom.at(l, new Level0Layout(l.getSeed()), r[0], r[1]);
			if (room == null) return null;
			openings = room.openings();
			Vacancy v = BackroomsEntities.VACANCY.create(l, net.minecraft.world.entity.EntitySpawnReason.NATURAL);
			v.claim(l, room, RandomSource.create(7));
			l.addFreshEntity(v);
			return snap;
		});
	}

	/** Walks the player into the middle of the room and waits for it to seal. */
	private static boolean walkIn(ClientGameTestContext ctx, TestSingleplayerContext world, int[] r) {
		var server = world.getServer();
		double cx = (r[0] + r[2] + 1) / 2.0, cz = (r[1] + r[3] + 1) / 2.0;
		Level0Qa.tp(ctx, world, cx, cz, 0, 0);
		for (int t = 0; t < 60; t++) {
			ctx.waitTicks(1);
			if (server.computeOnServer(s -> vacancy(s) != null && vacancy(s).phase() == Vacancy.Phase.SEALED)) return true;
		}
		return false;
	}

	private static void lookAtHeart(ClientGameTestContext ctx, TestSingleplayerContext world, double back) {
		Vec3 h = world.getServer().computeOnServer(s -> vacancy(s) == null ? null : vacancy(s).position());
		int side = world.getServer().computeOnServer(s -> vacancy(s) == null ? 0 : vacancy(s).heartSide());
		if (h == null) return;
		int[] in = Vacancy.INWARD[side];
		double px = h.x + in[0] * back, pz = h.z + in[1] * back;
		cmd(world, "tp @p " + px + " " + (h.y - 0.5) + " " + pz + " facing " + h.x + " " + (h.y + 1.0) + " " + h.z);
		ctx.waitTicks(3);
	}

	private static void killPath(ClientGameTestContext ctx, TestSingleplayerContext world, int[] r) {
		var server = world.getServer();
		Map<BlockPos, BlockState> snap = claim(ctx, world, r);
		ClickQa.check(snap != null, "vacancy: takes a room (" + (r[2] - r[0] + 1) + " x " + (r[3] - r[1] + 1) + ", " + r[5] + " doorway columns)");
		if (snap == null) return;
		ctx.waitTicks(5);
		boolean lureCounted = server.computeOnServer(s -> Codex.has(player(s), "entities/vacancy"));
		// from outside a doorway, looking in
		if (!openings.isEmpty()) {
			BlockPos o = openings.get(openings.size() / 2);
			double cx = (r[0] + r[2] + 1) / 2.0, cz = (r[1] + r[3] + 1) / 2.0;
			double ox = o.getX() + 0.5, oz = o.getZ() + 0.5;
			double dx = ox - cx, dz = oz - cz, len = Math.hypot(dx, dz);
			double sx = ox + dx / len * 2.5, sz = oz + dz / len * 2.5;
			Level0Qa.tp(ctx, world, sx, sz, 0, 0);
			cmd(world, "tp @p " + sx + " " + Level0Qa.standY(world, sx, sz) + " " + sz + " facing " + cx + " " + (r[4] + 2.6) + " " + cz);
			ctx.waitTicks(5);
		}
		hud(ctx, false);
		Qa.shot(ctx, "vacancy-0-lure");
		hud(ctx, true);

		boolean sealed = walkIn(ctx, world, r);
		ClickQa.check(sealed, "vacancy: walking in seals the room");
		if (!sealed) return;
		ClickQa.check(server.computeOnServer(s -> VacancyData.get(l0(s)).met(player(s).getUUID())
				&& "already met".equals(Vacancy.refused(l0(s), player(s)))), "vacancy: it comes for a player once per world (met, no more tries)");
		ctx.waitTicks(25);
		int[] shut = server.computeOnServer(s -> {
			ServerLevel l = l0(s);
			int open = 0, all = 0;
			for (int[] c : ringOf(r)) {
				for (int y = r[4] + 1; y <= r[4] + 4; y++) {
					all++;
					if (l.getBlockState(new BlockPos(c[0], y, c[1])).isAir()) open++;
				}
			}
			return new int[] {open, all};
		});
		ClickQa.check(shut[0] == 0, "vacancy: the doorways grow shut (" + shut[0] + " of " + shut[1] + " wall blocks still open)");
		boolean shown = ctx.computeOnClient(mc -> {
			for (var e : mc.level.entitiesForRendering()) if (e instanceof Vacancy v && !v.isInvisible() && !v.lurking()) return true;
			return false;
		});
		ClickQa.check(shown, "vacancy: the heart shows once sealed");
		ClickQa.check(!lureCounted, "vacancy: the Codex doesn't count it while it lurks");
		lookAtHeart(ctx, world, 3.0);
		ctx.waitTicks(20);
		ClickQa.check(server.computeOnServer(s -> Codex.has(player(s), "entities/vacancy")), "vacancy: the Codex counts it once its heart shows");
		hud(ctx, false);
		Qa.shot(ctx, "vacancy-1-heart");
		hud(ctx, true);

		// The top of the first breath, from the back of the room looking along it.
		for (int t = 0; t < 200; t++) {
			long left = server.computeOnServer(s -> vacancy(s).nextAt() - l0(s).getGameTime());
			if (left <= Vacancy.BREATH / 2) break;
			ctx.waitTicks(1);
		}
		int hs = server.computeOnServer(s -> vacancy(s).heartSide());
		int[] back = Vacancy.INWARD[hs];
		double bx = (r[0] + r[2] + 1) / 2.0 + back[0] * ((r[2] - r[0]) / 2.0 - 0.2), bz = (r[1] + r[3] + 1) / 2.0 + back[1] * ((r[3] - r[1]) / 2.0 - 0.2);
		cmd(world, "tp @p " + bx + " " + (r[4] + 1) + " " + bz + " facing " + ((r[0] + r[2] + 1) / 2.0 - back[0] * 9) + " " + (r[4] + 2.6) + " " + ((r[1] + r[3] + 1) / 2.0 - back[1] * 9));
		ctx.waitTicks(2);
		hud(ctx, false);
		Qa.shot(ctx, "vacancy-2-breath");
		hud(ctx, true);
		// The first wall (north) slides in at the end of the grace and shoves whoever stands in its row.
		cmd(world, "tp @p " + ((r[0] + r[2] + 1) / 2.0) + " " + (r[4] + 1) + " " + (r[1] + 0.5) + " 180 10");
		int[] before = server.computeOnServer(s -> vacancy(s).bounds());
		boolean slid = false;
		for (int t = 0; t < Vacancy.GRACE + Vacancy.SLIDE + 40; t++) {
			ctx.waitTicks(1);
			int[] b = server.computeOnServer(s -> vacancy(s).bounds());
			if (b[1] == before[1] + 1) {
				slid = true;
				break;
			}
		}
		ctx.waitTicks(3);
		boolean rowWall = server.computeOnServer(s -> {
			ServerLevel l = l0(s);
			for (int x = before[0]; x <= before[2]; x++) for (int y = r[4] + 1; y <= r[4] + 4; y++)
				if (!VacancyRoom.wall(l.getBlockState(new BlockPos(x, y, before[1])))) return false;
			return true;
		});
		double[] pz = server.computeOnServer(s -> new double[] {player(s).getZ(), l0(s).noCollision(player(s)) ? 1 : 0});
		ClickQa.check(slid && rowWall, "vacancy: a wall comes in a block on the out-breath (north row now wall)");
		ClickQa.check(pz[0] >= before[1] + 1 && pz[1] == 1, "vacancy: whoever stands there is shoved in, not walled in (z " + String.format("%.2f", pz[0] - before[1]) + " into the old row)");

		// A blow to the heart stops a slide on its way and puts off the next.
		int moving = -1;
		for (int t = 0; t < Vacancy.BREATH + 20 && moving < 0; t++) {
			ctx.waitTicks(1);
			moving = server.computeOnServer(s -> vacancy(s).moving());
		}
		lookAtHeart(ctx, world, 1.6);
		long[] hit = server.computeOnServer(s -> {
			Vacancy v = vacancy(s);
			int f0 = v.flinches;
			v.hurtServer(l0(s), l0(s).damageSources().playerAttack(player(s)), 2.0F);
			return new long[] {v.flinches - f0, v.moving(), v.nextAt() - l0(s).getGameTime()};
		});
		ClickQa.check(moving >= 0 && hit[0] == 1 && hit[1] == -1 && hit[2] >= Vacancy.FLINCH - 2,
				"vacancy: a blow to the heart stops the wall on its way and the next breath waits (" + hit[2] + " ticks)");
		// A few more steps: the lights go out as the walls come in.
		int[] lit0 = server.computeOnServer(s -> lit(l0(s), vacancy(s)));
		for (int t = 0; t < Vacancy.BREATH * 3 + 20; t++) ctx.waitTicks(1);
		int[] lit1 = server.computeOnServer(s -> lit(l0(s), vacancy(s)));
		int steps = server.computeOnServer(s -> vacancy(s).steps());
		ClickQa.check(steps >= 3 && lit1[0] < lit0[1], "vacancy: the lights go out as the walls come in (" + lit1[0] + " of " + lit1[1] + " lit after " + steps + " steps)");
		lookAtHeart(ctx, world, 1.8);
		hud(ctx, false);
		Qa.shot(ctx, "vacancy-3-closing");
		hud(ctx, true);

		// Kill the heart: it drops its heart and the room goes back as it was.
		cmd(world, "kill @e[type=item]");
		Vec3 at = server.computeOnServer(s -> vacancy(s).position());
		for (int i = 0; i < 40; i++) {
			boolean alive = server.computeOnServer(s -> {
				Vacancy v = vacancy(s);
				if (v == null || !v.isAlive()) return false;
				v.hurtServer(l0(s), l0(s).damageSources().playerAttack(player(s)), 4.0F);
				return v.isAlive();
			});
			if (!alive) break;
			ctx.waitTicks(11);
		}
		ctx.waitTicks(12);
		hud(ctx, false);
		Qa.shot(ctx, "vacancy-4-dies");
		hud(ctx, true);
		ctx.waitTicks(120);
		int[] after = server.computeOnServer(s -> {
			ServerLevel l = l0(s);
			int hearts = 0;
			for (ItemEntity e : l.getEntitiesOfClass(ItemEntity.class, new AABB(at, at).inflate(4))) if (e.getItem().is(BackroomsItems.VACANCY_HEART)) hearts++;
			hearts += player(s).getInventory().countItem(BackroomsItems.VACANCY_HEART);
			return new int[] {hearts, differ(l, snap), vacancy(s) == null ? 1 : 0, VacancyData.get(l).pendingCount()};
		});
		ClickQa.check(after[0] == 1, "vacancy: killed by a player it leaves its heart (" + after[0] + ")");
		ClickQa.check(after[2] == 1 && after[1] == 0 && after[3] == 0, "vacancy: the room goes back exactly as it was (" + after[1] + " blocks differ, " + after[3] + " pending)");
		hud(ctx, false);
		Qa.shot(ctx, "vacancy-5-after");
		hud(ctx, true);
	}

	private static List<int[]> ringOf(int[] r) {
		List<int[]> out = new ArrayList<>();
		for (int i = r[0] - 1; i <= r[2] + 1; i++) {
			out.add(new int[] {i, r[1] - 1});
			out.add(new int[] {i, r[3] + 1});
		}
		for (int j = r[1]; j <= r[3]; j++) {
			out.add(new int[] {r[0] - 1, j});
			out.add(new int[] {r[2] + 1, j});
		}
		return out;
	}

	private static int[] lit(ServerLevel l, Vacancy v) {
		int n = 0;
		for (BlockPos p : v.lights()) {
			BlockState s = l.getBlockState(p);
			if (s.is(BackroomsBlocks.FLUORESCENT_LIGHT) && s.getValue(FluorescentLightBlock.LIT)) n++;
		}
		return new int[] {n, v.lights().size()};
	}

	private static void failPath(ClientGameTestContext ctx, TestSingleplayerContext world, int[] r) {
		var server = world.getServer();
		cmd(world, "kill @e[type=item]");
		Map<BlockPos, BlockState> snap = claim(ctx, world, r);
		if (snap == null) {
			ClickQa.check(false, "vacancy: takes a second room");
			return;
		}
		cmd(world, "clear @p");
		cmd(world, "give @p minecraft:bread 12");
		cmd(world, "give @p backrooms:bandage 3");
		cmd(world, "item replace entity @p armor.chest with minecraft:leather_chestplate");
		cmd(world, "effect give @p minecraft:instant_health 1 4 true");
		ctx.waitTicks(10);
		boolean sealed = walkIn(ctx, world, r);
		ClickQa.check(sealed, "vacancy: seals a second room");
		if (!sealed) return;
		float hp0 = server.computeOnServer(s -> player(s).getHealth());
		int total = server.computeOnServer(s -> vacancy(s).totalSteps());
		// Left alone: it closes to two by two, then squeezes. Poll until it's gone.
		int limit = Vacancy.GRACE + (total + 2) * Vacancy.BREATH + Vacancy.SQUEEZE_WARN + Vacancy.SQUEEZES * Vacancy.SQUEEZE_GAP + 200;
		boolean shotDark = false;
		int[] min = null;
		boolean dark = false;
		for (int t = 0; t < limit; t++) {
			ctx.waitTicks(1);
			Object[] st = server.computeOnServer(s -> {
				Vacancy v = vacancy(s);
				return v == null ? null : new Object[] {v.phase(), v.bounds(), lit(l0(s), v)[0]};
			});
			if (st == null) break;
			if (st[0] == Vacancy.Phase.SQUEEZE) {
				min = (int[]) st[1];
				dark = (int) st[2] == 0;
				if (!shotDark) {
					shotDark = true;
					lookAtHeart(ctx, world, 1.0);
					hud(ctx, false);
					Qa.shot(ctx, "vacancy-6-squeeze");
					hud(ctx, true);
				}
			}
		}
		ClickQa.check(min != null && min[2] - min[0] + 1 == 2 && min[3] - min[1] + 1 == 2, "vacancy: left alone it closes to two by two, then squeezes");
		ClickQa.check(dark, "vacancy: every light is out by then");
		ctx.waitTicks(5);
		Object[] res = server.computeOnServer(s -> {
			ServerPlayer p = player(s);
			Inventory inv = p.getInventory();
			int carried = 0;
			for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) carried += inv.getItem(i).getCount();
			carried += inv.getItem(Inventory.SLOT_OFFHAND).getCount();
			boolean worn = p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).is(Items.LEATHER_CHESTPLATE);
			var body = com.yeyito.backrooms.health.Health.body(p);
			StringBuilder hurt = new StringBuilder();
			for (var bp : com.yeyito.backrooms.health.BodyPart.values()) {
				var part = body.part(bp);
				hurt.append(bp.name().toLowerCase()).append(" muscle ").append((int) part.muscle).append(part.bone != 0 ? " bone " + part.bone : "").append("; ");
			}
			return new Object[] {p.isAlive(), p.getHealth(), carried, worn, hurt.toString()};
		});
		float hp1 = (float) res[1];
		ClickQa.check((boolean) res[0] && hp1 < hp0 - 2, "vacancy: the squeezes hurt but don't kill from full (" + hp0 + " -> " + hp1 + ", " + res[4] + ")");
		ClickQa.check((int) res[2] == 0 && (boolean) res[3], "vacancy: it swallows everything carried, not what's worn (" + res[2] + " left, armour kept " + res[3] + ")");
		ctx.waitTicks(80);
		int diff = server.computeOnServer(s -> differ(l0(s), snap));
		ClickQa.check(diff == 0 && server.computeOnServer(s -> vacancy(s) == null), "vacancy: then it lets go and the room is as it was (" + diff + " blocks differ)");
		hud(ctx, false);
		Qa.shot(ctx, "vacancy-7-spat-out");
		hud(ctx, true);
		cmd(world, "effect give @p minecraft:instant_health 1 4 true");
		cmd(world, "clear @p");
	}

	private static void heartItem(ClientGameTestContext ctx, TestSingleplayerContext world, int[] r) {
		var server = world.getServer();
		cmd(world, "kill @e[type=backrooms:vacancy]");
		// Stand in the room by its north wall, facing it, the heart in hand.
		double cx = (r[0] + r[2] + 1) / 2.0;
		cmd(world, "tp @p " + cx + " " + (r[4] + 1) + " " + (r[1] + 0.7) + " 180 0");
		ctx.waitTicks(10);
		Object[] used = server.computeOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel l = l0(s);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BackroomsItems.VACANCY_HEART));
			BlockPos wall = new BlockPos((int) Math.floor(cx), r[4] + 2, r[1] - 1);
			List<BlockPos> door = VacancyHeartItem.doorway(l, wall, Direction.SOUTH);
			if (door == null) return null;
			List<BlockState> was = new ArrayList<>();
			for (BlockPos b : door) was.add(l.getBlockState(b));
			var res = p.getMainHandItem().useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(wall), Direction.SOUTH, wall, false)));
			boolean open = true;
			for (BlockPos b : door) open &= l.getBlockState(b).isAir();
			return new Object[] {res.consumesAction(), open, door, was, p.getCooldowns().isOnCooldown(p.getMainHandItem())};
		});
		if (used == null) {
			ClickQa.check(false, "vacancy: the heart opens the north wall of a room (no doorway fits, for the picture)");
			return;
		}
		// that it opens and rests, and that the doorway waits while stood in and grows shut, are checked headless
		// (VacancyTests.heartDoor); here the picture of the open wall
		if (!((boolean) used[0] && (boolean) used[1])) ClickQa.check(false, "vacancy: the heart held to a wall opens a doorway (for the picture)");
		hud(ctx, false);
		Qa.shot(ctx, "vacancy-8-heart-door");
		hud(ctx, true);
	}

	private static void codex(ClientGameTestContext ctx, TestSingleplayerContext world) {
		ctx.waitTicks(10);
		ctx.setScreen(() -> new PaperDollScreen(Qa.mc().player));
		ctx.waitTicks(3);
		ctx.runOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).setTab(PaperDollScreen.Tab.CODEX));
		ctx.runOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).setCodexCategory(1));
		// The grid lists what this install has found, in the order found: find the Vacancy's slot in that list.
		var l0 = Codex.catalog(Codex.ENTITIES, "level_0");
		int idx = ctx.computeOnClient(mc -> com.yeyito.backrooms.client.inventory.ClientCodex.found().stream().filter(l0::contains).toList().indexOf("entities/vacancy"));
		int[] p = ctx.computeOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).codexSlotCenter(idx));
		double s = ctx.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
		ctx.getInput().setCursorPos(p[0] * s, p[1] * s);
		ctx.waitTicks(2);
		ctx.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(3);
		ctx.getInput().setCursorPos(1500, 1000);
		String sel = ctx.computeOnClient(mc -> ((PaperDollScreen) mc.gui.screen()).codexSelected());
		ClickQa.check("entities/vacancy".equals(sel), "vacancy: its Codex entry opens (" + sel + ")");
		Qa.shot(ctx, "vacancy-9-codex");
		ctx.setScreen(() -> null);
	}
}
