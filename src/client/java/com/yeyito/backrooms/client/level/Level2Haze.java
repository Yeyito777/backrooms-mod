package com.yeyito.backrooms.client.level;

import com.yeyito.backrooms.block.level2.Level2WorldBlocks;
import com.yeyito.backrooms.world.Level2;
import com.yeyito.backrooms.world.Level2Layout;
import com.yeyito.backrooms.world.Level2Layout.Region;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;

/**
 * What hangs in Level 2's air, by region, around the player: steam clouds under the Steam galleries' ceilings and
 * white wisps below them, ash sifting down in the Furnace works, drips off the ceiling in the Flooded sumps, frost
 * falling and the player's breath in the Cold mains. Thicker deeper into the region.
 */
public final class Level2Haze {
	private Level2Haze() {}

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(Level2Haze::tick);
		ParticleProviderRegistry.getInstance().register(Level2WorldBlocks.STEAM_HAZE,
				sprites -> (type, level, x, y, z, xd, yd, zd, random) -> new SteamHazeParticle(level, x, y, z, xd, yd, zd, sprites.get(random)));
	}

	/**
	 * The galleries' haze: soft pale puffs (SteamHazeParticle) that hang under the ceiling and drift for ~15 s, never
	 * started within 5 blocks of the player, so the far end of a gallery goes milky while the floor stays clear.
	 */
	private static void steamClouds(Minecraft mc, Level2Layout l, RandomSource r, int px, int pz, double w) {
		for (int i = 0; i < 2; i++) {
			if (r.nextFloat() >= w * 0.45) continue;
			int x = px + r.nextInt(33) - 16, z = pz + r.nextInt(33) - 16;
			if (Math.abs(x - px) + Math.abs(z - pz) < 5) continue;
			if (l.cell(x, z) != Level2Layout.Cell.TUNNEL || l.region(x, z) != Region.STEAM_GALLERIES) continue;
			int floor = l.floorY(x, z), ceiling = l.ceilingY(x, z);
			if (ceiling - floor < 3) continue;
			double y = Math.max(floor + 2.4, ceiling - 0.8 - r.nextDouble() * (ceiling - floor - 2.4));
			if (!mc.level.getBlockState(BlockPos.containing(x, y, z)).isAir()) continue;
			mc.level.addParticle(Level2WorldBlocks.STEAM_HAZE, x + r.nextDouble(), y, z + r.nextDouble(),
					(r.nextDouble() - 0.5) * 0.008, (r.nextDouble() - 0.5) * 0.002, (r.nextDouble() - 0.5) * 0.008);
		}
	}

	/** Cold mains: the player's breath shows, a small puff every few seconds (oftener when out of breath). */
	private static void breath(Minecraft mc, RandomSource r, double w) {
		if (w < 0.5 || mc.player.isUnderWater()) return;
		int every = mc.player.isSprinting() ? 30 : 70;
		if (mc.player.tickCount % every != 0) return;
		var eye = mc.player.getEyePosition();
		var look = mc.player.getLookAngle();
		for (int i = 0; i < 5; i++) {
			mc.level.addParticle(ParticleTypes.WHITE_SMOKE, eye.x + look.x * 0.45, eye.y - 0.2 + look.y * 0.45, eye.z + look.z * 0.45,
					look.x * 0.03 + (r.nextDouble() - 0.5) * 0.01, 0.004, look.z * 0.03 + (r.nextDouble() - 0.5) * 0.01);
		}
	}

	private static void tick(Minecraft mc) {
		if (mc.level == null || mc.player == null || mc.isPaused() || !mc.level.dimension().equals(Level2.LEVEL)) return;
		Level2Layout l = Level2.layout(mc.level);
		if (l == null) return;
		RandomSource r = mc.level.getRandom();
		int px = mc.player.getBlockX(), pz = mc.player.getBlockZ();
		Region region = l.region(px, pz);
		double w = l.regionWeight(px, pz);
		if (region == Region.STEAM_GALLERIES) steamClouds(mc, l, r, px, pz, w);
		if (region == Region.COLD_MAINS) breath(mc, r, w);
		int tries = switch (region) {
			case STEAM_GALLERIES -> r.nextFloat() < w * 0.5 ? 1 : 0;
			case COLD_MAINS -> r.nextFloat() < w * 0.6 ? 1 : 0;
			case FURNACE_WORKS -> (int) Math.round(w * 2);
			case FLOODED_SUMPS -> r.nextFloat() < w * 0.5 ? 1 : 0;
			default -> 0;
		};
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int i = 0; i < tries; i++) {
			int x = px + r.nextInt(25) - 12, z = pz + r.nextInt(25) - 12;
			if (l.cell(x, z) != Level2Layout.Cell.TUNNEL || l.region(x, z) != region) continue;
			int floor = l.floorY(x, z), ceiling = l.ceilingY(x, z);
			if (ceiling - floor < 3) continue;
			switch (region) {
				case STEAM_GALLERIES -> {
					double y = floor + 2 + r.nextDouble() * (ceiling - floor - 2);
					if (!mc.level.getBlockState(pos.set(x, (int) y, z)).isAir()) continue;
					mc.level.addParticle(ParticleTypes.WHITE_SMOKE, x + r.nextDouble(), y, z + r.nextDouble(),
							(r.nextDouble() - 0.5) * 0.01, 0.004 + r.nextDouble() * 0.006, (r.nextDouble() - 0.5) * 0.01);
				}
				case FURNACE_WORKS -> {
					double y = ceiling - 0.2;
					mc.level.addParticle(ParticleTypes.ASH, x + r.nextDouble(), y, z + r.nextDouble(), 0, -0.01, 0);
				}
				case FLOODED_SUMPS -> mc.level.addParticle(ParticleTypes.FALLING_WATER, x + r.nextDouble(), ceiling - 0.05, z + r.nextDouble(), 0, 0, 0);
				case COLD_MAINS -> mc.level.addParticle(ParticleTypes.SNOWFLAKE, x + r.nextDouble(), ceiling - 0.1, z + r.nextDouble(),
						(r.nextDouble() - 0.5) * 0.01, -0.01, (r.nextDouble() - 0.5) * 0.01);
				default -> {}
			}
		}
	}
}
