package com.yeyito.backrooms.effect;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/** One mob effect per moodle (backrooms:bleeding ...). No behaviour yet: they only show; amplifier = moodle level. */
public final class BackroomsEffects {
	private static final Map<Moodle, Holder<MobEffect>> EFFECTS = new EnumMap<>(Moodle.class);

	private BackroomsEffects() {}

	public static final class MoodleEffect extends MobEffect {
		public final Moodle moodle;

		MoodleEffect(Moodle moodle) {
			super(moodle.good ? MobEffectCategory.BENEFICIAL : MobEffectCategory.HARMFUL, moodle.color);
			this.moodle = moodle;
		}
	}

	public static void init() {
		for (Moodle m : Moodle.values()) {
			EFFECTS.put(m, Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT,
					Identifier.fromNamespaceAndPath("backrooms", m.id), new MoodleEffect(m)));
		}
	}

	public static Holder<MobEffect> of(Moodle m) {
		return EFFECTS.get(m);
	}
}
