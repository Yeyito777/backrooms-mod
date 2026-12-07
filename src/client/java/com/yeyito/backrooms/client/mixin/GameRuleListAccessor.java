package com.yeyito.backrooms.client.mixin;

import net.minecraft.client.gui.screens.worldselection.AbstractGameRulesScreen;
import net.minecraft.world.level.gamerules.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Which rules the game rules screen lists (in a world, the ones the server sent). */
@Mixin(AbstractGameRulesScreen.RuleList.class)
public interface GameRuleListAccessor {
	@Accessor("gameRules")
	GameRules backrooms$rules();
}
