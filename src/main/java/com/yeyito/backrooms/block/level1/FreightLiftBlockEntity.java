package com.yeyito.backrooms.block.level1;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.world.Level1;
import com.yeyito.backrooms.world.Level1Layout;
import com.yeyito.backrooms.world.Level1Power;
import com.yeyito.backrooms.world.Level1Props;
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

/**
 * The freight lift's controller, in its call button. Call it (with the district powered) and the gate rattles open;
 * once someone has stood in the car for two seconds the gate slams shut, the motor winds up and the car drops, and
 * everyone in it goes one level deeper ({@link Levels#descend}). If nobody could go (no deeper level yet) the car
 * stalls and the gate opens again. An open gate with nobody inside closes again after half a minute.
 */
public class FreightLiftBlockEntity extends BlockEntity {
	public enum Phase { IDLE, OPEN, CLOSING, DESCENDING }

	/** Every descent the lift has tried, and how many players it took down (for QA). */
	public static int descents, carried;

	static final int BOARD_TICKS = 40, CLOSE_TICKS = 25, DESCEND_TICKS = 80, IDLE_CLOSE = 600;

	private Phase phase = Phase.IDLE;
	private int timer, aboard;

	public FreightLiftBlockEntity(BlockPos pos, BlockState state) {
		super(Level1Blocks.FREIGHT_LIFT, pos, state);
	}

	public Phase phase() { return phase; }

	/** The lift's district {dx, dz}, from where the button stands. */
	private int[] district() {
		return new int[] {Level1Layout.district(worldPosition.getX()), Level1Layout.district(worldPosition.getZ())};
	}

	private boolean powered(ServerLevel level) {
		int[] d = district();
		return level.dimension() == Level1.LEVEL && Level1Power.get(level).powered(level, worldPosition.getX(), worldPosition.getZ())
				&& Level1.layout(level).lift(d[0], d[1]);
	}

	/** Pressed. */
	public void call(ServerLevel level) {
		if (!powered(level)) {
			sound(level, Level1Blocks.LIFT_DENIED, 1.0F);
			return;
		}
		sound(level, Level1Blocks.LIFT_BELL, 1.0F);
		if (phase == Phase.IDLE) {
			gate(level, true);
			phase = Phase.OPEN;
			timer = aboard = 0;
			setChanged();
		}
	}

	public void tick(ServerLevel level) {
		if (level.getGameTime() % 20 == 0) {
			boolean p = powered(level);
			BlockState s = getBlockState();
			if (s.getValue(LiftCallBlock.POWERED) != p) level.setBlock(worldPosition, s.setValue(LiftCallBlock.POWERED, p), Block.UPDATE_CLIENTS);
			// A rider can disconnect mid-descent, then rejoin in the locked car after the lift
			// has gone idle. Include the half-block up to the lattice. Let them out even without
			// power, but only start a fresh boarding cycle if the call button would work.
			if (phase == Phase.IDLE && level.dimension() == Level1.LEVEL) {
				AABB inside = car(level).inflate(0.5, 0, 0.5);
				boolean occupied = level.players().stream().anyMatch(r -> r.isAlive() && !r.isSpectator() && inside.contains(r.position()));
				gate(level, occupied);
				if (occupied && p) next(Phase.OPEN);
			}
		}
		if (phase == Phase.IDLE) return;
		timer++;
		switch (phase) {
			case OPEN -> {
				aboard = riders(level).isEmpty() ? 0 : aboard + 1;
				if (aboard >= BOARD_TICKS) {
					gate(level, false);
					sound(level, Level1Blocks.LIFT_RATTLE, 1.0F);
					next(Phase.CLOSING);
				} else if (aboard == 0 && timer > IDLE_CLOSE) {
					gate(level, false);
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
					for (ServerPlayer p : riders(level)) {
						if (Levels.descend(p)) {
							gone++;
						}
					}
					carried += gone;
					Backrooms.LOGGER.info("[level1] freight lift at {} descended, {} carried", worldPosition.toShortString(), gone);
					if (!riders(level).isEmpty()) {
						soundAtCar(level, Level1Blocks.LIFT_STALL, 1.0F);
						gate(level, true);
						next(Phase.OPEN);
					} else {
						next(Phase.IDLE);
					}
				}
			}
			default -> {}
		}
	}

	private void next(Phase p) {
		phase = p;
		timer = aboard = 0;
		setChanged();
	}

	/** Players standing in the car (its 3x3 floor, up to its roof). */
	public List<ServerPlayer> riders(ServerLevel level) {
		AABB car = car(level);
		return level.getPlayers(p -> p.isAlive() && !p.isSpectator() && car.contains(p.position()));
	}

	public AABB car(ServerLevel level) {
		int[] d = district();
		int[] c = Level1Layout.liftCentre(d[0], d[1]);
		return new AABB(c[0] - 1, Level1Layout.FLOOR_Y + 1, c[1] - 1, c[0] + 2, Level1Layout.DOOR_TOP, c[1] + 2);
	}

	private void gate(ServerLevel level, boolean open) {
		int[] d = district();
		int[] c = Level1Layout.liftCentre(d[0], d[1]);
		int f = Level1.layout(level).liftFacing(d[0], d[1]);
		boolean changed = false;
		for (int u = -1; u <= 1; u++) {
			int[] r = Level1Props.liftXZ(f, u, 2);
			for (int y = 1; y <= 3; y++) {
				BlockPos p = new BlockPos(c[0] + r[0], y, c[1] + r[1]);
				BlockState s = level.getBlockState(p);
				if (s.getBlock() instanceof LiftGateBlock && s.getValue(LiftGateBlock.OPEN) != open) {
					level.setBlock(p, s.setValue(LiftGateBlock.OPEN, open), Block.UPDATE_ALL);
					changed = true;
				}
			}
		}
		if (open && changed) sound(level, Level1Blocks.LIFT_RATTLE, 1.0F);
	}

	private void sound(ServerLevel level, SoundEvent sound, float volume) {
		level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, volume, 1.0F);
	}

	private void soundAtCar(ServerLevel level, SoundEvent sound, float volume) {
		int[] d = district();
		int[] c = Level1Layout.liftCentre(d[0], d[1]);
		level.playSound(null, new BlockPos(c[0], 2, c[1]), sound, SoundSource.BLOCKS, volume, 1.0F);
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
