package com.yeyito.backrooms.client.inventory;

import com.yeyito.backrooms.inventory.StationLayout;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundRenameItemPacket;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerListener;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Anvil: the name field over the two inputs (a plus between them), the arrow, the result, and the level cost under
 * it (red when too expensive or unaffordable). Typing goes to the name field, so inventory keys don't fire.
 */
final class AnvilPanel extends StationPanel implements ContainerListener {
	private static final int FX = 59, FY = 20, FW = 110, FH = 14;
	private final AnvilMenu anvil;
	private @Nullable EditBox name;
	private boolean visible = true;

	AnvilPanel(PaperDollScreen screen, AbstractContainerMenu menu) {
		super(screen, menu, StationLayout.Kind.ANVIL);
		this.anvil = (AnvilMenu) menu;
	}

	@Override
	void init(int left, int top) {
		boolean first = name == null;
		String old = first ? "" : name.getValue();
		name = new EditBox(mc.font, left + x(FX + 4), top + y(FY + 3), FW - 8, 10, Component.translatable("container.repair"));
		name.setCanLoseFocus(false);
		name.setTextColor(DollPalette.REGULAR.value());
		name.setTextColorUneditable(DollPalette.REGULAR.tanDark());
		name.setInvertHighlightedTextColor(false);
		name.setBordered(false);
		name.setMaxLength(50);
		name.setValue(old);
		name.setResponder(this::rename);
		name.setEditable(anvil.getSlot(0).hasItem());
		name.visible = visible;
		screen.addStationWidget(name);
		screen.setFocused(name);
		if (first) menu.addSlotListener(this);
	}

	private void rename(String value) {
		Slot slot = anvil.getSlot(0);
		if (!slot.hasItem()) return;
		String newName = value;
		if (!slot.getItem().has(DataComponents.CUSTOM_NAME) && newName.equals(slot.getItem().getHoverName().getString())) newName = "";
		if (anvil.setItemName(newName)) mc.player.connection.send(new ServerboundRenameItemPacket(newName));
	}

	@Override
	public void slotChanged(AbstractContainerMenu container, int slotIndex, ItemStack stack) {
		if (slotIndex == 0 && name != null) {
			name.setValue(stack.isEmpty() ? "" : stack.getHoverName().getString());
			name.setEditable(!stack.isEmpty());
			screen.setFocused(name);
		}
	}

	@Override
	public void dataChanged(AbstractContainerMenu container, int id, int value) {}

	@Override
	void removed() {
		menu.removeSlotListener(this);
	}

	@Override
	void shown(boolean v) {
		visible = v;
		if (name != null) name.visible = v;
	}

	@Override
	void tick() {
		mc.player.experienceDisplayStartTick = mc.player.tickCount;
	}

	/** Tests: the name field. */
	EditBox nameField() {
		return name;
	}

	@Override
	void draw(GuiGraphicsExtractor g, Font font, DollPalette p, int mx, int my, float a) {
		boolean editable = anvil.getSlot(0).hasItem();
		g.fill(x(FX), y(FY), x(FX + FW), y(FY + FH), 0xFF030303);
		Draw.ring(g, x(FX), y(FY), FW, FH, editable ? p.goldDark() : p.edge());
		// plus between the inputs
		int px = x(57), py = y(55);
		g.fill(px - 3, py, px + 4, py + 1, p.tanDark());
		g.fill(px, py - 3, px + 1, py + 4, p.tanDark());
		boolean in = anvil.getSlot(0).hasItem() || anvil.getSlot(1).hasItem(), out = anvil.getSlot(2).hasItem();
		arrow(g, p, x(100), y(47), out ? 1 : 0, p.gold());
		if (in && !out) cross(g, x(111), y(55));
		resultSlot(g, p, x(134), y(47));
		int cost = anvil.getCost();
		if (cost > 0) {
			Component line = null;
			int col = p.gold();
			if (cost >= 40 && !mc.player.hasInfiniteMaterials()) {
				line = Component.translatable("container.repair.expensive");
				col = 0xFFE05A48;
			} else if (out) {
				line = Component.translatable("container.repair.cost", cost);
				if (!anvil.getSlot(2).mayPickup(mc.player)) col = 0xFFE05A48;
			}
			if (line != null) g.text(font, line, x(169) - font.width(line), y(71), col, true);
		}
	}

	@Override
	boolean keyPressed(KeyEvent event) {
		if (name == null || event.isEscape()) return false;
		return name.keyPressed(event) || name.canConsumeInput();
	}

	@Override
	boolean charTyped(CharacterEvent event) {
		return name != null && name.charTyped(event);
	}
}
