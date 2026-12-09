package com.yeyito.backrooms.item;

import com.yeyito.backrooms.block.level2.CrackedJointBlock;
import com.yeyito.backrooms.block.level2.LineColour;
import com.yeyito.backrooms.block.level2.SteamPipeBlock;
import com.yeyito.backrooms.entity.Plumber;
import com.yeyito.backrooms.world.Level2;
import com.yeyito.backrooms.world.Level2Layout;
import com.yeyito.backrooms.world.Level2Pressure;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * The Plumber's Wrench (its drop, legendary): used on any pipe of one of a sector's three steam lines in Level 2 (a
 * painted pipe or a cracked joint, red, yellow or blue), it turns that line live or dead from where you stand, as a
 * valve key would at the line's wheel ({@link Level2Pressure#turnLine}). The knock rings down the pipe; the needles and
 * the wheel follow, and anything walking that line hears it ({@link Plumber#ring}). Grey pipe carries nothing and it
 * does nothing there; it never wears out.
 */
public final class PlumbersWrenchItem extends Item {
	/** Ticks between turns, so one use is one turn. */
	public static final int COOLDOWN = 20;

	public PlumbersWrenchItem(Item.Properties p) {
		super(p);
	}

	/** The line whose pipe is at {@code pos} {sector's line index}, or -1 (not a line's pipe, or not in Level 2). */
	public static int lineAt(ServerLevel level, BlockPos pos, Level2Layout.Sector @Nullable [] sector) {
		if (!level.dimension().equals(Level2.LEVEL)) return -1;
		BlockState st = level.getBlockState(pos);
		LineColour colour = st.getBlock() instanceof SteamPipeBlock ? st.getValue(LineColour.PROPERTY)
				: st.getBlock() instanceof CrackedJointBlock ? st.getValue(LineColour.LINES) : null;
		if (colour == null || colour == LineColour.GREY) return -1;
		Level2Layout l = Level2Pressure.layout(level);
		if (l == null) return -1;
		Level2Layout.Sector s = l.sectorAt(pos.getX(), pos.getZ());
		for (int i = 0; i < 3; i++) {
			if (s.lines[i].colour == colour.ordinal()) {
				if (sector != null) sector[0] = s;
				return i;
			}
		}
		return -1;
	}

	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		if (!(ctx.getLevel() instanceof ServerLevel level)) {
			BlockState st = ctx.getLevel().getBlockState(ctx.getClickedPos());
			return st.getBlock() instanceof SteamPipeBlock || st.getBlock() instanceof CrackedJointBlock ? InteractionResult.SUCCESS : InteractionResult.PASS;
		}
		Level2Layout.Sector[] s = new Level2Layout.Sector[1];
		int line = lineAt(level, ctx.getClickedPos(), s);
		if (line < 0) return InteractionResult.PASS;
		var player = ctx.getPlayer();
		if (player != null && player.getCooldowns().isOnCooldown(ctx.getItemInHand())) return InteractionResult.FAIL;
		boolean live = Level2Pressure.turnLine(level, s[0], line);
		BlockPos pos = ctx.getClickedPos();
		level.playSound(null, pos, Plumber.CLANG, SoundSource.PLAYERS, 1.6F, live ? 1.05F : 0.9F);
		level.playSound(null, pos, com.yeyito.backrooms.block.level2.Level2Blocks.VALVE_TURN, SoundSource.BLOCKS, 0.8F, live ? 0.9F : 0.75F);
		if (player != null) player.getCooldowns().addCooldown(ctx.getItemInHand(), COOLDOWN);
		if (player instanceof net.minecraft.server.level.ServerPlayer sp) Plumber.ring(level, s[0], line, sp);
		return InteractionResult.SUCCESS;
	}
}
