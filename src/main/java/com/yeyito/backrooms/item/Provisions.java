package com.yeyito.backrooms.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.yeyito.backrooms.block.BackroomsBlocks;
import com.yeyito.backrooms.player.Vitals;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.item.v1.DefaultItemComponentEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.component.UseRemainder;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.consume_effects.ConsumeEffect;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/**
 * Food and drink (design/items/ITEMS.md): vanilla consumable/food components plus a backrooms:vitals consume effect
 * for thirst and sanity. Drinks use vanilla's drink animation and sound, food vanilla's eating. Bottles and cans
 * leave their empties; an empty bottle fills with dirty water from a puddle or soaked carpet.
 */
public final class Provisions {
	/** Thirst (half drops) and sanity (0-1) given when consumed. */
	public record VitalsEffect(int thirst, float sanity) implements ConsumeEffect {
		public static final MapCodec<VitalsEffect> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
				Codec.INT.optionalFieldOf("thirst", 0).forGetter(VitalsEffect::thirst),
				Codec.FLOAT.optionalFieldOf("sanity", 0f).forGetter(VitalsEffect::sanity)).apply(i, VitalsEffect::new));
		public static final StreamCodec<RegistryFriendlyByteBuf, VitalsEffect> STREAM_CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, VitalsEffect::thirst, ByteBufCodecs.FLOAT, VitalsEffect::sanity, VitalsEffect::new);
		public static final ConsumeEffect.Type<VitalsEffect> TYPE = Registry.register(BuiltInRegistries.CONSUME_EFFECT_TYPE,
				Identifier.fromNamespaceAndPath("backrooms", "vitals"), new ConsumeEffect.Type<>(CODEC, STREAM_CODEC));

		@Override
		public ConsumeEffect.Type<VitalsEffect> getType() {
			return TYPE;
		}

		@Override
		public boolean apply(Level level, ItemStack stack, LivingEntity user) {
			if (!(user instanceof Player p)) return false;
			if (thirst != 0) Vitals.setThirst(p, Vitals.thirst(p) + thirst);
			if (sanity != 0) Vitals.setSanity(p, Vitals.sanity(p) + sanity);
			return true;
		}
	}

	/** Sips in a full thermos. */
	public static final int THERMOS_SIPS = 3;

	/** Sips one bottle of clean water pours into a thermos. */
	public static final int SIPS_PER_BOTTLE = 2;

	/**
	 * A thermos holds a few sips; it stays in hand and the bar shows what's left. Empty, it can't be drunk. Clean water
	 * (bottled or almond) pours into it in the inventory: click the bottle onto the thermos or the thermos onto the
	 * bottle; the empty bottle stays with the player.
	 */
	public static final class ThermosItem extends Item {
		public ThermosItem(Item.Properties p) {
			super(p);
		}

		public static int sips(ItemStack thermos) {
			return thermos.getMaxDamage() - thermos.getDamageValue();
		}

		public static boolean pourable(ItemStack water) {
			return water.is(BackroomsItems.BOTTLED_WATER) || water.is(BackroomsItems.ALMOND_WATER);
		}

		/** Pours one bottle from {@code water} into {@code thermos}; returns the empty bottle, or empty if nothing poured. */
		private static ItemStack pour(ItemStack thermos, ItemStack water, Player player) {
			if (!pourable(water) || sips(thermos) >= thermos.getMaxDamage()) return ItemStack.EMPTY;
			thermos.setDamageValue(Math.max(0, thermos.getDamageValue() - SIPS_PER_BOTTLE));
			water.shrink(1);
			player.playSound(SoundEvents.BOTTLE_EMPTY, 0.8f, 1.0f);
			return new ItemStack(BackroomsItems.EMPTY_BOTTLE);
		}

		/** Water carried on the cursor, clicked onto the thermos in a slot. */
		@Override
		public boolean overrideOtherStackedOnMe(ItemStack self, ItemStack other, net.minecraft.world.inventory.Slot slot,
				net.minecraft.world.inventory.ClickAction action, Player player, net.minecraft.world.entity.SlotAccess carried) {
			if (!pourable(other) || !slot.allowModification(player)) return false;
			ItemStack bottle = pour(self, other, player);
			if (bottle.isEmpty()) return true;   // full: keep the water on the cursor rather than swapping
			if (other.isEmpty()) carried.set(bottle);
			else player.getInventory().placeItemBackInInventory(bottle, net.minecraft.util.Prediction.PREDICTED);
			slot.setChanged();
			return true;
		}

		/** The thermos on the cursor, clicked onto water in a slot. */
		@Override
		public boolean overrideStackedOnOther(ItemStack self, net.minecraft.world.inventory.Slot slot,
				net.minecraft.world.inventory.ClickAction action, Player player) {
			ItemStack water = slot.getItem();
			if (!pourable(water) || !slot.allowModification(player)) return false;
			ItemStack bottle = pour(self, water, player);
			if (bottle.isEmpty()) return true;
			if (water.isEmpty()) slot.set(bottle);
			else {
				slot.setChanged();
				player.getInventory().placeItemBackInInventory(bottle, net.minecraft.util.Prediction.PREDICTED);
			}
			return true;
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			ItemStack stack = player.getItemInHand(hand);
			if (stack.getDamageValue() >= stack.getMaxDamage()) return InteractionResult.FAIL;
			return super.use(level, player, hand);
		}

		@Override
		public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
			Consumable c = stack.get(DataComponents.CONSUMABLE);
			if (c == null) return stack;
			c.onConsume(level, user, stack.copy());   // sound, stats, effects; the copy takes the shrink
			if (!user.hasInfiniteMaterials()) stack.setDamageValue(Math.min(stack.getMaxDamage(), stack.getDamageValue() + 1));
			return stack;
		}
	}

	private static final Set<Block> WET = Set.of(BackroomsBlocks.MOIST_CARPET_PUDDLE, BackroomsBlocks.WET_CARPET);

	private Provisions() {}

	public static void init() {
		java.util.Objects.requireNonNull(VitalsEffect.TYPE);   // registers backrooms:vitals now, before the registries freeze
		DefaultItemComponentEvents.MODIFY.register(ctx -> {
			ctx.modify(BackroomsItems.BOTTLED_WATER, b -> drink(b, BackroomsItems.EMPTY_BOTTLE, new VitalsEffect(8, 0)));
			ctx.modify(BackroomsItems.DIRTY_WATER, b -> drink(b, BackroomsItems.EMPTY_BOTTLE, new VitalsEffect(5, 0),
					new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(MobEffects.HUNGER, 600, 0), 0.4f)));
			ctx.modify(BackroomsItems.ALMOND_WATER, b -> drink(b, BackroomsItems.EMPTY_BOTTLE, new VitalsEffect(6, 0.3f)));
			ctx.modify(BackroomsItems.ENERGY_DRINK, b -> drink(b, BackroomsItems.EMPTY_CAN, new VitalsEffect(4, 0),
					new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(MobEffects.SPEED, 600, 0))));
			ctx.modify(BackroomsItems.CANNED_FOOD, b -> food(b, 6, 0.6f, false, 1.6f, BackroomsItems.EMPTY_CAN));
			ctx.modify(BackroomsItems.ENERGY_BAR, b -> food(b, 4, 0.3f, false, 1.0f, null));
			ctx.modify(BackroomsItems.MOTH_JELLY, b -> food(b, 3, 0.3f, true, 1.6f, null, new VitalsEffect(0, 0.15f)));
			ctx.modify(BackroomsItems.THERMOS, b -> {
				drink(b, null, new VitalsEffect(5, 0.02f));
				b.set(DataComponents.MAX_DAMAGE, THERMOS_SIPS);
				b.set(DataComponents.DAMAGE, 0);
			});
		});

		// Water is wasted at full thirst; refuse it like vanilla refuses food when full.
		UseItemCallback.EVENT.register((player, level, hand) -> {
			ItemStack stack = player.getItemInHand(hand);
			boolean water = stack.is(BackroomsItems.BOTTLED_WATER) || stack.is(BackroomsItems.DIRTY_WATER);
			return water && Vitals.thirst(player) >= 20 && !player.isCreative() ? InteractionResult.FAIL : InteractionResult.PASS;
		});

		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			ItemStack stack = player.getItemInHand(hand);
			if (!stack.is(BackroomsItems.EMPTY_BOTTLE) || player.isSpectator() || !WET.contains(level.getBlockState(hit.getBlockPos()).getBlock())) {
				return InteractionResult.PASS;
			}
			level.playSound(player, hit.getBlockPos(), SoundEvents.BOTTLE_FILL, SoundSource.NEUTRAL, 1.0f, 1.0f);
			if (!level.isClientSide()) player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(BackroomsItems.DIRTY_WATER)));
			return InteractionResult.SUCCESS;
		});
	}

	private static void drink(DataComponentMap.Builder b, Item empty, ConsumeEffect... effects) {
		Consumable.Builder c = Consumables.defaultDrink();
		for (ConsumeEffect e : effects) c.onConsume(e);
		b.set(DataComponents.CONSUMABLE, c.build());
		if (empty != null) b.set(DataComponents.USE_REMAINDER, new UseRemainder(new ItemStackTemplate(empty)));
	}

	private static void food(DataComponentMap.Builder b, int nutrition, float saturation, boolean always, float seconds, Item empty,
			ConsumeEffect... effects) {
		FoodProperties.Builder f = new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation);
		if (always) f.alwaysEdible();
		b.set(DataComponents.FOOD, f.build());
		Consumable.Builder c = Consumables.defaultFood().consumeSeconds(seconds);
		for (ConsumeEffect e : List.of(effects)) c.onConsume(e);
		b.set(DataComponents.CONSUMABLE, c.build());
		if (empty != null) b.set(DataComponents.USE_REMAINDER, new UseRemainder(new ItemStackTemplate(empty)));
	}
}
