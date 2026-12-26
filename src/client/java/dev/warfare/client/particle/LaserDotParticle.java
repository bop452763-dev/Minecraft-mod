package dev.warfare.client.particle;

import net.fabricmc.fabric.api.client.particle.v1.FabricSpriteSet;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;

/** The glowing point of a laser sight; a new one is put down every tick. */
public class LaserDotParticle extends SingleQuadParticle {
	protected LaserDotParticle(ClientLevel level, double x, double y, double z, double size, TextureAtlasSprite sprite) {
		super(level, x, y, z, sprite);
		this.xd = this.yd = this.zd = 0;
		this.hasPhysics = false;
		this.lifetime = 1;
		this.quadSize = (float) size;
	}

	@Override
	protected int getLightCoords(float partial) {
		return 15728880;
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

		/** The first velocity argument is the size of the dot. */
		@Override
		public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
				double size, double unused, double unused2, RandomSource random) {
			return new LaserDotParticle(level, x, y, z, size, this.sprites.get(random));
		}
	}
}
