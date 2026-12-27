package com.yeyito.backrooms.gametest;

import com.yeyito.backrooms.client.sound.Level0Ambience;
import com.yeyito.backrooms.client.sound.Level0Ambience.Kind;
import com.yeyito.backrooms.player.Vitals;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * BACKROOMS_QA=ambience: Level 0's distant sounds. Every kind resolves to its files; each one forced once is heard by
 * the sound manager (at a range of 48, from an open floor column the right distance off); spot picking over many
 * tries stays in range, on open floor and mostly behind walls; low sanity pulls the spots in; nothing new starts
 * while one plays and the scheduler fires once it ends; nothing plays outside Level 0. The scheduler's timing is
 * checked over simulated hours at full and low sanity. Logged as "[ambience-qa] ok/FAIL ...".
 */
final class AmbienceQa {
	private AmbienceQa() {}

	private static final List<String> FAILS = new ArrayList<>();
	private static final Map<Kind, Integer> VARIANTS = Map.of(Kind.FOOTSTEPS, 5, Kind.DOOR, 4, Kind.LIGHT, 4, Kind.KNOCK, 4,
			Kind.DRIP, 6, Kind.CREAK, 3, Kind.RUMBLE, 3);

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
		System.out.println("[ambience-qa] " + (ok ? "ok   " : "FAIL ") + what);
		if (!ok) FAILS.add(what);
	}

	private static List<Heard> ours() {
		synchronized (HEARD) {
			return HEARD.stream().filter(h -> h.id().getPath().startsWith("ambient.level_0.") && !h.id().getPath().endsWith("hum")).toList();
		}
	}

	private static void clear() {
		synchronized (HEARD) {
			HEARD.clear();
		}
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runCommand("gamemode survival @a");
		FAILS.clear();
		boolean subtitles = ctx.computeOnClient(mc -> mc.options.showSubtitles().get());
		ctx.runOnClient(mc -> {
			mc.options.showSubtitles().set(true);
			mc.getSoundManager().addListener(LISTENER);
		});
		try {
			ctx.waitTicks(10);
			events(ctx);
			simulated();
			forced(ctx, world);
			spots(ctx, world);
			oneAtATime(ctx);
			subtitles(ctx);
			elsewhere(ctx, world);
		} finally {
			ctx.runOnClient(mc -> {
				mc.getSoundManager().removeListener(LISTENER);
				mc.options.showSubtitles().set(subtitles);
			});
			clear();
		}
		System.out.println("[ambience-qa] " + (FAILS.isEmpty() ? "PASS all" : "FAIL " + FAILS.size() + ": " + FAILS));
		if (!FAILS.isEmpty()) throw new AssertionError("ambience: " + FAILS);
	}

	/** sounds.json has every kind, with its variants and subtitle. */
	private static void events(ClientGameTestContext ctx) {
		for (Kind k : Kind.values()) {
			String r = ctx.computeOnClient(mc -> {
				WeighedSoundEvents e = mc.getSoundManager().getSoundEvent(k.id);
				if (e == null) return "missing";
				return e.getWeight() + " variants, subtitle " + (e.getSubtitle() == null ? "none" : e.getSubtitle().getString());
			});
			check(r.startsWith(VARIANTS.get(k) + " variants") && !r.endsWith("none"), "event " + k.id + ": " + r);
		}
	}

	/** The scheduler over simulated hours: about one a minute, footsteps rare, never overlapping, faster when broken. */
	private static void simulated() {
		int hour = 72000, hours = 200;
		for (float sanity : new float[] {1.0f, 0.3f, 0.05f}) {
			RandomSource r = RandomSource.create(4242);
			List<Map.Entry<Integer, Kind>> ev = Level0Ambience.simulate(r, hour * hours, sanity, Level0Ambience.baseWeights());
			int[] perHour = new int[hours];
			EnumMap<Kind, Integer> count = new EnumMap<>(Kind.class);
			int overlap = 0, minGap = Integer.MAX_VALUE;
			for (int i = 0; i < ev.size(); i++) {
				perHour[ev.get(i).getKey() / hour]++;
				count.merge(ev.get(i).getValue(), 1, Integer::sum);
				if (i > 0) {
					int gap = ev.get(i).getKey() - ev.get(i - 1).getKey() - Level0Ambience.lengthTicks(ev.get(i - 1).getValue());
					minGap = Math.min(minGap, gap);
					if (gap <= 0) overlap++;
				}
			}
			double mean = ev.size() / (double) hours;
			int lo = Integer.MAX_VALUE, hi = 0;
			for (int n : perHour) {
				lo = Math.min(lo, n);
				hi = Math.max(hi, n);
			}
			StringBuilder mix = new StringBuilder();
			count.forEach((k, n) -> mix.append(k.name().toLowerCase()).append(' ').append(String.format("%.1f", n / (double) hours)).append("/h "));
			String line = String.format("sanity %.2f: %.1f sounds/h (hours ranged %d-%d), first hour %d, shortest silence %.1f s, %s",
					sanity, mean, lo, hi, perHour[0], minGap / 20.0, mix.toString().trim());
			double footShare = count.getOrDefault(Kind.FOOTSTEPS, 0) / (double) ev.size();
			if (sanity >= 0.5f) {
				check(mean > 45 && mean < 70 && lo >= 30 && hi <= 85, "simulated " + line);
				check(footShare > 0.04 && footShare < 0.14, String.format("footsteps are the rare ones (%.1f%%)", footShare * 100));
				check(minGap >= 25 * 20, "silence between sounds is at least 25 s at full sanity");
			} else if (sanity <= 0.1f) {
				check(mean > 95 && mean < 150, "simulated " + line);
				check(footShare > 0.15, String.format("footsteps likelier at low sanity (%.1f%%)", footShare * 100));
			} else {
				check(mean > 60 && mean < 100, "simulated " + line);
			}
			check(overlap == 0, "never two at once in the simulation (" + overlap + " overlaps)");
		}
	}

	/** Each kind forced once: heard, from an open column at the right distance, at range 48. */
	private static void forced(ClientGameTestContext ctx, TestSingleplayerContext world) {
		for (Kind k : Kind.values()) {
			clear();
			boolean started = ctx.computeOnClient(mc -> Level0Ambience.play(mc, k) != null);
			ctx.waitTicks(3);
			List<Heard> h = ours();
			Heard first = h.isEmpty() ? null : h.get(0);
			String where = ctx.computeOnClient(mc -> {
				Vec3 spot = Level0Ambience.lastSpot();
				if (spot == null) return "no spot";
				Vec3 eye = mc.player.getEyePosition();
				double d = Math.hypot(spot.x - eye.x, spot.z - eye.z);
				double[] range = Level0Ambience.rangeAt(Vitals.sanity(mc.player));
				boolean open = Level0Ambience.openColumn(mc.level, (int) Math.floor(spot.x), (int) Math.floor(spot.z));
				boolean hidden = Level0Ambience.hiddenFrom(mc.level, eye, (int) Math.floor(spot.x), (int) Math.floor(spot.z));
				boolean inRange = d >= Math.min(k == Kind.DRIP ? 6 : range[0], range[0]) - 1 && d <= range[1] + 1;
				return String.format("%.1f blocks%s%s%s", d, inRange ? "" : " OUT OF RANGE", open ? "" : " NOT OPEN", hidden ? ", behind a wall" : ", in sight");
			});
			check(started && first != null && first.id().equals(k.id) && first.range() == 48f && !where.contains("OUT") && !where.contains("NOT"),
					"forced " + k.name().toLowerCase() + ": " + (first == null ? "nothing heard" : first.file() + " range " + first.range()) + ", " + where);
			ctx.waitFor(mc -> !Level0Ambience.busy(mc), 400);
		}
	}

	/** Many spot picks without playing: in range, open, mostly behind walls; low sanity pulls them in. */
	private static void spots(ClientGameTestContext ctx, TestSingleplayerContext world) {
		for (float sanity : new float[] {1.0f, 0.05f}) {
			setSanity(world, sanity);
			ctx.waitTicks(5);
			String r = ctx.computeOnClient(mc -> {
				double[] range = Level0Ambience.rangeAt(sanity);
				Vec3 eye = mc.player.getEyePosition();
				int n = 0, bad = 0, hidden = 0, none = 0;
				double sum = 0;
				for (int i = 0; i < 300; i++) {
					Vec3 s = Level0Ambience.spotFor(mc, Kind.values()[i % Kind.values().length]);
					if (s == null) {
						none++;
						continue;
					}
					n++;
					int x = (int) Math.floor(s.x), z = (int) Math.floor(s.z);
					double d = Math.hypot(s.x - eye.x, s.z - eye.z);
					sum += d;
					boolean drip = i % Kind.values().length == Kind.DRIP.ordinal();
					if (d < (drip ? Math.min(6, range[0]) : range[0]) - 1 || d > range[1] + 1 || !Level0Ambience.openColumn(mc.level, x, z)) bad++;
					if (Level0Ambience.hiddenFrom(mc.level, eye, x, z)) hidden++;
				}
				return String.format("%d spots, %d bad, %d none, %.0f%% behind walls, mean %.1f blocks (range %.0f-%.0f)",
						n, bad, none, 100.0 * hidden / Math.max(1, n), sum / Math.max(1, n), range[0], range[1]);
			});
			check(r.contains(" 0 bad, 0 none") && pct(r) >= 80, String.format("spots at sanity %.2f: %s", sanity, r));
		}
		setSanity(world, 1.0f);
		ctx.waitTicks(5);
	}

	private static int pct(String r) {
		int i = r.indexOf("% behind");
		return Integer.parseInt(r.substring(r.lastIndexOf(' ', i) + 1, i));
	}

	private static void setSanity(TestSingleplayerContext world, float s) {
		world.getServer().runOnServer(server -> {
			ServerPlayer p = server.getPlayerList().getPlayers().get(0);
			p.setAttached(Vitals.SANITY, s);
		});
	}

	/** While one plays nothing else starts, even when due; when it ends the scheduler plays the next by itself. */
	private static void oneAtATime(ClientGameTestContext ctx) {
		clear();
		var rumble = ctx.computeOnClient(mc -> Level0Ambience.play(mc, Kind.RUMBLE));
		ctx.waitFor(mc -> rumble != null && mc.getSoundManager().isActive(rumble) && !ours().isEmpty(), 60);
		ctx.runOnClient(mc -> Level0Ambience.dueNow());
		// Audio uses real time. On a slow renderer even 60 ticks can outlast the entire rumble.
		int[] during = {0};
		ctx.waitFor(mc -> {
			if (!mc.getSoundManager().isActive(rumble)) return true;
			during[0] = ours().size();
			return during[0] > 1;
		}, 400);
		check(during[0] == 1, "nothing else starts while the rumble plays (heard " + during[0] + ")");
		ctx.waitFor(mc -> ours().size() >= 2, 400);
		List<Heard> after = ours();
		check(after.size() == 2, "the due sound plays once the rumble ends: "
				+ (after.size() > 1 ? after.get(1).id().getPath() + " -> " + after.get(1).file() : "nothing"));
		ctx.waitFor(mc -> !Level0Ambience.busy(mc), 400);
	}

	/** Subtitles on, two sounds: the screenshot shows them with their direction. */
	private static void subtitles(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> Level0Ambience.play(mc, Kind.DOOR));
		ctx.waitTicks(8);
		ctx.runOnClient(mc -> Level0Ambience.play(mc, Kind.KNOCK));
		ctx.waitTicks(10);
		Qa.shot(ctx, "ambience-subtitles");
		ctx.waitFor(mc -> !Level0Ambience.busy(mc), 400);
	}

	/** Outside Level 0 the scheduler stays quiet even when due. */
	private static void elsewhere(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runCommand("execute in minecraft:overworld run tp @p 0 120 0");
		ctx.waitTicks(20);
		clear();
		ctx.runOnClient(mc -> Level0Ambience.dueNow());
		ctx.waitTicks(40);
		check(ours().isEmpty(), "nothing plays in the overworld (heard " + ours().size() + ")");
	}

	static Minecraft mc() {
		return Minecraft.getInstance();
	}
}
