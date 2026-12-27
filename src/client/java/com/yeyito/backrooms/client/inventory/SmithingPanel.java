package com.yeyito.backrooms.client.inventory;

import com.yeyito.backrooms.inventory.StationLayout;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.CyclingSlotBackground;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.ArmorStandRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerListener;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SmithingTemplateItem;
import net.minecraft.world.item.equipment.Equippable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Smithing table: template, base and addition with vanilla's cycling hints in the empty slots, the arrow (a red X
 * when the recipe fails), the result, and the armor stand wearing it in a dark well.
 */
final class SmithingPanel extends StationPanel implements ContainerListener {
	private static final List<Identifier> TEMPLATES = List.of(Identifier.withDefaultNamespace("container/slot/smithing_template_armor_trim"),
			Identifier.withDefaultNamespace("container/slot/smithing_template_netherite_upgrade"));
	private static final Quaternionf ANGLE = new Quaternionf().rotationXYZ(0.43633232f, 0.0f, (float) Math.PI);
	private final SmithingMenu smithing;
	private final CyclingSlotBackground templateIcon = new CyclingSlotBackground(0), baseIcon = new CyclingSlotBackground(1),
			additionalIcon = new CyclingSlotBackground(2);
	private final ArmorStandRenderState stand = new ArmorStandRenderState();
	private boolean listening;

	SmithingPanel(PaperDollScreen screen, AbstractContainerMenu menu) {
		super(screen, menu, StationLayout.Kind.SMITHING);
		this.smithing = (SmithingMenu) menu;
		stand.entityType = EntityTypes.ARMOR_STAND;
		stand.showBasePlate = false;
		stand.showArms = true;
		stand.xRot = 25.0f;
		stand.bodyRot = 210.0f;
	}

	@Override
	void init(int left, int top) {
		updateStand(smithing.getSlot(3).getItem());
		if (!listening) {
			listening = true;
			menu.addSlotListener(this);
		}
	}

	@Override
	void removed() {
		menu.removeSlotListener(this);
	}

	@Override
	public void slotChanged(AbstractContainerMenu container, int slotIndex, ItemStack stack) {
		if (slotIndex == 3) updateStand(stack);
	}

	@Override
	public void dataChanged(AbstractContainerMenu container, int id, int value) {}

	private Optional<SmithingTemplateItem> template() {
		ItemStack t = smithing.getSlot(0).getItem();
		return !t.isEmpty() && t.getItem() instanceof SmithingTemplateItem item ? Optional.of(item) : Optional.empty();
	}

	@Override
	void tick() {
		Optional<SmithingTemplateItem> t = template();
		templateIcon.tick(TEMPLATES);
		baseIcon.tick(t.map(SmithingTemplateItem::getBaseSlotEmptyIcons).orElse(List.of()));
		additionalIcon.tick(t.map(SmithingTemplateItem::getAdditionalSlotEmptyIcons).orElse(List.of()));
	}

	@Override
	void draw(GuiGraphicsExtractor g, Font font, DollPalette p, int mx, int my, float a) {
		templateIcon.extractRenderState(menu, g, a, 0, 0);
		baseIcon.extractRenderState(menu, g, a, 0, 0);
		additionalIcon.extractRenderState(menu, g, a, 0, 0);
		arrow(g, p, x(68), y(48), smithing.getSlot(3).hasItem() ? 1 : 0, p.gold());
		if (smithing.hasRecipeError()) cross(g, x(79), y(56));
		resultSlot(g, p, x(98), y(48));
		well(g, p, x(121), y(18), 42, 64);
	}

	@Override
	void drawAbsolute(GuiGraphicsExtractor g, int left, int top, int mouseX, int mouseY, float a) {
		int x0 = left + x(122), y0 = top + y(20);
		Draw.entity(g, stand, 25.0f, new Vector3f(0, 1, 0), ANGLE, null, x0, y0, x0 + 40, y0 + 60);
	}

	@Override
	void tooltips(GuiGraphicsExtractor g, Font font, int mx, int my, int sx, int sy) {
		Optional<Component> tip = Optional.empty();
		if (smithing.hasRecipeError() && in(mx, my, x(68), y(46), 24, 20)) tip = Optional.of(Component.translatable("container.upgrade.error_tooltip"));
		Slot hovered = screen.hoveredSlot();
		if (hovered != null && !hovered.hasItem()) {
			ItemStack t = smithing.getSlot(0).getItem();
			if (t.isEmpty()) {
				if (hovered.index == 0) tip = Optional.of(Component.translatable("container.upgrade.missing_template_tooltip"));
			} else if (t.getItem() instanceof SmithingTemplateItem item) {
				if (hovered.index == 1) tip = Optional.of(item.getBaseSlotDescription());
				else if (hovered.index == 2) tip = Optional.of(item.getAdditionSlotDescription());
			}
		}
		tip.ifPresent(c -> g.setTooltipForNextFrame(font, font.split(c, 115), sx, sy));
	}

	private void updateStand(ItemStack stack) {
		stand.leftHandItemStack = ItemStack.EMPTY;
		stand.leftHandItemState.clear();
		stand.headEquipment = ItemStack.EMPTY;
		stand.headItem.clear();
		stand.chestEquipment = ItemStack.EMPTY;
		stand.legsEquipment = ItemStack.EMPTY;
		stand.feetEquipment = ItemStack.EMPTY;
		if (stack.isEmpty()) return;
		Equippable eq = stack.get(DataComponents.EQUIPPABLE);
		EquipmentSlot slot = eq != null ? eq.slot() : null;
		ItemModelResolver models = mc.getItemModelResolver();
		if (slot == EquipmentSlot.HEAD) {
			if (HumanoidArmorLayer.shouldRender(stack, EquipmentSlot.HEAD)) stand.headEquipment = stack.copy();
			else models.updateForTopItem(stand.headItem, stack, ItemDisplayContext.HEAD, mc.level, null, 0);
		} else if (slot == EquipmentSlot.CHEST) {
			stand.chestEquipment = stack.copy();
		} else if (slot == EquipmentSlot.LEGS) {
			stand.legsEquipment = stack.copy();
		} else if (slot == EquipmentSlot.FEET) {
			stand.feetEquipment = stack.copy();
		} else {
			stand.leftHandItemStack = stack.copy();
			models.updateForTopItem(stand.leftHandItemState, stack, ItemDisplayContext.THIRD_PERSON_LEFT_HAND, mc.level, null, 0);
		}
	}
}
