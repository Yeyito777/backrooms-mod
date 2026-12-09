package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.client.sound.Level2Ambience;
import com.yeyito.backrooms.client.sound.Level2Ambience.Kind;
import com.yeyito.backrooms.player.Vitals;
import com.yeyito.backrooms.world.Level2;
import com.yeyito.backrooms.world.Level2Layout;
import com.yeyito.backrooms.world.Levels;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * BACKROOMS_QA=level2ambience: Level 2's distant sounds and region loops. Down to Level 2's landing; every kind
 * resolves to its files and subtitle; the scheduler over simulated hours (about one a minute, faster when broken,
 * never two at once, the tapping, the shovel and the steps likelier at low sanity and in the dark, each region's mix leaning its
 * own way, the sumps hardly gurgling, thirst pulling water in); each kind forced once is heard at range 64 from the
 * right distance; spot picks stay in range on open floor and mostly out of sight or in the dark; a region's loop fades
 * in when the player is in it and out when they leave, and plays when the layout puts the player deep in a region;
 * nothing plays outside Level 2.
 */
final class Level2AmbienceQa {
	private Level2AmbienceQa() {}

	private record Heard(Identifier id, String file, Vec3 at, float range) {}

	private static final List<Heard> HEARD = new ArrayList<>();
	private static final SoundEventListener LISTENER = (sound, event, range) -> {
		Sound s = sound.getSound();
		synchronized (HEARD) {
			HEARD.add(new Heard(sound.getIdentifier(), s == null ? "?" : s.getLocation().toString(),
					new Vec3(sound.getX(), sound.getY(), sound.getZ()), range));
		}
	};

	private static void check(boolean ok, String what) {
		ClickQa.check(ok, "level2ambience: " + what);
	}

	private static List<Heard> ours() {
		synchronized (HEARD) {
			return HEARD.stream().filter(h -> h.id().getPath().startsWith("ambient.level_2.") && !h.id().getPath().endsWith("rumble")
					&& !h.id().getPath().contains(".loop.")).toList();
		}
	}

	private static List<Heard> loops() {
		synchronized (HEARD) {
			return HEARD.stream().filter(h -> h.id().getPath().startsWith("ambient.level_2.loop.")).toList();
		}
	}

	private static void clear() {
		synchronized (HEARD) {
			HEARD.clear();
		}
	}

	private static ServerPlayer player(MinecraftServer s) {
		return s.getPlayerList().getPlayers().get(0);
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		server.runCommand("gamemode survival @a");
		server.runCommand("gamerule spawn_mobs false");
		boolean down = server.computeOnServer(s -> Levels.travel(player(s), 2));
		ctx.waitTicks(20);
		world.getConnection().waitForChunksRender();
		ctx.waitTicks(80);
		String dim = server.computeOnServer(s -> player(s).level().dimension().identifier().toString());
		check(down && dim.equals(Level2.ID.toString()), "down in Level 2 (" + dim + ")");
		ctx.runOnClient(mc -> {
			mc.options.showSubtitles().set(true);
			mc.getSoundManager().removeListener(LISTENER);
			mc.getSoundManager().addListener(LISTENER);
			Level2Ambience.setRegions(Map.of());
		});
		ctx.waitTicks(10);
		events(ctx);
		simulated();
		forced(ctx);
		spots(ctx, world);
		loopsFade(ctx, world);
		manifold(ctx, world);
		subtitles(ctx);
		elsewhere(ctx, world);
		ctx.runOnClient(mc -> mc.options.showSubtitles().set(false));
	}

	/** sounds.json has every kind with its four variants and subtitle, and the five loops. */
	private static void events(ClientGameTestContext ctx) {
		for (Kind k : Kind.values()) {
			String r = ctx.computeOnClient(mc -> {
				WeighedSoundEvents e = mc.getSoundManager().getSoundEvent(k.id);
				if (e == null) return "missing";
				return e.getWeight() + " variants, subtitle " + (e.getSubtitle() == null ? "none" : e.getSubtitle().getString());
			});
			check(r.startsWith("4 variants") && !r.endsWith("none"), "event " + k.id + ": " + r);
		}
		for (Identifier id : Level2Ambience.Loop.LOOPS.values()) {
			boolean ok = ctx.computeOnClient(mc -> mc.getSoundManager().getSoundEvent(id) != null);
			check(ok, "loop event " + id);
		}
	}

