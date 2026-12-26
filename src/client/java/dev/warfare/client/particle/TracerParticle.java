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

/** A short glowing streak that flies along the path of a bullet until it meets a block. */
public class TracerParticle extends SingleQuadParticle {
	protected TracerParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz,
			TextureAtlasSprite sprite, float size) {
		super(level, x, y, z, sprite);
		this.xd = dx * 6;
		this.yd = dy * 6;
		this.zd = dz * 6;
		this.hasPhysics = false;
		this.lifetime = 12;
		this.quadSize = size;
	}

	@Override
	public void tick() {
		this.xo = this.x;
		this.yo = this.y;
		this.zo = this.z;
		if (++this.age >= this.lifetime
				|| !this.level.getBlockState(BlockPos.containing(this.x, this.y, this.z)).getCollisionShape(this.level,
						BlockPos.containing(this.x, this.y, this.z)).isEmpty()) {
			this.remove();
			return;
		}
		this.setPos(this.x + this.xd, this.y + this.yd, this.z + this.zd);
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

		private final float size;

		public Provider(FabricSpriteSet sprites) {
			this(sprites, 0.035f);
		}

		public Provider(FabricSpriteSet sprites, float size) {
			this.sprites = sprites;
			this.size = size;
		}

		@Override
		public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
				double dx, double dy, double dz, RandomSource random) {
			return new TracerParticle(level, x, y, z, dx, dy, dz, this.sprites.get(random), this.size);
		}
	}
}
