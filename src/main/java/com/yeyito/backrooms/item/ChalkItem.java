package com.yeyito.backrooms.item;

import com.yeyito.backrooms.block.level0.ChalkMarkBlock;
import com.yeyito.backrooms.block.level0.Level0Workshop;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Chalk: right click a wall to draw on it, so you can tell where you have been. The mark points the way you are
 * looking along the wall (an arrow left or right; straight at the wall, an arrow up), or a cross when crouching.
 * Everyone sees the marks; one use per mark.
 */
public class ChalkItem extends Item {
	public ChalkItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		Direction face = ctx.getClickedFace();
		Level level = ctx.getLevel();
		BlockPos at = ctx.getClickedPos().relative(face);
		Player player = ctx.getPlayer();
		if (face.getAxis().isVertical() || player == null) return InteractionResult.PASS;
		if (!level.getBlockState(ctx.getClickedPos()).isFaceSturdy(level, ctx.getClickedPos(), face)) return InteractionResult.PASS;
		BlockState there = level.getBlockState(at);
		if (!there.isAir() && !there.is(Level0Workshop.CHALK_MARK)) return InteractionResult.PASS;
		if (!level.isClientSide()) {
			BlockState mark = Level0Workshop.CHALK_MARK.defaultBlockState().setValue(ChalkMarkBlock.FACING, face)
					.setValue(ChalkMarkBlock.MARK, mark(face, player));
			level.setBlockAndUpdate(at, mark);
			level.playSound(null, at, Level0Workshop.CHALK_DRAW, SoundSource.PLAYERS, 0.8F, 0.9F + level.getRandom().nextFloat() * 0.2F);
			ctx.getItemInHand().hurtAndBreak(1, player, ctx.getHand());
		}
		return InteractionResult.SUCCESS;
	}

	/** Which mark a player draws on a wall facing {@code face}: their look along the wall, or a cross when crouching. */
	public static ChalkMarkBlock.Mark mark(Direction face, Player player) {
		if (player.isShiftKeyDown()) return ChalkMarkBlock.Mark.CROSS;
		Vec3 look = player.getLookAngle();
		Direction right = face.getCounterClockWise();   // the viewer's right, facing the wall
		double along = look.x * right.getStepX() + look.z * right.getStepZ();
		return along > 0.4 ? ChalkMarkBlock.Mark.RIGHT : along < -0.4 ? ChalkMarkBlock.Mark.LEFT : ChalkMarkBlock.Mark.UP;
	}
}
