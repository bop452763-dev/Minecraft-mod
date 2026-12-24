package dev.warfare.client.particle;

import net.fabricmc.fabric.api.client.particle.v1.FabricSpriteSet;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;

public class MuzzleFlashParticle extends SingleQuadParticle {
	protected MuzzleFlashParticle(ClientLevel level, double x, double y, double z, TextureAtlasSprite sprite) {
		super(level, x, y, z, sprite);
		this.xd = this.yd = this.zd = 0;
		this.hasPhysics = false;
		this.lifetime = 1;
		this.quadSize = 0.09f + this.random.nextFloat() * 0.05f;
		this.roll = this.oRoll = this.random.nextFloat() * 6.283f;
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

		@Override
		public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
				double xd, double yd, double zd, RandomSource random) {
			return new MuzzleFlashParticle(level, x, y, z, this.sprites.get(random));
		}
	}
}
