package com.yeyito.backrooms.gametest.server;

import com.yeyito.backrooms.entity.BackroomsEntities;
import com.yeyito.backrooms.item.BackroomsItems;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;

/** The playtest record (player/RunLog): a join, a creature's hit, a snapshot with the items picked up, a death. */
public class RunLogTests {
	// Run alone: every stand-in is named "headless", and a wandering Tenant can kill
	// the subject before the first inventory snapshot.
	@GameTest(environment = "backrooms-gametest:run_log", maxTicks = 900)
	public void record(GameTestHelper helper) {
		Checks c = new Checks(helper);
		Path log = Headless.server(helper).getWorldPath(LevelResource.ROOT).resolve("backrooms/runlog.jsonl");
		ServerPlayer p = Headless.playerAtSpawn(helper);
		String me = "\"player\":\"" + p.getGameProfile().name() + "\"";
		int start = lines(log).size();
		ServerLevel level = (ServerLevel) p.level();
		var tenant = BackroomsEntities.TENANT.create(level, EntitySpawnReason.COMMAND);
		tenant.setPos(p.getX() + 2, p.getY(), p.getZ());
		p.hurtServer(level, level.damageSources().mobAttack(tenant), 3f);
		p.getInventory().add(new ItemStack(BackroomsItems.ALMOND_WATER, 3));
		Steps steps = new Steps(helper, c);
		steps.waitFor(700, () -> since(log, start).stream().anyMatch(l -> l.contains(me) && l.contains("\"event\":\"snap\"") && l.contains("\"almond_water\":3")),
				ok -> c.check(ok, "runlog: a snapshot lists the items gained since the join"));
		steps.then(() -> {
			List<String> mine = since(log, start).stream().filter(l -> l.contains(me)).toList();
			c.check(mine.stream().anyMatch(l -> l.contains("\"event\":\"hit\"") && l.contains("\"by\":\"tenant\"")), "runlog: a creature's hit is recorded with what hit");
			c.check(mine.stream().anyMatch(l -> l.contains("\"event\":\"snap\"") && l.contains("\"region\":\"") && l.contains("\"fromStart\":")),
					"runlog: a Level 0 snapshot has the region and the distance from the spawn");
			p.kill(level);
		});
		steps.waitFor(40, () -> since(log, start).stream().anyMatch(l -> l.contains(me) && l.contains("\"event\":\"death\"")),
				ok -> c.check(ok, "runlog: the death is recorded"));
		steps.run(() -> Headless.leave(p));
	}

	private static List<String> since(Path log, int start) {
		List<String> all = lines(log);
		return all.subList(Math.min(start, all.size()), all.size());
	}

	private static List<String> lines(Path log) {
		try {
			return Files.exists(log) ? Files.readAllLines(log) : List.of();
		} catch (IOException e) {
			return List.of();
		}
	}
}
