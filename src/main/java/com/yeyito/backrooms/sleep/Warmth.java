package com.yeyito.backrooms.sleep;

import com.yeyito.backrooms.world.Level0;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.tags.FluidTags;

/**
 * How warm it feels where the player is, in degrees C: the place (a level's set air temperature, e.g. Level 0's office
 * at 21 C; elsewhere the biome, night, rain and being underground), heat nearby (fire, lava, a lit furnace), being
 * wet, and what they wear.
 * The same on both sides, so the sleep preview matches what the server uses.
 */
public final class Warmth {
	/** Places with a set temperature (C), like Level 0's office air; other levels register theirs with {@link #setAmbient}. */
	private static final java.util.Map<net.minecraft.resources.ResourceKey<Level>, Float> AMBIENT = new java.util.HashMap<>();

	static {
		AMBIENT.put(Level0.LEVEL, 21f);
	}

	/** Levels whose air temperature changes from place to place (Level 1's cold storage): NaN where it doesn't know. */
	public interface AmbientAt {
		float at(Level level, BlockPos pos);
	}

	private static final java.util.Map<net.minecraft.resources.ResourceKey<Level>, AmbientAt> AMBIENT_AT = new java.util.HashMap<>();

	private Warmth() {}

	/** A level's air temperature by position (C, or NaN to fall back to its {@link #setAmbient} value). */
	public static void setAmbient(net.minecraft.resources.ResourceKey<Level> level, AmbientAt at) {
		AMBIENT_AT.put(level, at);
	}

	/** A level's air temperature in C (replaces the biome/day/sky estimate there). */
	public static void setAmbient(net.minecraft.resources.ResourceKey<Level> level, float celsius) {
		AMBIENT.put(level, celsius);
	}

	public static float feelsLike(Player p) {
		Level level = p.level();
		BlockPos pos = p.blockPosition();
		float c;
		AmbientAt by = AMBIENT_AT.get(level.dimension());
		float here = by == null ? Float.NaN : by.at(level, pos);
		Float set = AMBIENT.get(level.dimension());
		if (!Float.isNaN(here)) c = here;
		else if (set != null) c = set;
		else if (level.dimension() == Level.NETHER) c = 40;
		else {
			c = 6 + 16 * level.getBiome(pos).value().getBaseTemperature();
			if (level.dimensionType().hasSkyLight() && level.canSeeSky(pos.above())) {
				if (level.isDarkOutside()) c -= 6;
				if (level.isRainingAt(pos.above())) c -= 4;
			} else if (level.dimensionType().hasSkyLight()) {
				c += (13 - c) * 0.6f;   // underground evens out
			}
		}
		c += heat(level, pos);
		if (com.yeyito.backrooms.item.Lights.warmHands(p)) c += 2;   // a lit lighter in hand
		if (p.isInWaterOrRain()) c -= 5;
		if (p.getTicksFrozen() > 0) c -= 10;
		for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
			ItemStack st = p.getItemBySlot(s);
			if (!st.isEmpty()) c += net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(st.getItem()).getPath().startsWith("leather") ? 2.5f : 1.2f;
		}
		return c;
	}

	/** Heat from fire, lava, magma and lit furnaces within 4 blocks, nearest counting most. */
	private static float heat(Level level, BlockPos pos) {
		float h = 0;
		for (BlockPos q : BlockPos.betweenClosed(pos.offset(-4, -2, -4), pos.offset(4, 2, 4))) {
			BlockState s = level.getBlockState(q);
			FluidState f = s.getFluidState();
			float src = 0;
			if (s.is(BlockTags.FIRE) || CampfireBlock.isLitCampfire(s)) src = 9;
			else if (f.is(FluidTags.LAVA)) src = 10;
			else if (s.is(Blocks.MAGMA_BLOCK)) src = 4;
			else if (s.getBlock() instanceof AbstractFurnaceBlock && s.getValue(AbstractFurnaceBlock.LIT)) src = 5;
			if (src == 0) continue;
			double d = Math.sqrt(q.distSqr(pos));
			h += src / Math.max(1, (float) d);
		}
		return Math.min(16, h);
	}

	/** Sleep comfort from temperature: 1 between 16 and 27 C. */
	public static float comfort(float c) {
		if (c < 16) return Math.max(0.15f, 1 - (16 - c) * 0.05f);
		if (c > 27) return Math.max(0.3f, 1 - (c - 27) * 0.04f);
		return 1;
	}

	public static String word(float c) {
		return c < 0 ? "Freezing" : c < 10 ? "Cold" : c < 16 ? "Cool" : c <= 27 ? "Comfortable" : c <= 34 ? "Warm" : "Hot";
	}
}
