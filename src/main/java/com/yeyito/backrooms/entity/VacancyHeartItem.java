package com.yeyito.backrooms.entity;

import com.yeyito.backrooms.world.Level0;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Vacancy's heart, still beating (its mythical drop). Held to a Level 0 wall, the wall opens: a doorway two
 * blocks high through it (one or two blocks thick, with room to stand on the far side), which grows shut again
 * {@link #OPEN} ticks later once nothing stands in it. Then the heart rests {@link #COOLDOWN} ticks.
 */
public class VacancyHeartItem extends Item {
	public static final int OPEN = 100, COOLDOWN = 600;

	public VacancyHeartItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		Direction face = ctx.getClickedFace();
		Player player = ctx.getPlayer();
		if (face.getAxis().isVertical() || !(ctx.getLevel() instanceof ServerLevel level)) {
			return face.getAxis().isVertical() ? InteractionResult.PASS : InteractionResult.SUCCESS;
		}
		List<BlockPos> door = doorway(level, ctx.getClickedPos(), face);
		if (door == null) return InteractionResult.FAIL;
		VacancyData data = VacancyData.get(level);
		long due = level.getGameTime() + OPEN;
		for (BlockPos p : door) {
			data.schedule(p, level.getBlockState(p), due, true);
			level.setBlock(p, Blocks.AIR.defaultBlockState(), VacancyRoom.UPDATE);
		}
		BlockPos at = door.getFirst();
		level.playSound(null, at.getX() + 0.5, at.getY() + 1.0, at.getZ() + 0.5, Vacancy.SEAL, SoundSource.PLAYERS, 1.0F, 1.2F);
		if (player != null) player.getCooldowns().addCooldown(ctx.getItemInHand(), COOLDOWN);
		return InteractionResult.SUCCESS;
	}

	/**
	 * The blocks to open when a wall is touched on {@code face} at {@code clicked}: two high from the floor on the
	 * toucher's side, through a wall one or two thick, to two open blocks on a floor beyond. Null if that doesn't fit.
	 */
	public static List<BlockPos> doorway(ServerLevel level, BlockPos clicked, Direction face) {
		if (!level.dimension().equals(Level0.LEVEL) || !VacancyRoom.wall(level.getBlockState(clicked))) return null;
		// The floor on the toucher's side: the first solid block under the open space in front of the wall.
		BlockPos front = clicked.relative(face);
		int y = front.getY();
		while (y > level.getMinY() && level.getBlockState(new BlockPos(front.getX(), y - 1, front.getZ())).isAir()) y--;
		if (clicked.getY() - y > 3) return null;
		Direction in = face.getOpposite();
		List<BlockPos> out = new ArrayList<>();
		BlockPos col = new BlockPos(clicked.getX(), y, clicked.getZ());
		for (int depth = 0; depth < 3; depth++, col = col.relative(in)) {
			BlockState lo = level.getBlockState(col), hi = level.getBlockState(col.above());
			if (lo.isAir() && hi.isAir()) {
				if (depth == 0 || level.getBlockState(col.below()).isAir()) return null;
				return out;
			}
			if (!VacancyRoom.wall(lo) || !VacancyRoom.wall(hi) || depth == 2) return null;
			out.add(col);
			out.add(col.above());
		}
		return null;
	}
}
