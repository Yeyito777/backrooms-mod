package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.client.sound.Level1Ambience;
import com.yeyito.backrooms.client.sound.Level1Ambience.Kind;
import com.yeyito.backrooms.player.Vitals;
import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Layout;
import com.yeyito.backrooms.world.Levels;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.core.BlockPos;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * BACKROOMS_QA=level1ambience: Level 1's distant sounds and region loops. Down to Level 1's landing; every kind
 * resolves to its files and subtitle; the scheduler over simulated hours (about one a minute, faster when broken, never
 * two at once, the racks and steps likelier at low sanity and in the dark, each region's mix leaning its own way);
 * each kind forced once is heard at range 64 from the right distance; spot picks stay in range on open floor and
 * mostly out of sight or in the dark; a region's loop fades in when the player is in it and out when they leave;
 * nothing plays outside Level 1.
 */
final class Level1AmbienceQa {
	private Level1AmbienceQa() {}

	private static final Map<Kind, Integer> VARIANTS = Map.of(Kind.SHUTTER, 4, Kind.FORKLIFT, 4, Kind.PALLET, 4, Kind.BREAKER, 4,
			Kind.CHAINS, 4, Kind.DRIP, 5, Kind.RACKS, 4, Kind.STEPS, 4);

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
		ClickQa.check(ok, "level1ambience: " + what);
	}

	private static List<Heard> ours() {
		synchronized (HEARD) {
			return HEARD.stream().filter(h -> h.id().getPath().startsWith("ambient.level_1.") && !h.id().getPath().endsWith("hum")
					&& !h.id().getPath().contains(".loop.")).toList();
		}
	}

	private static List<Heard> loops() {
		synchronized (HEARD) {
			return HEARD.stream().filter(h -> h.id().getPath().startsWith("ambient.level_1.loop.")).toList();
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
		boolean down = server.computeOnServer(s -> Levels.descend(player(s)));
		ctx.waitTicks(20);
		world.getConnection().waitForChunksRender();
		ctx.waitTicks(60);
		String dim = server.computeOnServer(s -> player(s).level().dimension().identifier().toString());
		check(down && dim.equals(Level1.ID.toString()), "down in Level 1 (" + dim + ")");
		ctx.runOnClient(mc -> {
			mc.options.showSubtitles().set(true);
			mc.getSoundManager().removeListener(LISTENER);
			mc.getSoundManager().addListener(LISTENER);
			Level1Ambience.setRegions(Map.of());
		});
		ctx.waitTicks(10);
		events(ctx);
		simulated();
		forced(ctx);
		spots(ctx, world);
		loopsFade(ctx, world);
		subtitles(ctx);
		elsewhere(ctx, world);
		ctx.runOnClient(mc -> mc.options.showSubtitles().set(false));
	}

	/** sounds.json has every kind with its variants and subtitle, and the three loops. */
	private static void events(ClientGameTestContext ctx) {
		for (Kind k : Kind.values()) {
			String r = ctx.computeOnClient(mc -> {
				WeighedSoundEvents e = mc.getSoundManager().getSoundEvent(k.id);
				if (e == null) return "missing";
				return e.getWeight() + " variants, subtitle " + (e.getSubtitle() == null ? "none" : e.getSubtitle().getString());
			});
			check(r.startsWith(VARIANTS.get(k) + " variants") && !r.endsWith("none"), "event " + k.id + ": " + r);
		}
		for (Identifier id : Level1Ambience.Loop.LOOPS.values()) {
			boolean ok = ctx.computeOnClient(mc -> mc.getSoundManager().getSoundEvent(id) != null);
			check(ok, "loop event " + id);
		}
	}

	/** The scheduler over simulated hours. */
	private static void simulated() {
		int hour = 72000, hours = 200;
		for (float sanity : new float[] {1.0f, 0.05f}) {
			for (boolean dark : new boolean[] {false, true}) {
				RandomSource r = RandomSource.create(1111);
				List<Map.Entry<Integer, Kind>> ev = Level1Ambience.simulate(r, hour * hours, sanity, dark, Level1Ambience.baseWeights());
				EnumMap<Kind, Integer> count = new EnumMap<>(Kind.class);
				int overlap = 0;
				for (int i = 0; i < ev.size(); i++) {
					count.merge(ev.get(i).getValue(), 1, Integer::sum);
					if (i > 0 && ev.get(i).getKey() - ev.get(i - 1).getKey() - Level1Ambience.lengthTicks(ev.get(i - 1).getValue()) <= 0) overlap++;
				}
				double mean = ev.size() / (double) hours;
				double creepy = (count.getOrDefault(Kind.STEPS, 0) + count.getOrDefault(Kind.RACKS, 0)) / (double) ev.size();
				StringBuilder mix = new StringBuilder();
				count.forEach((k, n) -> mix.append(k.name().toLowerCase()).append(' ').append(String.format("%.1f", n / (double) hours)).append("/h "));
				String line = String.format("sanity %.2f %s: %.1f sounds/h, steps+racks %.0f%%, %s", sanity, dark ? "dark" : "lit", mean,
						creepy * 100, mix.toString().trim());
				if (sanity >= 0.5f) check(mean > 40 && mean < 70 && creepy < (dark ? 0.25 : 0.2), "simulated " + line);
				else check(mean > 85 && mean < 150 && creepy > 0.3, "simulated " + line);
				check(overlap == 0, "never two at once (" + overlap + " overlaps)");
			}
		}
		// each region's mix leans its own way: its top kind against the base mix
		Map<String, Kind> lean = Map.of("drainage", Kind.DRIP, "machine_hall", Kind.BREAKER, "cold_storage", Kind.CHAINS, "loading", Kind.SHUTTER);
		lean.forEach((region, kind) -> {
			RandomSource r = RandomSource.create(7);
			List<Map.Entry<Integer, Kind>> ev = Level1Ambience.simulate(r, 72000 * 100, 1f, false, Level1Ambience.regionWeights(region));
			RandomSource r2 = RandomSource.create(7);
			List<Map.Entry<Integer, Kind>> base = Level1Ambience.simulate(r2, 72000 * 100, 1f, false, Level1Ambience.baseWeights());
			double share = ev.stream().filter(e -> e.getValue() == kind).count() / (double) ev.size();
			double baseShare = base.stream().filter(e -> e.getValue() == kind).count() / (double) base.size();
			check(share > baseShare * 1.4, String.format("%s leans to %s: %.0f%% against %.0f%% anywhere", region, kind.name().toLowerCase(),
					share * 100, baseShare * 100));
		});
	}

	/** Each kind forced once: heard at range 64, from the right distance. */
	private static void forced(ClientGameTestContext ctx) {
		for (Kind k : Kind.values()) {
			clear();
			boolean started = ctx.computeOnClient(mc -> Level1Ambience.play(mc, k) != null);
			ctx.waitTicks(3);
			List<Heard> h = ours();
			Heard first = h.isEmpty() ? null : h.get(0);
			String where = ctx.computeOnClient(mc -> {
				Vec3 spot = Level1Ambience.lastSpot();
				if (spot == null) return "no spot";
				Vec3 eye = mc.player.getEyePosition();
				double d = Math.hypot(spot.x - eye.x, spot.z - eye.z);
				double[] range = Level1Ambience.rangeAt(Vitals.sanity(mc.player));
				double lo = k == Kind.DRIP ? Math.min(8, range[0]) : range[0];
				int x = (int) Math.floor(spot.x), z = (int) Math.floor(spot.z);
				boolean hidden = Level1Ambience.hiddenFrom(mc.level, eye, x, z), dark = Level1Ambience.darkColumn(mc.level, x, z);
				return String.format("%.1f blocks%s%s%s", d, d >= lo - 1 && d <= range[1] + 1 ? "" : " OUT OF RANGE",
						hidden ? ", out of sight" : ", in sight", dark ? ", dark" : ", lit");
			});
			check(started && first != null && first.id().equals(k.id) && first.range() == 64f && !where.contains("OUT") && !where.equals("no spot"),
					"forced " + k.name().toLowerCase() + ": " + (first == null ? "nothing heard" : first.file() + " range " + first.range()) + ", " + where);
			ctx.waitFor(mc -> !Level1Ambience.busy(mc), 400);
		}
	}

	/** Many spot picks: in range, open, mostly out of sight or dark; low sanity pulls them in. */
	private static void spots(ClientGameTestContext ctx, TestSingleplayerContext world) {
		for (float sanity : new float[] {1.0f, 0.05f}) {
			setSanity(world, sanity);
			ctx.waitTicks(5);
			String r = ctx.computeOnClient(mc -> {
				double[] range = Level1Ambience.rangeAt(sanity);
				Vec3 eye = mc.player.getEyePosition();
				int n = 0, bad = 0, unseen = 0, none = 0;
				double sum = 0;
				Kind[] kinds = {Kind.SHUTTER, Kind.PALLET, Kind.BREAKER, Kind.STEPS};
				for (int i = 0; i < 200; i++) {
					Vec3 s = Level1Ambience.spotFor(mc, kinds[i % kinds.length]);
					if (s == null) {
						none++;
						continue;
					}
					n++;
					int x = (int) Math.floor(s.x), z = (int) Math.floor(s.z);
					double d = Math.hypot(s.x - eye.x, s.z - eye.z);
					sum += d;
					if (d < range[0] - 1 || d > range[1] + 1 || !Level1Ambience.openColumn(mc.level, x, z)) bad++;
					if (Level1Ambience.hiddenFrom(mc.level, eye, x, z) || Level1Ambience.darkColumn(mc.level, x, z)) unseen++;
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

	/** A region's loop fades in while the player is in it and out (and stops) after they leave. */
	private static void loopsFade(ClientGameTestContext ctx, TestSingleplayerContext world) {
		clear();
		ctx.runOnClient(mc -> Level1Ambience.setRegions(Map.of("drainage", 1f)));
		ctx.waitTicks(60);
		Map<String, Float> on = ctx.computeOnClient(mc -> Level1Ambience.Loop.playing());
		boolean heard = loops().stream().anyMatch(h -> h.id().getPath().endsWith("drainage"));
		check(heard && on.getOrDefault("drainage", 0f) > 0.95f && on.size() == 1, "drainage's loop plays in Drainage: " + on);
		ctx.runOnClient(mc -> Level1Ambience.setRegions(Map.of("drainage", 0.3f, "machine_hall", 0.7f)));
		ctx.waitTicks(60);
		Map<String, Float> blend = ctx.computeOnClient(mc -> Level1Ambience.Loop.playing());
		check(Math.abs(blend.getOrDefault("drainage", 0f) - 0.3f) < 0.05f && Math.abs(blend.getOrDefault("machine_hall", 0f) - 0.7f) < 0.05f,
				"at a border both loops play by weight: " + blend);
		ctx.runOnClient(mc -> Level1Ambience.setRegions(Map.of()));
		ctx.waitTicks(60);
		Map<String, Float> off = ctx.computeOnClient(mc -> Level1Ambience.Loop.playing());
		check(off.isEmpty(), "out of the regions the loops fade out and stop: " + off);
		// the real thing: read off the layout, deep in a Drainage region
		var server = world.getServer();
		int[] spot = server.computeOnServer(s -> {
			Level1Layout l = Level1.layout(s.getLevel(Level1.LEVEL));
			BlockPos at = player(s).blockPosition();
			for (int r = 0; r < 1600; r += 16)
				for (int i = 0; i < Math.max(1, r / 4); i++) {
					double a = i * Math.PI * 2 / Math.max(1, r / 4);
					int x = at.getX() + (int) (Math.cos(a) * r), z = at.getZ() + (int) (Math.sin(a) * r);
					if (l.weight(Level1Layout.Region.DRAINAGE, x, z) > 0.95 && !l.solid(x, z)) return new int[] {x, l.floorY(x, z) + 1, z};
				}
			return null;
		});
		if (spot == null) {
			check(false, "a Drainage column within 1600 blocks");
			return;
		}
		ctx.runOnClient(mc -> Level1Ambience.setRegions(null));
		server.runCommand("execute in backrooms:level_1 run tp @p " + spot[0] + " " + spot[1] + " " + spot[2]);
		ctx.waitTicks(20);
		world.getConnection().waitForChunksRender();
		ctx.waitTicks(80);
		Map<String, Float> real = ctx.computeOnClient(mc -> Level1Ambience.Loop.playing());
		Map<String, Float> where = ctx.computeOnClient(mc -> Level1Ambience.regions());
		check(where.getOrDefault("drainage", 0f) > 0.9f && real.getOrDefault("drainage", 0f) > 0.9f,
				"at " + spot[0] + ", " + spot[2] + " the layout says " + where + " and the loop plays: " + real);
		Qa.shot(ctx, "level1ambience-drainage");
	}

	private static void subtitles(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> Level1Ambience.play(mc, Kind.FORKLIFT));
		ctx.waitTicks(20);
		Qa.shot(ctx, "level1ambience-subtitles");
		ctx.waitFor(mc -> !Level1Ambience.busy(mc), 400);
	}

	/** Outside Level 1 the scheduler stays quiet even when due, and no loop plays. */
	private static void elsewhere(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runCommand("execute in minecraft:overworld run tp @p 0 120 0");
		ctx.waitTicks(20);
		clear();
		ctx.runOnClient(mc -> {
			Level1Ambience.setRegions(Map.of("drainage", 1f));
			Level1Ambience.dueNow();
		});
		ctx.waitTicks(40);
		check(ours().isEmpty() && loops().isEmpty(), "nothing plays in the overworld (heard " + ours().size() + " + " + loops().size() + " loops)");
		ctx.runOnClient(mc -> Level1Ambience.setRegions(null));
	}
}
