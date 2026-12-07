package com.yeyito.backrooms.entity;

import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/** Wallpaper that stood up: a 2.7-block stalker that moves only while no one is looking (design/creatures/tenant/). */
public class Tenant extends Monster {
	public final AnimationState idleAnimationState = new AnimationState();
	public final AnimationState turnHeadAnimationState = new AnimationState();
	public final AnimationState turnHeadLeftAnimationState = new AnimationState();

	public Tenant(EntityType<? extends Tenant> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 40.0)
				.add(Attributes.MOVEMENT_SPEED, 0.3)
				.add(Attributes.ATTACK_DAMAGE, 6.0)
				.add(Attributes.FOLLOW_RANGE, 40.0)
				.add(Attributes.STEP_HEIGHT, 1.0625);
	}

	/** Adds this creature's natural-spawn rule to {@link Level0Spawner} (none yet). */
	static void registerSpawns() {}
}
