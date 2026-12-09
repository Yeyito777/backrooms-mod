package com.yeyito.backrooms.client.level;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.Mth;

/**
 * One puff of the Steam galleries' haze: a big soft round sprite, pale and faint, that drifts for ~15 s. It fades in and
 * out, fades away as the camera comes within a few blocks (so it is never a flat sheet across the view), and is lit
 * the same everywhere, so the warm bulbs don't stain it. The particle shader discards fragments under 10% opacity, so
 * fading shrinks the puff's disc rather than thinning it; its grey sits near the tunnel's own brightness so that cut
 * edge barely shows and only the overlapping middles read as haze.
 */
public final class SteamHazeParticle extends SingleQuadParticle {
	/** Peak opacity: the particle shader discards under 0.1, so this sets how wide the soft disc shows. */
	private static final float PEAK = 0.5F;
	/** Camera distances: gone inside NEAR, whole beyond FAR. */
	private static final double NEAR = 2.5, FAR = 5.0;
	private static final int LIGHT = 0x00F000F0; // full light: the colour below sets how bright it reads

	SteamHazeParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, TextureAtlasSprite sprite) {
		super(level, x, y, z, 0, 0, 0, sprite);
		this.xd = xd;
		this.yd = yd;
		this.zd = zd;
		this.hasPhysics = false;
		this.gravity = 0;
		this.friction = 1;
		this.lifetime = 260 + this.random.nextInt(120);
		this.quadSize = 1.4F + this.random.nextFloat() * 0.9F;
		this.roll = this.oRoll = 0;
		float g = 0.36F + this.random.nextFloat() * 0.04F;
		setColor(g, g + 0.02F, g + 0.04F);
		setAlpha(0);
	}

	@Override
	public void tick() {
		super.tick();
	}

	@Override
	public void extract(QuadParticleRenderState state, Camera camera, float partial) {
		float t = this.age + partial;
		float life = Math.min(1, Math.min(t / 60F, (this.lifetime - t) / 80F));
		double dx = Mth.lerp(partial, this.xo, this.x) - camera.position().x, dy = Mth.lerp(partial, this.yo, this.y) - camera.position().y,
				dz = Mth.lerp(partial, this.zo, this.z) - camera.position().z;
		double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
		float near = (float) Mth.clamp((d - NEAR) / (FAR - NEAR), 0, 1);
		this.alpha = PEAK * Math.max(0, life) * near;
		if (this.alpha <= 0.003F) return;
		super.extract(state, camera, partial);
	}

	@Override
	protected int getLightCoords(float partial) {
		return LIGHT;
	}

	@Override
	protected Layer getLayer() {
		return Layer.TRANSLUCENT;
	}
}
