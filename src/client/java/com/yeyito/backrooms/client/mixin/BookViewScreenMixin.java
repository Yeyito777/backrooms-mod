package com.yeyito.backrooms.client.mixin;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Reading a book: the mouse wheel turns its pages too. */
@Mixin(BookViewScreen.class)
public abstract class BookViewScreenMixin extends Screen {
	@Shadow protected abstract void pageBack();

	@Shadow protected abstract void pageForward();

	protected BookViewScreenMixin(Component title) {
		super(title);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		if (scrollY > 0) pageBack();
		else if (scrollY < 0) pageForward();
		return scrollY != 0;
	}
}
