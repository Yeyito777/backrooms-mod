package com.yeyito.backrooms.client.level;

import com.yeyito.backrooms.world.Level2;
import com.yeyito.backrooms.world.Level2Layout;
import com.yeyito.backrooms.world.Level2Layout.Region;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;

/**
 * What hangs in Level 2's air, by region, around the player: white steam haze drifting in the Steam galleries, ash
 * sifting down in the Furnace works, drips off the ceiling in the Flooded sumps. Thicker deeper into the region.
 */
public final class Level2Haze {
	private Level2Haze() {}

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(Level2Haze::tick);
	}

	private static void tick(Minecraft mc) {
		if (mc.level == null || mc.player == null || mc.isPaused() || !mc.level.dimension().equals(Level2.LEVEL)) return;
		Level2Layout l = Level2.layout(mc.level);
		if (l == null) return;
		RandomSource r = mc.level.getRandom();
		int px = mc.player.getBlockX(), pz = mc.player.getBlockZ();
		Region region = l.region(px, pz);
		double w = l.regionWeight(px, pz);
		int tries = switch (region) {
			case STEAM_GALLERIES -> (int) Math.round(w * 6);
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
				default -> {}
			}
		}
	}
}
