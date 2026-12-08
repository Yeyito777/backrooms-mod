package com.yeyito.backrooms.item;

import com.yeyito.backrooms.Backrooms;
import java.util.function.Function;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.Weapon;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import java.util.Map;

/**
 * Things a survivor makes at a Level 0 workbench (recipes in data/backrooms/recipe/level_0/): two makeshift weapons
 * that beat the crowbar in a fight, a reusable water filter, a padded vest and chalk for marking walls. The bedroll
 * and can alarm are blocks (block/level0/Level0Workshop).
 */
public final class Makeshift {
	/** Pipe club: slow, heavy blunt hits that shove things back. 8 damage, 0.8 swings/s, knockback; 200 hits. */
	public static final Item PIPE_CLUB = item("pipe_club", LootRarity.UNCOMMON, Item::new, new Item.Properties().durability(200)
			.attributes(weapon(7.0, 0.8, 0.6)).component(DataComponents.WEAPON, new Weapon(1)));
	/** Shiv: quick stabs (3.5 damage, 1.8 a second); on a person it pierces (HEALTH.md wounds). 90 hits. */
	public static final Item SHIV = item("shiv", LootRarity.COMMON, Item::new, new Item.Properties().durability(90)
			.attributes(weapon(2.5, 1.8, 0)).component(DataComponents.WEAPON, new Weapon(1)));
	/** Cleans dirty water at the workbench (dirty water + filter = bottled water), eight times, then is just a bottle. */
	public static final Item WATER_FILTER = item("water_filter", LootRarity.COMMON, WaterFilterItem::new, new Item.Properties().durability(WaterFilterItem.USES));
	/** Draws arrows and crosses on walls (ChalkItem). */
	public static final Item CHALK = item("chalk", LootRarity.COMMON, ChalkItem::new, new Item.Properties().durability(24));

	private static final ResourceKey<EquipmentAsset> VEST_ASSET = ResourceKey.create(EquipmentAssets.ROOT_ID,
			Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "padded_vest"));
	/** Cardboard and tape: chest armour 3 (guards torso and arms, Damage.armour), 96 durability. */
	static final ArmorMaterial PADDED = new ArmorMaterial(6, Map.of(ArmorType.CHESTPLATE, 3), 5, SoundEvents.ARMOR_EQUIP_LEATHER, 0, 0,
			ItemTags.REPAIRS_LEATHER_ARMOR, VEST_ASSET);
	public static final Item PADDED_VEST = item("padded_vest", LootRarity.COMMON, Item::new, new Item.Properties().humanoidArmor(PADDED, ArmorType.CHESTPLATE));

	private Makeshift() {}

	/** Main-hand damage (on top of the fist's 1) and swings per second; knockback added to the hit. */
	private static ItemAttributeModifiers weapon(double damage, double perSecond, double knockback) {
		ItemAttributeModifiers.Builder b = ItemAttributeModifiers.builder()
				.add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, damage, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
				.add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, perSecond - 4.0, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
		if (knockback > 0) b.add(Attributes.ATTACK_KNOCKBACK, new AttributeModifier(Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "pipe_club_knockback"),
				knockback, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
		return b.build();
	}

	private static Item item(String id, LootRarity rarity, Function<Item.Properties, Item> factory, Item.Properties props) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, id));
		Item item = Registry.register(BuiltInRegistries.ITEM, key, factory.apply(props.setId(key).component(BackroomsComponents.RARITY, rarity)));
		BackroomsItems.ALL.add(item);
		return item;
	}

	/**
	 * A cut bottle packed with crushed ceiling tile and cloth. Used in a recipe it comes back one use more worn;
	 * the last use leaves the empty bottle.
	 */
	public static final class WaterFilterItem extends Item {
		public static final int USES = 8;

		public WaterFilterItem(Item.Properties p) {
			super(p);
		}

		@Override
		public ItemStackTemplate getCraftingRemainder(ItemStack stack) {
			if (stack.getDamageValue() + 1 >= stack.getMaxDamage()) return new ItemStackTemplate(BackroomsItems.EMPTY_BOTTLE);
			ItemStack worn = stack.copyWithCount(1);
			worn.setDamageValue(stack.getDamageValue() + 1);
			return ItemStackTemplate.fromNonEmptyStack(worn);
		}
	}

	public static void init() {}
}
