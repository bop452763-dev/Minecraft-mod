package dev.warfare.client.particle;

import dev.warfare.registry.ModParticles;
import net.fabricmc.fabric.api.client.particle.v1.FabricSpriteSet;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;

/** A drop of blood that falls and leaves a splash where it lands. */
public class BloodParticle extends SingleQuadParticle {
	protected BloodParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd,
			TextureAtlasSprite sprite) {
		super(level, x, y, z, sprite);
		this.xd = xd;
		this.yd = yd;
		this.zd = zd;
		this.lifetime = 30 + this.random.nextInt(20);
		this.quadSize = 0.035f + this.random.nextFloat() * 0.035f;
		this.roll = this.oRoll = this.random.nextFloat() * 6.283f;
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
		this.yd -= 0.035;
		double falling = this.yd;
		double before = this.y;
		this.move(this.xd, this.yd, this.zd);
		this.xd *= 0.94;
		this.zd *= 0.94;
		// Stopped short on the way down: that is the ground.
		if (falling < 0 && this.y - before > falling + 1e-4) {
			if (this.random.nextInt(3) == 0) {
				this.level.addParticle(ModParticles.BLOOD_SPLAT, this.x, this.y + 0.004 + this.random.nextFloat() * 0.004,
						this.z, 0, 1, 0);
			}
			this.remove();
		}
	}

	@Override
	protected SingleQuadParticle.Layer getLayer() {
		return SingleQuadParticle.Layer.TRANSLUCENT;
	}

	public static class Provider implements ParticleProvider<SimpleParticleType> {
		private final FabricSpriteSet sprites;

		public Provider(FabricSpriteSet sprites) {
			this.sprites = sprites;
		}

		@Override
		public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
				double xd, double yd, double zd, RandomSource random) {
			return new BloodParticle(level, x, y, z, xd, yd, zd, this.sprites.get(random));
		}
	}
}
