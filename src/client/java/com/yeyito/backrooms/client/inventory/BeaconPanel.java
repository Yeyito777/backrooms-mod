package com.yeyito.backrooms.client.inventory;

import com.yeyito.backrooms.inventory.StationLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundSetBeaconPacket;
import net.minecraft.util.Util;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.BeaconMenu;
import net.minecraft.world.inventory.ContainerListener;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import org.jspecify.annotations.Nullable;

/**
 * Beacon: the three primary tiers on the left (one row per pyramid level, unlit until the pyramid reaches it), the
 * secondary power on the right (regeneration, or the chosen primary at II), then the payment slot with the accepted
 * items cycling faintly in it, Done and Cancel.
 */
final class BeaconPanel extends StationPanel implements ContainerListener {
	private static final int B = 22, PCX = 24, SCX = 104, DIV = 64, DX = 64, CX = 108, BY = 88, BW = 40, BH = 14;
	private static final ItemStack[] PAYMENT = {new ItemStack(Items.NETHERITE_INGOT), new ItemStack(Items.EMERALD), new ItemStack(Items.DIAMOND),
			new ItemStack(Items.GOLD_INGOT), new ItemStack(Items.IRON_INGOT)};

	private record Power(Holder<MobEffect> effect, boolean primary, int tier, int x, int y, boolean upgrade) {}

	private final BeaconMenu beacon;
	private @Nullable Holder<MobEffect> primary, secondary;
	private boolean listening;

	BeaconPanel(PaperDollScreen screen, AbstractContainerMenu menu) {
		super(screen, menu, StationLayout.Kind.BEACON);
		this.beacon = (BeaconMenu) menu;
		primary = beacon.getPrimaryEffect();
		secondary = beacon.getSecondaryEffect();
	}

	@Override
	void init(int left, int top) {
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
	public void slotChanged(AbstractContainerMenu container, int slotIndex, ItemStack stack) {}

	@Override
	public void dataChanged(AbstractContainerMenu container, int id, int value) {
		primary = beacon.getPrimaryEffect();
		secondary = beacon.getSecondaryEffect();
	}

	private List<Power> powers() {
		List<Power> out = new ArrayList<>();
		for (int tier = 0; tier <= 2; tier++) {
			List<Holder<MobEffect>> effects = BeaconBlockEntity.BEACON_EFFECTS.get(tier);
			int w = effects.size() * B + (effects.size() - 1) * 2;
			for (int c = 0; c < effects.size(); c++) out.add(new Power(effects.get(c), true, tier, PCX - w / 2 + c * (B + 2), tier * 25, false));
		}
		List<Holder<MobEffect>> second = BeaconBlockEntity.BEACON_EFFECTS.get(3);
		int n = second.size() + 1, w = n * B + (n - 1) * 2;
		for (int c = 0; c < second.size(); c++) out.add(new Power(second.get(c), false, 3, SCX - w / 2 + c * (B + 2), 25, false));
		if (primary != null) out.add(new Power(primary, false, 3, SCX - w / 2 + second.size() * (B + 2), 25, true));
		return out;
	}

	private boolean active(Power pw) {
		return pw.tier < beacon.getLevels();
	}

	private boolean selected(Power pw) {
		return pw.effect.equals(pw.primary ? primary : secondary);
	}

	private boolean canConfirm() {
		return beacon.hasPayment() && primary != null;
	}

	/** Tests: centre of the button for effect (primary or secondary column), and of Done; box-relative. */
	public int[] powerCenter(Holder<MobEffect> effect, boolean isPrimary) {
		for (Power pw : powers()) if (pw.effect.equals(effect) && pw.primary == isPrimary) return new int[]{x(pw.x + B / 2), y(pw.y + B / 2)};
		throw new IllegalArgumentException("no button for " + effect);
	}

	public int[] doneCenter() {
		return new int[]{x(DX + BW / 2), y(BY + BH / 2)};
	}

	public @Nullable Holder<MobEffect> primary() {
		return primary;
	}

	@Override
	void draw(GuiGraphicsExtractor g, Font font, DollPalette p, int mx, int my, float a) {
		g.fill(x(DIV), y(2), x(DIV + 1), y(72), p.edge());
		for (Power pw : powers()) {
			int bx = x(pw.x), by = y(pw.y);
			boolean on = active(pw), over = on && in(mx, my, bx, by, B, B);
			button(g, p, bx, by, B, B, on, over, on && selected(pw));
			if (over && !selected(pw)) hand(g);
			g.blitSprite(RenderPipelines.GUI_TEXTURED, Hud.getMobEffectSprite(pw.effect), bx + 2, by + 2, 18, 18, on ? 0xFFFFFFFF : 0x50FFFFFF);
			if (pw.upgrade) Draw.rtext(g, font, "II", bx + B - 1, by + B - 8, on ? p.gold() : p.tanDark());
		}
		if (!beacon.getSlot(0).hasItem()) {
			var s = beacon.getSlot(0);
			ghost(g, p, PAYMENT[(int) (Util.getMillis() / 1000 % PAYMENT.length)], s.x, s.y);
		}
		boolean overDone = in(mx, my, x(DX), y(BY), BW, BH), overCancel = in(mx, my, x(CX), y(BY), BW, BH);
		textButton(g, font, p, CommonComponents.GUI_DONE.getString(), x(DX), y(BY), BW, BH, canConfirm(), overDone);
		textButton(g, font, p, CommonComponents.GUI_CANCEL.getString(), x(CX), y(BY), BW, BH, true, overCancel);
		if (overDone && canConfirm() || overCancel) hand(g);
	}

	@Override
	void tooltips(GuiGraphicsExtractor g, Font font, int mx, int my, int sx, int sy) {
		for (Power pw : powers()) {
			if (in(mx, my, x(pw.x), y(pw.y), B, B)) {
				Component name = Component.translatable(pw.effect.value().getDescriptionId());
				g.setTooltipForNextFrame(font, pw.upgrade ? name.copy().append(" II") : name, sx, sy);
				return;
			}
		}
	}

	@Override
	boolean mouseClicked(double mx, double my, int button) {
		for (Power pw : powers()) {
			if (!in(mx, my, x(pw.x), y(pw.y), B, B)) continue;
			if (active(pw) && !selected(pw)) {
				if (pw.primary) {
					primary = pw.effect;
					if (!Objects.equals(secondary, pw.effect)) secondary = null;
				} else {
					secondary = pw.effect;
				}
				click();
			}
			return true;
		}
		if (in(mx, my, x(DX), y(BY), BW, BH)) {
			if (canConfirm()) {
				click();
				mc.getConnection().send(new ServerboundSetBeaconPacket(Optional.ofNullable(primary), Optional.ofNullable(secondary)));
				mc.player.closeContainer();
			}
			return true;
		}
		if (in(mx, my, x(CX), y(BY), BW, BH)) {
			click();
			mc.player.closeContainer();
			return true;
		}
		return false;
	}
}
