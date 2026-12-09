package com.yeyito.backrooms.block.level2.places;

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
 * A Level 2 place block that plays its loop over and over, client side, while a player is within earshot: the pump
 * room's pumps (hum, but for the odd stretch when they all stop), the outfall's bars (water running out into the open, a draught), the surface hatch (wind far up).
 */
public class PlaceSoundBlockEntity extends BlockEntity {
	private int timer = -1;

	public PlaceSoundBlockEntity(BlockPos pos, BlockState state) {
		super(Level2PlaceBlocks.PLACE_SOUND, pos, state);
	}

	/** {sound, period in ticks, earshot in blocks, volume}. */
	private Object[] spec() {
		BlockState s = getBlockState();
		if (s.is(Level2PlaceBlocks.OUTFALL_BARS)) return new Object[] {Level2PlaceBlocks.OUTFALL_RUSH, 120, 40, 1.0F};
		if (s.is(Level2PlaceBlocks.SURFACE_HATCH)) return new Object[] {Level2PlaceBlocks.HATCH_WIND, 160, 48, 1.0F};
		return new Object[] {Level2PlaceBlocks.PUMP_HUM, 60, 20, 0.7F};
	}

	private void clientTick(Level level) {
		Object[] s = spec();
		int period = (Integer) s[1], earshot = (Integer) s[2];
		Player p = level.getNearestPlayer(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, earshot, false);
		if (p == null) {
			timer = -1;
			return;
		}
		if (timer < 0) timer = (int) Math.floorMod(level.getGameTime() + worldPosition.hashCode(), period);
		if (timer++ % period == 0 && !(s[0] == Level2PlaceBlocks.PUMP_HUM && stopped(level))) {
			level.playLocalSound(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, (SoundEvent) s[0],
					SoundSource.BLOCKS, (Float) s[3], 1.0F, false);
		}
	}

	/**
	 * Now and then a pump room's pumps all stop together for a while (one window in nine, each 25 s, the same for every
	 * pump in the room and every player), and the room goes quiet enough to hear the level.
	 */
	private boolean stopped(Level level) {
		var layout = com.yeyito.backrooms.world.Level2.layout(level);
		var site = layout == null ? null : com.yeyito.backrooms.world.Level2Landmarks.of(layout).at(worldPosition.getX(), worldPosition.getZ());
		if (site == null) return false;
		long w = Math.floorDiv(level.getGameTime(), 500);
		long h = (site.i0() * 73856093L) ^ (site.j0() * 19349663L) ^ (w * 83492791L);
		h = (h ^ (h >>> 29)) * 0xBF58476D1CE4E5B9L;
		return Math.floorMod(h ^ (h >>> 32), 9) == 0;
	}

	public static <T extends BlockEntity> @Nullable BlockEntityTicker<T> ticker(Level level, BlockEntityType<T> type) {
		if (!level.isClientSide() || type != Level2PlaceBlocks.PLACE_SOUND) return null;
		return (l, p, s, be) -> ((PlaceSoundBlockEntity) be).clientTick(l);
	}
}