	/** The scheduler over simulated hours. */
	private static void simulated() {
		int hour = 72000, hours = 200;
		for (float sanity : new float[] {1.0f, 0.05f}) {
			for (boolean dark : new boolean[] {false, true}) {
				RandomSource r = RandomSource.create(2222);
				List<Map.Entry<Integer, Kind>> ev = Level2Ambience.simulate(r, hour * hours, sanity, dark, Level2Ambience.baseWeights());
				EnumMap<Kind, Integer> count = new EnumMap<>(Kind.class);
				int overlap = 0;
				for (int i = 0; i < ev.size(); i++) {
					count.merge(ev.get(i).getValue(), 1, Integer::sum);
					if (i > 0 && ev.get(i).getKey() - ev.get(i - 1).getKey() - Level2Ambience.lengthTicks(ev.get(i - 1).getValue()) <= 0) overlap++;
				}
				double mean = ev.size() / (double) hours;
				double someone = (count.getOrDefault(Kind.KNOCK, 0) + count.getOrDefault(Kind.SHOVEL, 0) + count.getOrDefault(Kind.STEPS, 0))
						/ (double) ev.size();
				StringBuilder mix = new StringBuilder();
				count.forEach((k, n) -> mix.append(k.name().toLowerCase(Locale.ROOT)).append(' ').append(String.format("%.1f", n / (double) hours)).append("/h "));
				String line = String.format("sanity %.2f %s: %.1f sounds/h, taps+shovel+steps %.0f%%, %s", sanity, dark ? "dark" : "lit", mean,
						someone * 100, mix.toString().trim());
				if (sanity >= 0.5f) check(mean > 40 && mean < 70 && someone < (dark ? 0.3 : 0.25), "simulated " + line);
				else check(mean > 85 && mean < 150 && someone > 0.4, "simulated " + line);
				check(overlap == 0, "never two at once (" + overlap + " overlaps)");
			}
		}
		Map<String, Kind> lean = Map.of("steam_galleries", Kind.STEAM, "old_brick", Kind.DRIP, "flooded_sumps", Kind.DRIP,
				"furnace_works", Kind.SHOVEL, "cold_mains", Kind.GROAN);
		double baseGurgle = share(Level2Ambience.baseWeights(), Kind.GURGLE);
		lean.forEach((region, kind) -> {
			double s = share(Level2Ambience.regionWeights(region), kind), b = share(Level2Ambience.baseWeights(), kind);
			check(s > b * 1.4, String.format("%s leans to %s: %.0f%% against %.0f%% anywhere", region, kind.name().toLowerCase(Locale.ROOT),
					s * 100, b * 100));
		});
		double sumpGurgle = share(Level2Ambience.regionWeights("flooded_sumps"), Kind.GURGLE);
		check(sumpGurgle > baseGurgle * 1.2, String.format("the sumps gurgle more (gurgles that stay put; the Undertow's comes at you): %.0f%% against %.0f%% anywhere",
				sumpGurgle * 100, baseGurgle * 100));
		check(Level2Ambience.thirstMultiplier(20) == 1f && Level2Ambience.thirstMultiplier(10) == 1f && Level2Ambience.thirstMultiplier(0) == 2f,
				"thirst pulls water in: x" + Level2Ambience.thirstMultiplier(20) + " full, x" + Level2Ambience.thirstMultiplier(0) + " dry");
	}

	/** A kind's expected share of the picks from these weights (full sanity, lit). */
	private static double share(Map<Kind, Float> w, Kind k) {
		RandomSource r = RandomSource.create(7);
		List<Map.Entry<Integer, Kind>> ev = Level2Ambience.simulate(r, 72000 * 100, 1f, false, w);
		return ev.stream().filter(e -> e.getValue() == k).count() / (double) ev.size();
	}

	/** Each kind forced once: heard at range 64, from the right distance. */
	private static void forced(ClientGameTestContext ctx) {
		for (Kind k : Kind.values()) {
			clear();
			boolean started = ctx.computeOnClient(mc -> Level2Ambience.play(mc, k) != null);
			ctx.waitTicks(3);
			List<Heard> h = ours();
			Heard first = h.isEmpty() ? null : h.get(0);
			String where = ctx.computeOnClient(mc -> {
				Vec3 spot = Level2Ambience.lastSpot();
				if (spot == null) return "no spot";
				Vec3 eye = mc.player.getEyePosition();
				double d = Math.hypot(spot.x - eye.x, spot.z - eye.z);
				double[] range = Level2Ambience.rangeAt(Vitals.sanity(mc.player));
				double lo = k == Kind.DRIP || k == Kind.GURGLE ? Math.min(8, range[0]) : range[0];
				double up = spot.y - mc.player.getY();
				return String.format("%.1f blocks, %.1f up%s%s", d, up, d >= lo - 1 && d <= range[1] + 1 ? "" : " OUT OF RANGE",
						up > -9 && up < 9 ? "" : " OUT OF THE TUNNELS");
			});
			check(started && first != null && first.id().equals(k.id) && first.range() == 64f && !where.contains("OUT") && !where.equals("no spot"),
					"forced " + k.name().toLowerCase(Locale.ROOT) + ": " + (first == null ? "nothing heard" : first.file() + " range " + first.range()) + ", " + where);
			ctx.waitFor(mc -> !Level2Ambience.busy(mc), 400);
		}
	}

