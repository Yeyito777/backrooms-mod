package com.yeyito.backrooms.client.item;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.item.Provisions;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.consume_effects.ConsumeEffect;

/**
 * What the mod's food and drink restore, read from their components: hunger and thirst in HUD icons (drumsticks,
 * drops), sanity in percent, effects with their time. Colours follow the moodles. The thermos shows its sips.
 */
public final class ProvisionTooltips {
	private static final int THIRST = 0x6AA6F0, HUNGER = 0xC0905E, SANITY = 0xA48AF0, EFFECT = 0xA89C84;

	private ProvisionTooltips() {}

	public static void init() {
		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
			if (lines.isEmpty() || !Backrooms.MOD_ID.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace())) return;
			lines.addAll(lines(stack));
		});
	}

	/** The restore lines for a stack, empty for anything that isn't food or drink. */
	public static List<Component> lines(ItemStack stack) {
		List<Component> out = new ArrayList<>();
		Consumable c = stack.get(DataComponents.CONSUMABLE);
		if (c == null) return out;
		boolean thermos = stack.getItem() instanceof Provisions.ThermosItem;
		FoodProperties food = stack.get(DataComponents.FOOD);
		if (food != null && food.nutrition() > 0) out.add(line("+" + half(food.nutrition()) + " Hunger", HUNGER));
		for (ConsumeEffect e : c.onConsumeEffects()) {
			if (e instanceof Provisions.VitalsEffect v) {
				if (v.thirst() != 0) out.add(line(sign(v.thirst()) + half(v.thirst()) + " Thirst" + (thermos ? " per sip" : ""), THIRST));
				if (v.sanity() != 0) out.add(line(sign(v.sanity()) + Math.round(v.sanity() * 100) + "% Sanity" + (thermos ? " per sip" : ""), SANITY));
			} else if (e instanceof ApplyStatusEffectsConsumeEffect a) {
				for (MobEffectInstance i : a.effects()) {
					String name = i.getEffect().is(MobEffects.HUNGER) ? "Nausea" : i.getEffect().value().getDisplayName().getString();
					String chance = a.probability() < 1 ? Math.round(a.probability() * 100) + "% " : "";
					out.add(line(chance + name + " " + time(i.getDuration()), EFFECT));
				}
			}
		}
		if (thermos) out.add(line(Provisions.ThermosItem.sips(stack) + "/" + stack.getMaxDamage() + " sips", EFFECT));
		return out;
	}

	private static Component line(String text, int color) {
		return Component.literal(text).withColor(color);
	}

	private static String sign(double v) {
		return v > 0 ? "+" : "-";
	}

	/** Half-icon units (food, thirst) as whole icons: 8 -> "4", 5 -> "2.5". */
	private static String half(int units) {
		int a = Math.abs(units);
		return a % 2 == 0 ? Integer.toString(a / 2) : String.format(Locale.ROOT, "%.1f", a / 2.0);
	}

	private static String time(int ticks) {
		int s = ticks / 20;
		return s / 60 + ":" + String.format(Locale.ROOT, "%02d", s % 60);
	}
}
