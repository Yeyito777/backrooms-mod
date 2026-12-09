package com.yeyito.backrooms.item;

import com.yeyito.backrooms.block.level2.LineColour;
import com.yeyito.backrooms.world.Level2Layout;
import com.yeyito.backrooms.world.Level2Pressure;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A pressure gauge on a hose with a clamp. Clamped onto any painted pipe, joint or valve of a steam line it reads that
 * line: the needle (the item's sprite keeps it, custom model data 0-4) and a tick per bar, and whether the line is live.
 * So a line can be read where you stand instead of at the gauge panels by the boiler room.
 */
public class PressureGaugeItem extends Item {
	public PressureGaugeItem(Properties properties) {
		super(properties);
	}

	/** The steam line colour (Level2Layout RED/YELLOW/BLUE) painted on {@code state}, or -1. */
	public static int colour(BlockState state) {
		LineColour c = state.hasProperty(LineColour.PROPERTY) ? state.getValue(LineColour.PROPERTY)
				: state.hasProperty(LineColour.LINES) ? state.getValue(LineColour.LINES) : null;
		return c == null || c == LineColour.GREY ? -1 : c.ordinal();
	}

	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		BlockPos pos = ctx.getClickedPos();
		BlockState state = ctx.getLevel().getBlockState(pos);
		int colour = colour(state);
		if (colour < 0) return InteractionResult.PASS;
		if (ctx.getLevel() instanceof ServerLevel level) {
			Level2Layout layout = Level2Pressure.layout(level);
			if (layout == null) return InteractionResult.PASS;
			Level2Layout.Sector s = layout.sectorAt(pos.getX(), pos.getZ());
			int line = Level2Pressure.lineOfColour(s, colour);
			if (line < 0) return InteractionResult.PASS;
			Level2Pressure p = Level2Pressure.get(level);
			int pressure = p.pressure(s, line);
			read(ctx.getItemInHand(), pressure);
			for (int i = 0; i <= pressure; i++) {
				int k = i;
				com.yeyito.backrooms.block.level1.Level1Things.later(i * 4, () -> level.playSound(null, pos, Level2Items.GAUGE_TICK, SoundSource.PLAYERS,
						0.7F, 0.8F + k * 0.12F));
			}
		}
		return InteractionResult.SUCCESS;
	}

	/** Sets the needle the sprite shows (0 .. FULL). */
	public static void read(ItemStack stack, int pressure) {
		stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of((float) pressure), List.of(), List.of(), List.of()));
	}

	public static int needle(ItemStack stack) {
		CustomModelData d = stack.get(DataComponents.CUSTOM_MODEL_DATA);
		return d == null || d.floats().isEmpty() ? 0 : Math.round(d.floats().get(0));
	}
}
