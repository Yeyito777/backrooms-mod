package com.yeyito.backrooms.gametest;

import java.lang.reflect.Field;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;

/** Helpers for the screenshot walkthrough. */
final class Qa {
	private Qa() {}

	/** 1920x1080 at GUI scale 3, like the design mockups (640x360 GUI). */
	private static @org.jspecify.annotations.Nullable String mode;

	/** The QA mode running now (BackroomsQa sets it), or null in a run of everything. */
	static @org.jspecify.annotations.Nullable String mode() {
		return mode;
	}

	static void mode(@org.jspecify.annotations.Nullable String m) {
		mode = m;
	}

	/**
	 * Once at the start of a run: render and simulation distance 6. Level 0's fog ends at 72 blocks, so nothing past
	 * 96 shows, and the test machine generates and meshes far fewer chunks (several clients share it).
	 */
	static void lightSettings(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> {
			mc.options.renderDistance().set(6);
			mc.options.simulationDistance().set(6);
		});
	}

	static void mockupWindow(ClientGameTestContext ctx) {
		ctx.getInput().resizeWindow(1920, 1080);
		ctx.runOnClient(mc -> {
			mc.options.guiScale().set(3);
			mc.resizeGui();
		});
		ctx.waitTicks(2);
	}

	static int field(Object o, String name) {
		try {
			Class<?> c = o.getClass();
			while (c != null) {
				try {
					Field f = c.getDeclaredField(name);
					f.setAccessible(true);
					return f.getInt(o);
				} catch (NoSuchFieldException e) {
					c = c.getSuperclass();
				}
			}
			throw new IllegalStateException("no field " + name);
		} catch (IllegalAccessException e) {
			throw new RuntimeException(e);
		}
	}

	/** Moves the cursor onto the centre of menu slot index. */
	static void hoverMenuSlot(ClientGameTestContext ctx, int index) {
		double[] pos = ctx.computeOnClient(mc -> {
			AbstractContainerScreen<?> s = (AbstractContainerScreen<?>) mc.gui.screen();
			Slot slot = s.getMenu().slots.get(index);
			double scale = mc.getWindow().getGuiScale();
			return new double[] {(field(s, "leftPos") + slot.x + 8) * scale, (field(s, "topPos") + slot.y + 8) * scale};
		});
		ctx.getInput().setCursorPos(pos[0], pos[1]);
		ctx.waitTicks(2);
	}

	/** Moves the cursor onto the centre of the container slot holding inventory index invIndex. */
	static void hoverInventorySlot(ClientGameTestContext ctx, int invIndex) {
		double[] pos = ctx.computeOnClient(mc -> {
			AbstractContainerScreen<?> s = (AbstractContainerScreen<?>) mc.gui.screen();
			for (Slot slot : s.getMenu().slots) {
				if (slot.container == mc.player.getInventory() && slot.getContainerSlot() == invIndex) {
					double scale = mc.getWindow().getGuiScale();
					return new double[] {(field(s, "leftPos") + slot.x + 8) * scale, (field(s, "topPos") + slot.y + 8) * scale};
				}
			}
			throw new IllegalStateException("slot " + invIndex + " not on screen");
		});
		ctx.getInput().setCursorPos(pos[0], pos[1]);
		ctx.waitTicks(2);
	}

	static void shot(ClientGameTestContext ctx, String name) {
		ctx.waitTicks(2);
		ctx.takeScreenshot(name);
	}

	static Minecraft mc() { return Minecraft.getInstance(); }
}
