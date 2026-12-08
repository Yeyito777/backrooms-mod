package com.yeyito.backrooms.block.level1;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Landmarks;
import com.yeyito.backrooms.world.Level1Places;
import com.yeyito.backrooms.world.Level1Power;
import com.yeyito.backrooms.world.Levels;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * The express lift under a control room (world/Level1Landmarks CONTROL_ROOM), in its call button. It runs once the
 * sector's master panel is thrown: call it and the doors slide open; stand in the car two seconds and they shut and
 * the car drops, everyone in it one level deeper. It also keeps the master panel's lamps on its district's power.
 */
public class ExpressLiftBlockEntity extends BlockEntity {
	public enum Phase { IDLE, OPEN, CLOSING, DESCENDING }

	/** Descents tried and players carried (QA). */
	public static int descents, carried;

	static final int BOARD_TICKS = 40, CLOSE_TICKS = 20, DESCEND_TICKS = 60, IDLE_CLOSE = 600;

	private Phase phase = Phase.IDLE;
	private int timer, aboard;

	public ExpressLiftBlockEntity(BlockPos pos, BlockState state) {
		super(Level1PlaceBlocks.EXPRESS_LIFT, pos, state);
	}

	public Phase phase() { return phase; }

	private Level1Landmarks.@Nullable Site site(ServerLevel level) {
		if (level.dimension() != Level1.LEVEL) return null;
		Level1Landmarks.Site s = Level1.props(level.getSeed()).landmarks().at(worldPosition.getX(), worldPosition.getZ());
		return s != null && s.kind() == Level1Landmarks.Kind.CONTROL_ROOM ? s : null;
	}

	private boolean running(ServerLevel level) {
		return site(level) != null && Level1Places.get(level).thrown(worldPosition.getX(), worldPosition.getZ());
	}

	public void call(ServerLevel level) {
		if (!running(level)) {
			sound(level, Level1Blocks.LIFT_DENIED, 1.0F);
			return;
		}
		sound(level, Level1Blocks.LIFT_BELL, 1.0F);
		if (phase == Phase.IDLE) {
			doors(level, true);
			next(Phase.OPEN);
		}
	}

	public void tick(ServerLevel level) {
		if (level.getGameTime() % 20 == 0) {
			boolean run = running(level);
			BlockState s = getBlockState();
			if (s.getValue(ExpressCallBlock.POWERED) != run) level.setBlock(worldPosition, s.setValue(ExpressCallBlock.POWERED, run), Block.UPDATE_CLIENTS);
			panel(level);
		}
		if (phase == Phase.IDLE) return;
		timer++;
		switch (phase) {
			case OPEN -> {
				aboard = riders(level).isEmpty() ? 0 : aboard + 1;
				if (aboard >= BOARD_TICKS) {
					doors(level, false);
					next(Phase.CLOSING);
				} else if (aboard == 0 && timer > IDLE_CLOSE) {
					doors(level, false);
					next(Phase.IDLE);
				}
			}
			case CLOSING -> {
				if (timer >= CLOSE_TICKS) {
					soundAtCar(level, Level1Blocks.LIFT_DESCEND, 1.4F);
					next(Phase.DESCENDING);
				}
			}
			case DESCENDING -> {
				if (timer >= DESCEND_TICKS) {
					descents++;
					int gone = 0;
					for (ServerPlayer p : riders(level)) if (Levels.descend(p)) gone++;
					carried += gone;
					Backrooms.LOGGER.info("[level1] express lift at {} descended, {} carried", worldPosition.toShortString(), gone);
					if (!riders(level).isEmpty()) {
						soundAtCar(level, Level1Blocks.LIFT_STALL, 1.0F);
						doors(level, true);
						next(Phase.OPEN);
					} else {
						next(Phase.IDLE);
					}
				}
			}
			default -> {}
		}
	}

	/** The master panel's lamps follow the control room district's power. */
	private void panel(ServerLevel level) {
		Level1Landmarks.Site s = site(level);
		if (s == null) return;
		int[] at = s.xz(Level1Landmarks.PANEL_U, Level1Landmarks.OFFICE_V1 - 1);
		BlockPos p = new BlockPos(at[0], level1Floor(level, at) + Level1Landmarks.DECK_Y + 2, at[1]);
		if (!level.isLoaded(p)) return;
		BlockState st = level.getBlockState(p);
		if (!st.is(Level1PlaceBlocks.MASTER_PANEL)) return;
		boolean lit = st.getValue(MasterPanelBlock.THROWN) || Level1Power.get(level).powered(level, p.getX(), p.getZ());
		if (st.getValue(MasterPanelBlock.LIT) != lit) level.setBlock(p, st.setValue(MasterPanelBlock.LIT, lit), Block.UPDATE_CLIENTS);
	}

	private static int level1Floor(ServerLevel level, int[] at) {
		return Level1.layout(level).floorY(at[0], at[1]);
	}

	private void next(Phase p) {
		phase = p;
		timer = aboard = 0;
		setChanged();
	}

	public List<ServerPlayer> riders(ServerLevel level) {
		AABB car = car(level);
		return car == null ? List.of() : level.getPlayers(p -> p.isAlive() && !p.isSpectator() && car.contains(p.position()));
	}

	/** The car: its 3x3 floor, up to the deck. */
	public @Nullable AABB car(ServerLevel level) {
		Level1Landmarks.Site s = site(level);
		if (s == null) return null;
		int[] a = s.xz(Level1Landmarks.XLIFT_U0, Level1Landmarks.XLIFT_V0), b = s.xz(Level1Landmarks.XLIFT_U0 + 2, Level1Landmarks.XLIFT_V0 + 2);
		int floor = level1Floor(level, a);
		return new AABB(Math.min(a[0], b[0]), floor + 1, Math.min(a[1], b[1]), Math.max(a[0], b[0]) + 1, floor + Level1Landmarks.DECK_Y, Math.max(a[1], b[1]) + 1);
	}

	private void doors(ServerLevel level, boolean open) {
		Level1Landmarks.Site s = site(level);
		if (s == null) return;
		for (int u = 0; u < 3; u++) {
			int[] c = s.xz(Level1Landmarks.XLIFT_U0 + u, Level1Landmarks.XLIFT_V0 - 1);
			int floor = level1Floor(level, c);
			for (int y = 1; y <= 2; y++) {
				BlockPos p = new BlockPos(c[0], floor + y, c[1]);
				BlockState st = level.getBlockState(p);
				if (st.is(Level1PlaceBlocks.EXPRESS_DOOR) && st.getValue(ExpressDoorBlock.OPEN) != open)
					level.setBlock(p, st.setValue(ExpressDoorBlock.OPEN, open), Block.UPDATE_ALL);
			}
		}
		sound(level, Level1Blocks.LIFT_RATTLE, 0.7F);
	}

	private void sound(ServerLevel level, SoundEvent sound, float volume) {
		level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, volume, 1.15F);
	}

	private void soundAtCar(ServerLevel level, SoundEvent sound, float volume) {
		AABB car = car(level);
		if (car != null) level.playSound(null, BlockPos.containing(car.getCenter()), sound, SoundSource.BLOCKS, volume, 1.15F);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		phase = Phase.values()[Math.max(0, Math.min(3, input.getIntOr("phase", 0)))];
		timer = input.getIntOr("timer", 0);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("phase", phase.ordinal());
		output.putInt("timer", timer);
	}
}
