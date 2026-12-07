package com.yeyito.backrooms.entity;

import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/** Long pale arms hanging through a missing ceiling tile; it never walks (design/creatures/dangler/). */
public class Dangler extends Monster {
	public final AnimationState idleAnimationState = new AnimationState();
	public final AnimationState reachAnimationState = new AnimationState();
	public final AnimationState retractGrabAnimationState = new AnimationState();
	public final AnimationState retractAnimationState = new AnimationState();
	public final AnimationState lowerAnimationState = new AnimationState();

	public Dangler(EntityType<? extends Dangler> type, Level level) {
		super(type, level);
		this.setNoGravity(true);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 30.0)
				.add(Attributes.MOVEMENT_SPEED, 0.0)
				.add(Attributes.ATTACK_DAMAGE, 7.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.add(Attributes.FOLLOW_RANGE, 16.0);
	}

	/** Adds this creature's natural-spawn rule to {@link Level0Spawner} (none yet). */
	static void registerSpawns() {}
}
