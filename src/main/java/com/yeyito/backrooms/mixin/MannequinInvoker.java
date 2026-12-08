package com.yeyito.backrooms.mixin;

import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.component.ResolvableProfile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Mannequin setters vanilla keeps private: bodies are mannequins wearing the dead player's skin (health/Corpses). */
@Mixin(Mannequin.class)
public interface MannequinInvoker {
	@Invoker("setProfile")
	void backrooms$setProfile(ResolvableProfile profile);

	@Invoker("setImmovable")
	void backrooms$setImmovable(boolean immovable);

	@Invoker("setHideDescription")
	void backrooms$setHideDescription(boolean hide);
}