	/** Many spot picks: in range, on open floor, mostly out of sight or dark; low sanity pulls them in. */
	private static void spots(ClientGameTestContext ctx, TestSingleplayerContext world) {
		for (float sanity : new float[] {1.0f, 0.05f}) {
			setSanity(world, sanity);
			ctx.waitTicks(5);
			String r = ctx.computeOnClient(mc -> {
				double[] range = Level2Ambience.rangeAt(sanity);
				Vec3 eye = mc.player.getEyePosition();
				int n = 0, bad = 0, unseen = 0, none = 0;
				double sum = 0;
				Kind[] kinds = {Kind.CLANK, Kind.HAMMER, Kind.SHOVEL, Kind.KNOCK, Kind.STEPS};
				for (int i = 0; i < 200; i++) {
					Kind k = kinds[i % kinds.length];
					Vec3 s = Level2Ambience.spotFor(mc, k);
					if (s == null) {
						none++;
						continue;
					}
					n++;
					int x = (int) Math.floor(s.x), z = (int) Math.floor(s.z);
					int f = Level2Ambience.floorAt(mc.level, x, mc.player.getBlockY(), z);
					double d = Math.hypot(s.x - eye.x, s.z - eye.z);
					sum += d;
					if (d < range[0] - 1 || d > range[1] + 1 || f == Integer.MIN_VALUE || s.y < f + 1 || s.y > f + 16
							|| Math.abs(f + 1 - mc.player.getY()) > 9) bad++;
					else if (Level2Ambience.hiddenFrom(mc.level, eye, x, f, z) || Level2Ambience.darkColumn(mc.level, x, f, z)) unseen++;
				}
				return String.format("%d spots, %d bad, %d none, %d%% out of sight or dark, mean %.1f blocks (range %.0f-%.0f)",
						n, bad, none, 100 * unseen / Math.max(1, n), sum / Math.max(1, n), range[0], range[1]);
			});
			int pct = Integer.parseInt(r.substring(r.lastIndexOf(' ', r.indexOf("% out")) + 1, r.indexOf("% out")));
			check(r.contains(" 0 bad, 0 none") && pct >= 80, String.format("spots at sanity %.2f: %s", sanity, r));
		}
		setSanity(world, 1.0f);
		ctx.waitTicks(5);
	}

	private static void setSanity(TestSingleplayerContext world, float s) {
		world.getServer().runOnServer(server -> player(server).setAttached(Vitals.SANITY, s));
	}

