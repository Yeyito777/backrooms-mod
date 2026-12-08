package com.yeyito.backrooms.sleep;

import com.yeyito.backrooms.block.BackroomsBlocks;
import com.yeyito.backrooms.health.Body;
import com.yeyito.backrooms.health.Health;
import com.yeyito.backrooms.player.Vitals;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * How well you would sleep here (design/health/SLEEP.md): what you lie on sets the base, then warmth, wet, light,
 * pain, hunger, thirst, nerves, anything hostile in sight and sedatives scale it. Worked out the same on both sides:
 * the client shows it before you sleep, the server samples it while you do.
 */
public final class SleepQuality {
	/** One line of the preview: what, how it reads, and its multiplier (the surface's is its base value). */
	public record Factor(Component label, String note, float value) {}

	public record Report(List<Factor> factors, float quality) {
		public String word() {
			return SleepQuality.word(quality);
		}
	}

	private SleepQuality() {}

	public static String word(float q) {
		return q >= 0.8f ? "Good" : q >= 0.55f ? "Fair" : q >= 0.3f ? "Poor" : "Awful";
	}

	public static Report of(Player p, @Nullable BlockPos bed) {
		Level level = p.level();
		List<Factor> out = new ArrayList<>();
		// what you lie on
		BlockState on = bed != null && level.getBlockState(bed).getBlock() instanceof AbstractBedBlock ? level.getBlockState(bed) : under(p);
		float q = surface(on);
		out.add(new Factor(on.getBlock().getName(), word(q), q));
		// warmth
		float c = Warmth.feelsLike(p);
		float comfort = Warmth.comfort(c);
		q *= comfort;
		out.add(new Factor(Component.literal(Math.round(c) + " C"), Warmth.word(c), comfort));
		if (p.isInWaterOrRain() || on.is(BackroomsBlocks.WET_CARPET)) out.add(scale(Component.literal("Wet"), 0.6f));
		int light = level.getMaxLocalRawBrightness(BlockPos.containing(p.getEyePosition()));
		if (light >= 12) out.add(scale(Component.literal("Lights on"), 0.85f));
		Body b = p.getAttached(Health.BODY);
		if (b != null && Health.active(p)) {
			float pain = b.pain();
			if (pain >= 5) out.add(scale(Component.literal("Pain"), 1 - pain / 100 * 0.85f));
			if (b.sedatives > 0) out.add(scale(Component.literal("Sedated"), 1.25f));
		}
		if (p.getFoodData().getFoodLevel() <= 6) out.add(scale(Component.literal("Hungry"), 0.75f));
		if (Vitals.thirst(p) <= 6) out.add(scale(Component.literal("Thirsty"), 0.75f));
		float sanity = Vitals.sanity(p);
		if (sanity < 0.5f) out.add(scale(Component.literal("Uneasy"), 0.55f + 0.9f * sanity));
		if (threatInSight(p)) out.add(scale(Component.literal("Something is near"), 0.5f));
		for (int i = 2; i < out.size(); i++) q *= out.get(i).value();
		return new Report(out, Math.max(0, Math.min(1, q)));
	}

	private static Factor scale(Component label, float v) {
		return new Factor(label, v >= 1 ? "+" : v >= 0.8f ? "-" : v >= 0.5f ? "--" : "---", v);
	}

	/** The block you would lie on: a carpet or bed at your feet, else the floor under them. */
	static BlockState under(Player p) {
		BlockPos feet = p.blockPosition();
		BlockState at = p.level().getBlockState(feet);
		if (at.getBlock() instanceof AbstractBedBlock || at.is(BlockTags.WOOL_CARPETS) || at.is(com.yeyito.backrooms.block.level0.Level0Workshop.BEDROLL)) return at;
		return p.level().getBlockState(feet.below());
	}

	/** Base quality of a surface: bed 1, straw bed .7, wool or a bedroll .85, rug .75, Level 0 carpet .6 (damp .4, soaked .25), ground .45, wood .4, stone .25, metal .2. */
	public static float surface(BlockState s) {
		Block b = s.getBlock();
		if (b instanceof BedBlock) return 1;
		if (b instanceof AbstractBedBlock) return 0.7f;   // straw bed
		if (s.is(BlockTags.WOOL) || s.is(com.yeyito.backrooms.block.level0.Level0Workshop.BEDROLL)) return 0.85f;
		if (s.is(BlockTags.WOOL_CARPETS)) return 0.75f;
		if (b == BackroomsBlocks.MOIST_CARPET) return 0.6f;
		if (b == BackroomsBlocks.MOIST_CARPET_PUDDLE) return 0.4f;
		if (b == BackroomsBlocks.WET_CARPET) return 0.25f;
		if (b == Blocks.HAY_BLOCK || b == Blocks.MOSS_BLOCK || b == Blocks.MOSS_CARPET) return 0.6f;
		SoundType st = s.getSoundType();
		if (st == SoundType.WOOL) return 0.6f;
		if (s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || st == SoundType.GRASS || st == SoundType.SAND || st == SoundType.SNOW || st == SoundType.GRAVEL) return 0.45f;
		if (s.is(BlockTags.PLANKS) || s.is(BlockTags.LOGS) || st == SoundType.WOOD) return 0.4f;
		if (st == SoundType.METAL || st == SoundType.COPPER) return 0.2f;
		return 0.25f;
	}

	/** A hostile mob within 12 blocks that you can see. */
	static boolean threatInSight(Player p) {
		for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(12), e -> e instanceof Enemy && e.isAlive())) {
			if (m.distanceTo(p) <= 12 && p.hasLineOfSight(m)) return true;
		}
		return false;
	}

	/** Fatigue taken off per hour of sleep at this quality: 1/8 at best (eight hours from exhausted). */
	public static float restPerHour(float quality) {
		return 0.125f * (0.4f + 0.6f * quality);
	}

	/** Hours this sleep would last: until rested at this quality, 1 to 10. */
	public static int hours(float fatigue, float quality) {
		return Math.max(1, Math.min(10, (int) Math.ceil(fatigue / restPerHour(quality) - 0.05f)));
	}
}
