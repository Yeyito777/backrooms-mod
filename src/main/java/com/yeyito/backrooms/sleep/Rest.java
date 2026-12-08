package com.yeyito.backrooms.sleep;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Fatigue and sleep, saved with the player and synced to them (design/health/SLEEP.md). */
public final class Rest {
	/** 0 rested - 1 exhausted (you drop where you stand). */
	public float fatigue;
	public boolean asleep;
	/** This sleep: ticks slept, ticks it will last (1000 = one hour). */
	public int slept, goal;
	/** This sleep's quality, 0-1 (a running mean while asleep). */
	public float quality;
	/** Fell asleep where they stood from exhaustion. */
	public boolean forced;
	/** Counts wakings, so the client sees each one; whether the last was a jolt. */
	public int wakes;
	public boolean jolted;

	public float hours() {
		return slept / (float) Sleep.HOUR;
	}

	public int goalHours() {
		return Math.round(goal / (float) Sleep.HOUR);
	}

	public Rest copy() {
		return fromList(toList());
	}

	public List<Float> toList() {
		List<Float> l = new ArrayList<>(8);
		l.add(fatigue); l.add(asleep ? 1f : 0f); l.add((float) slept); l.add((float) goal); l.add(quality);
		l.add(forced ? 1f : 0f); l.add((float) wakes); l.add(jolted ? 1f : 0f);
		return l;
	}

	public static Rest fromList(List<Float> l) {
		Rest r = new Rest();
		if (l.size() < 8) return r;
		r.fatigue = l.get(0); r.asleep = l.get(1) != 0; r.slept = Math.round(l.get(2)); r.goal = Math.round(l.get(3));
		r.quality = l.get(4); r.forced = l.get(5) != 0; r.wakes = Math.round(l.get(6)); r.jolted = l.get(7) != 0;
		return r;
	}

	public static final Codec<Rest> CODEC = Codec.FLOAT.listOf().xmap(Rest::fromList, Rest::toList);
	public static final StreamCodec<ByteBuf, Rest> STREAM = ByteBufCodecs.FLOAT.apply(ByteBufCodecs.list()).map(Rest::fromList, Rest::toList);
}
