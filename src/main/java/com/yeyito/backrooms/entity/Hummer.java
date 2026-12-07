package com.yeyito.backrooms.entity;

import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ambient.AmbientCreature;
import net.minecraft.world.level.Level;

/** A harmless moth that rests on and circles the fluorescent lights (design/creatures/hummer/). */
public class Hummer extends AmbientCreature {
	public final AnimationState flyAnimationState = new AnimationState();
	public final AnimationState hoverAnimationState = new AnimationState();
	public final AnimationState restAnimationState = new AnimationState();

	public Hummer(EntityType<? extends Hummer> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 2.0).add(Attributes.FLYING_SPEED, 0.4);
	}

	/** Adds this creature's natural-spawn rule to {@link Level0Spawner} (none yet). */
	static void registerSpawns() {}
}
