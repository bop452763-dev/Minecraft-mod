package dev.warfare.client.particle;

import net.fabricmc.fabric.api.client.particle.v1.FabricSpriteSet;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;

/** A stain on the ground, lying flat like a bullet hole but fading sooner. */
public class BloodSplatParticle extends BulletHoleParticle {
	protected BloodSplatParticle(ClientLevel level, double x, double y, double z, double nx, double ny, double nz,
			TextureAtlasSprite sprite) {
		super(level, x, y, z, nx, ny, nz, sprite);
		this.lifetime = 500 + this.random.nextInt(200);
		this.quadSize = 0.08f + this.random.nextFloat() * 0.12f;
	}

	public static class Provider implements ParticleProvider<SimpleParticleType> {
		private final FabricSpriteSet sprites;

		public Provider(FabricSpriteSet sprites) {
			this.sprites = sprites;
		}

		@Override
		public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
				double nx, double ny, double nz, RandomSource random) {
			return new BloodSplatParticle(level, x, y, z, nx, ny, nz, this.sprites.get(random));
		}
	}
}
