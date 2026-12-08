package com.yeyito.backrooms.block.level1;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * A block that plays one sound over and over, client side, while a player is within earshot: the break room's radio
 * (a 10 s clip), the dispatch bay's truck engine (4 s). Each clip is cut to loop; the period is its length.
 */
public class SoundLoopBlockEntity extends BlockEntity {
	private int timer = -1;

	public SoundLoopBlockEntity(BlockPos pos, BlockState state) {
		super(Level1PlaceBlocks.SOUND_LOOP, pos, state);
	}

	/** {sound, period in ticks, earshot in blocks, volume} for this block. */
	private Object[] spec() {
		if (getBlockState().is(Level1PlaceBlocks.TRUCK_ENGINE)) return new Object[] {Level1PlaceBlocks.ENGINE, 80, 64, 1.0F};
		return new Object[] {Level1PlaceBlocks.RADIO_PLAY, 200, 24, 0.9F};
	}

	private void clientTick(Level level) {
		Object[] s = spec();
		int period = (Integer) s[1], earshot = (Integer) s[2];
		Player p = level.getNearestPlayer(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, earshot, false);
		if (p == null) {
			timer = -1;
			return;
		}
		if (timer < 0) timer = (int) (Math.floorMod(level.getGameTime(), period)); // join the loop where it would be
		if (timer++ % period == 0) {
			level.playLocalSound(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, (SoundEvent) s[0],
					SoundSource.BLOCKS, (Float) s[3], 1.0F, false);
		}
	}

	public static <T extends BlockEntity> @Nullable BlockEntityTicker<T> ticker(Level level, BlockEntityType<T> type) {
		if (!level.isClientSide() || type != Level1PlaceBlocks.SOUND_LOOP) return null;
		return (l, p, s, be) -> ((SoundLoopBlockEntity) be).clientTick(l);
	}
}
