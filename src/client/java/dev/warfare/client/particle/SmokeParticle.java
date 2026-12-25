package dev.warfare.client.particle;

import net.fabricmc.fabric.api.client.particle.v1.FabricSpriteSet;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;

/** Thick clouds of a smoke grenade, or thin smoke of a hot barrel. */
public class SmokeParticle extends SingleQuadParticle {
	private final float peak;

	protected SmokeParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd,
			boolean thick, TextureAtlasSprite sprite) {
		super(level, x, y, z, sprite);
		this.hasPhysics = thick;
		this.xd = xd;
		this.yd = thick ? yd * 0.3 : 0.02;
		this.zd = zd;
		this.lifetime = thick ? 90 + this.random.nextInt(40) : 25 + this.random.nextInt(15);
		this.quadSize = thick ? 1.1f + this.random.nextFloat() * 0.6f : 0.07f;
		this.peak = thick ? 0.93f : 0.4f;
		float shade = thick ? 0.62f + this.random.nextFloat() * 0.2f : 0.8f;
		this.setColor(shade, shade, shade);
		this.alpha = 0;
		this.roll = this.oRoll = this.random.nextFloat() * 6.283f;
		if (thick) {
			// A cloud that starts inside the ground would be drawn black, so lift it out.
			double lifted = y;
			while (lifted < y + 3 && !level.getBlockState(BlockPos.containing(x, lifted - 0.3, z)).isAir()) lifted += 0.5;
			this.setPos(x, lifted, z);
			this.yo = lifted;
		}
	}

	@Override
	public void tick() {
		this.xo = this.x;
		this.yo = this.y;
		this.zo = this.z;
		if (++this.age >= this.lifetime) {
			this.remove();
			return;
		}
		this.move(this.xd, this.yd, this.zd);
		this.xd *= 0.96;
		this.zd *= 0.96;
		this.quadSize *= this.peak > 0.5f ? 1.003f : 1.04f;
		float in = Math.min(1f, this.age / 8f);
		float out = Math.min(1f, (this.lifetime - this.age) / (this.lifetime * 0.35f));
		this.alpha = this.peak * in * out;
	}

	@Override
	protected SingleQuadParticle.Layer getLayer() {
		return SingleQuadParticle.Layer.TRANSLUCENT;
	}

	public static class Provider implements ParticleProvider<SimpleParticleType> {
		private final FabricSpriteSet sprites;
		private final boolean thick;

		public Provider(FabricSpriteSet sprites, boolean thick) {
			this.sprites = sprites;
			this.thick = thick;
		}

		@Override
		public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
				double xd, double yd, double zd, RandomSource random) {
			return new SmokeParticle(level, x, y, z, xd, yd, zd, this.thick, this.sprites.get(random));
		}
	}
}
