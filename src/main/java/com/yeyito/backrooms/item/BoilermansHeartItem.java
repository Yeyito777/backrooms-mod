package com.yeyito.backrooms.item;

import com.yeyito.backrooms.block.level2.CrackedJointBlock;
import com.yeyito.backrooms.block.level2.SteamPipeBlock;
import com.yeyito.backrooms.entity.Boilerman;
import com.yeyito.backrooms.entity.Level2Spawner;
import com.yeyito.backrooms.entity.Plumber;
import com.yeyito.backrooms.world.Level2Layout;
import com.yeyito.backrooms.world.Level2Pressure;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The Boilerman's Heart (its drop, mythical): a fist-sized furnace door, still warm, that beats. Pressed to the pipe
 * of a live line in Level 2 it takes the line's whole head of steam and you with it: you come out at the line's far
 * end (its valve or its inlet by the boiler room, whichever is farther from you). The cost is the line: it is left
 * dead and empty ({@link Level2Pressure}), its doors drop and its laggers fall, and the rush rings it from end to end
 * for anything listening on it ({@link Plumber#ring}). On a dead line it only knocks.
 */
public final class BoilermansHeartItem extends Item {
	/** Ticks between rides. */
	public static final int COOLDOWN = 200;
	/** How far short of the line's end node you come out (blocks along it). */
	static final double END_SHORT = 1.5;

	public BoilermansHeartItem(Item.Properties p) {
		super(p);
	}

	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		if (!(ctx.getLevel() instanceof ServerLevel level)) {
			BlockState st = ctx.getLevel().getBlockState(ctx.getClickedPos());
			return st.getBlock() instanceof SteamPipeBlock || st.getBlock() instanceof CrackedJointBlock ? InteractionResult.SUCCESS : InteractionResult.PASS;
		}
		if (!(ctx.getPlayer() instanceof ServerPlayer player)) return InteractionResult.PASS;
		Level2Layout.Sector[] s = new Level2Layout.Sector[1];
		int line = PlumbersWrenchItem.lineAt(level, ctx.getClickedPos(), s);
		if (line < 0) return InteractionResult.PASS;
		if (player.getCooldowns().isOnCooldown(ctx.getItemInHand())) return InteractionResult.FAIL;
		player.getCooldowns().addCooldown(ctx.getItemInHand(), 20);
		BlockPos pos = ctx.getClickedPos();
		Level2Pressure pr = Level2Pressure.get(level);
		Vec3 to = pr.live(s[0], line) && pr.pressure(s[0], line) >= Level2Pressure.LEAK_PRESSURE ? farEnd(level, s[0], line, player.position()) : null;
		if (to == null) {
			level.playSound(null, pos, Boilerman.HEARTBEAT, SoundSource.PLAYERS, 0.8F, 0.7F);
			return InteractionResult.SUCCESS;
		}
		ride(level, player, s[0], line, to);
		player.getCooldowns().addCooldown(ctx.getItemInHand(), COOLDOWN);
		return InteractionResult.SUCCESS;
	}

	/** Where the line's far end is from {@code from}: the end of its route (inlet or valve) farther along it; standing height. */
	public static @Nullable Vec3 farEnd(ServerLevel level, Level2Layout.Sector s, int line, Vec3 from) {
		int[][] r = Level2Layout.route(s, line);
		if (r == null || r.length < 2) return null;
		double along = Plumber.project(r, from.x, from.z, null), len = Plumber.length(r);
		// a step and a half short of the end node: clear of the valve wheel hanging over it
		double[] end = Plumber.at(r, along > len / 2 ? END_SHORT : len - END_SHORT);
		return new Vec3(end[0], Level2Spawner.floorY(level, (int) Math.floor(end[0]), (int) Math.floor(end[1])), end[1]);
	}

	/** Takes the player through the line to {@code to}; the line is left dead and empty and rings for its Plumber. */
	public static void ride(ServerLevel level, ServerPlayer player, Level2Layout.Sector s, int line, Vec3 to) {
		Vec3 from = player.position();
		level.playSound(null, from.x, from.y, from.z, Boilerman.RUSH, SoundSource.PLAYERS, 1.6F, 1.0F);
		level.sendParticles(ParticleTypes.CLOUD, from.x, from.y + 1, from.z, 40, 0.4, 0.8, 0.4, 0.15);
		player.teleportTo(level, to.x, to.y, to.z, java.util.Set.of(), player.getYRot(), player.getXRot(), true);
		player.fallDistance = 0;
		level.playSound(null, to.x, to.y, to.z, Boilerman.RUSH, SoundSource.PLAYERS, 1.6F, 0.85F);
		level.sendParticles(ParticleTypes.CLOUD, to.x, to.y + 1, to.z, 40, 0.4, 0.8, 0.4, 0.15);
		Level2Pressure.get(level).set(s, line, false, 0);
		Plumber.ring(level, s, line, player);
	}
}
