package com.yeyito.backrooms.health;

import com.yeyito.backrooms.Backrooms;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** The body's sounds (tools/bodysounds/gen.py, made from scratch): wounds, a ringing head, a heart, a stomach, the cold, a
 *  dressing unrolling and pulled snug. */
public final class BodySounds {
	public static final SoundEvent CRACK = of("crack"), POP = of("pop"), RING = of("ring"), HEARTBEAT = of("heartbeat"),
			GASP = of("gasp"), RETCH = of("retch"), GROWL = of("growl"), CHATTER = of("chatter"), DRIP = of("drip"),
			FLESH = of("flesh"), UNROLL = of("unroll"), SNUG = of("snug");

	private BodySounds() {}

	private static SoundEvent of(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "player.body." + name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	static void init() {}
}