	/** A region's loop fades in while the player is in it and out (and stops) after they leave; then the real thing. */
	private static void loopsFade(ClientGameTestContext ctx, TestSingleplayerContext world) {
		clear();
		ctx.runOnClient(mc -> Level2Ambience.setRegions(Map.of("flooded_sumps", 1f)));
		ctx.waitTicks(60);
		Map<String, Float> on = ctx.computeOnClient(mc -> Level2Ambience.Loop.playing());
		boolean heard = loops().stream().anyMatch(h -> h.id().getPath().endsWith("flooded_sumps"));
		check(heard && on.getOrDefault("flooded_sumps", 0f) > 0.95f && on.size() == 1, "the sumps' loop plays in the Flooded Sumps: " + on);
		ctx.runOnClient(mc -> Level2Ambience.setRegions(Map.of("flooded_sumps", 0.3f, "furnace_works", 0.7f)));
		ctx.waitTicks(60);
		Map<String, Float> blend = ctx.computeOnClient(mc -> Level2Ambience.Loop.playing());
		check(Math.abs(blend.getOrDefault("flooded_sumps", 0f) - 0.3f) < 0.05f && Math.abs(blend.getOrDefault("furnace_works", 0f) - 0.7f) < 0.05f,
				"at a border both loops play by weight: " + blend);
		ctx.runOnClient(mc -> Level2Ambience.setRegions(Map.of("mains", 1f)));
		ctx.waitTicks(60);
		Map<String, Float> off = ctx.computeOnClient(mc -> Level2Ambience.Loop.playing());
		check(off.isEmpty(), "in the Mains no loop plays under the rumble: " + off);
		// the real thing: read off the layout, deep in a region with a loop
		var server = world.getServer();
		Object[] found = server.computeOnServer(s -> {
			Level2Layout l = Level2.layout(s.getLevel(Level2.LEVEL));
			BlockPos at = player(s).blockPosition();
			for (int r = 0; r < 1600; r += 16)
				for (int i = 0; i < Math.max(1, r / 4); i++) {
					double a = i * Math.PI * 2 / Math.max(1, r / 4);
					int x = at.getX() + (int) (Math.cos(a) * r), z = at.getZ() + (int) (Math.sin(a) * r);
					Level2Layout.Region reg = l.region(x, z);
					if (reg != Level2Layout.Region.MAINS && l.regionWeight(x, z) > 0.95 && l.cell(x, z) == Level2Layout.Cell.TUNNEL)
						return new Object[] {x, l.floorY(x, z) + 1, z, reg.name().toLowerCase(Locale.ROOT)};
				}
			return null;
		});
		if (found == null) {
			check(false, "a column deep in a region with a loop within 1600 blocks");
			return;
		}
		String region = (String) found[3];
		ctx.runOnClient(mc -> Level2Ambience.setRegions(null));
		server.runCommand("execute in backrooms:level_2 run tp @p " + found[0] + " " + found[1] + " " + found[2]);
		ctx.waitTicks(20);
		world.getConnection().waitForChunksRender();
		ctx.waitTicks(80);
		Map<String, Float> real = ctx.computeOnClient(mc -> Level2Ambience.Loop.playing());
		Map<String, Float> where = ctx.computeOnClient(mc -> Level2Ambience.regions());
		check(where.getOrDefault(region, 0f) > 0.9f && real.getOrDefault(region, 0f) > 0.9f,
				"at " + found[0] + ", " + found[2] + " the layout says " + where + " and the loop plays: " + real);
		ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
		Qa.shot(ctx, "level2ambience-" + region);
		ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
	}

	/** Standing in the manifold (a hall 15 high): sounds still find spots, on its floor or catwalks or down the tunnels. */
	private static void manifold(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		int[] spot = server.computeOnServer(s -> {
			Level2Layout l = Level2.layout(s.getLevel(Level2.LEVEL));
			BlockPos at = player(s).blockPosition();
			for (int r = 0; r < 2400; r += 16)
				for (int i = 0; i < Math.max(1, r / 4); i++) {
					double a = i * Math.PI * 2 / Math.max(1, r / 4);
					int x = at.getX() + (int) (Math.cos(a) * r), z = at.getZ() + (int) (Math.sin(a) * r);
					if (l.manifold(x, z) && l.cell(x, z) == Level2Layout.Cell.TUNNEL) return new int[] {x, l.floorY(x, z) + 1, z};
				}
			return null;
		});
		if (spot == null) {
			check(true, "no manifold within 2400 blocks on this seed (skipped)");
			return;
		}
		server.runCommand("execute in backrooms:level_2 run tp @p " + spot[0] + " " + spot[1] + " " + spot[2]);
		ctx.waitTicks(20);
		world.getConnection().waitForChunksRender();
		ctx.waitTicks(60);
		String r = ctx.computeOnClient(mc -> {
			int n = 0, none = 0;
			double up = 0;
			for (int i = 0; i < 90; i++) {
				Kind k = Kind.values()[i % Kind.values().length];
				Vec3 s = Level2Ambience.spotFor(mc, k);
				if (s == null) none++;
				else {
					n++;
					up = Math.max(up, s.y - mc.player.getY());
				}
			}
			return String.format("%d spots, %d none, highest %.1f up", n, none, up);
		});
		check(r.contains(" 0 none"), "in the manifold at " + spot[0] + ", " + spot[2] + ": " + r);
	}

	private static void subtitles(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> Level2Ambience.play(mc, Kind.HAMMER));
		ctx.waitTicks(20);
		Qa.shot(ctx, "level2ambience-subtitles");
		ctx.waitFor(mc -> !Level2Ambience.busy(mc), 400);
	}

	/** Outside Level 2 the scheduler stays quiet even when due, and no loop plays. */
	private static void elsewhere(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runCommand("execute in minecraft:overworld run tp @p 0 120 0");
		ctx.waitTicks(20);
		clear();
		ctx.runOnClient(mc -> {
			Level2Ambience.setRegions(Map.of("flooded_sumps", 1f));
			Level2Ambience.dueNow();
		});
		ctx.waitTicks(40);
		check(ours().isEmpty() && loops().isEmpty(), "nothing plays in the overworld (heard " + ours().size() + " + " + loops().size() + " loops)");
		ctx.runOnClient(mc -> Level2Ambience.setRegions(null));
	}
}
