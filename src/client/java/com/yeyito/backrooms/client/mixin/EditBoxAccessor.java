package com.yeyito.backrooms.client.mixin;

import net.minecraft.client.gui.components.EditBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The other end of an edit box's selection, for the text rows that draw their own selection. */
@Mixin(EditBox.class)
public interface EditBoxAccessor {
	@Accessor("highlightPos")
	int backrooms$highlightPos();

	@Accessor("hint")
	net.minecraft.network.chat.@org.jspecify.annotations.Nullable Component backrooms$hint();
}
