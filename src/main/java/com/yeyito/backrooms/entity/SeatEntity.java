package com.yeyito.backrooms.entity;

import com.yeyito.backrooms.block.level0.OfficeChairBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The invisible thing you sit on in a chair. It stands at the bottom centre of the chair's block, faces the way the
 * chair faces, and goes away as soon as nobody sits on it or the chair under it is gone. A player sitting on it when
 * they log out sits back down when they return, as in a boat, if the chair is still there.
 */
public class SeatEntity extends Entity {
	/** How far the head may turn from where the chair faces, as in a boat. */
	private static final float MAX_TURN = 105.0F;
	private boolean displaced;

	public SeatEntity(EntityType<? extends SeatEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	/** Sits the player down on the chair at pos (whose state is chair). Server side; false if it is taken. */
	public static boolean sit(ServerLevel level, BlockPos pos, BlockState chair, Player player) {
		if (occupied(level, pos, null)) return false;
		SeatEntity seat = new SeatEntity(BackroomsEntities.SEAT, level);
		float yaw = chair.getValue(OfficeChairBlock.FACING).toYRot();
		seat.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0.0F);
		level.addFreshEntity(seat);
		if (!player.startRiding(seat)) {
			seat.discard();
			return false;
		}
		return true;
	}

	private static boolean occupied(ServerLevel level, BlockPos pos, @Nullable SeatEntity except) {
		// These zero-height seats sit on the boundary of a block. Check the sitters directly,
		// including when a freshly loaded chunk's entity section isn't visible yet.
		for (Player p : level.players()) {
			if (p.getVehicle() instanceof SeatEntity seat && seat != except && seat.blockPosition().equals(pos)) return true;
		}
		return false;
	}

	@Override
	public void tick() {
		super.tick();
		if (level() instanceof ServerLevel && (displaced || !isVehicle() || !(level().getBlockState(blockPosition()).getBlock() instanceof OfficeChairBlock))) {
			ejectPassengers();
			discard();
		}
	}

	@Override
	protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
		return new Vec3(0.0, OfficeChairBlock.SEAT_HEIGHT, 0.0);
	}

	@Override
	protected void addPassenger(Entity passenger) {
		// Vanilla restores the saved vehicle on login without calling sit. Dismount after the join
		// finishes if someone has taken the chair in the meantime.
		if (level() instanceof ServerLevel server) displaced = occupied(server, blockPosition(), this);
		super.addPassenger(passenger);
		// Runs on both sides (the client when the passengers packet lands), so the sitter turns to face the desk.
		passenger.setYRot(getYRot());
		passenger.yRotO = getYRot();
		passenger.setYHeadRot(getYRot());
		if (passenger instanceof LivingEntity living) {
			living.setYBodyRot(getYRot());
			living.yBodyRotO = getYRot();
		}
	}

	@Override
	protected void positionRider(Entity passenger, MoveFunction moveFunction) {
		super.positionRider(passenger, moveFunction);
		passenger.setYBodyRot(getYRot());
	}

	@Override
	public void onPassengerTurned(Entity passenger) {
		passenger.setYBodyRot(getYRot());
		float delta = Mth.wrapDegrees(passenger.getYRot() - getYRot());
		float clamped = Mth.clamp(delta, -MAX_TURN, MAX_TURN);
		passenger.yRotO += clamped - delta;
		passenger.setYRot(passenger.getYRot() + clamped - delta);
		passenger.setYHeadRot(passenger.getYRot());
	}

	/** Stand up in front of the chair if there is room, else beside or behind it, else on top. */
	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
		Direction front = Direction.fromYRot(getYRot());
		BlockPos at = blockPosition();
		for (Direction d : new Direction[] {front, front.getClockWise(), front.getCounterClockWise(), front.getOpposite()}) {
			Vec3 spot = DismountHelper.findSafeDismountLocation(passenger.getType(), level(), at.relative(d), true);
			if (spot != null) return spot;
		}
		return super.getDismountLocationForPassenger(passenger);
	}

	@Override
	public boolean isIgnoringBlockTriggers() {
		return true;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		return false;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder entityData) {}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {}
}
