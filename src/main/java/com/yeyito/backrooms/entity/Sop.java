package com.yeyito.backrooms.entity;

import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/** A soaked patch of carpet that gets up on six pale legs (design/creatures/sop/). */
public class Sop extends Monster {
	public final AnimationState dormantAnimationState = new AnimationState();
	public final AnimationState riseAnimationState = new AnimationState();
	public final AnimationState crawlAnimationState = new AnimationState();
	public final AnimationState flattenAnimationState = new AnimationState();

	public Sop(EntityType<? extends Sop> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 20.0)
				.add(Attributes.MOVEMENT_SPEED, 0.28)
				.add(Attributes.ATTACK_DAMAGE, 4.0)
				.add(Attributes.FOLLOW_RANGE, 24.0);
	}

	/** Adds this creature's natural-spawn rule to {@link Level0Spawner} (none yet). */
	static void registerSpawns() {}
}
