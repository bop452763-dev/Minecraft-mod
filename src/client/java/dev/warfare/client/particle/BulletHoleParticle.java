package dev.warfare.client.particle;

import net.fabricmc.fabric.api.client.particle.v1.FabricSpriteSet;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Quaternionf;

/** A flat mark lying on the face of a block. It disappears with the block. */
public class BulletHoleParticle extends SingleQuadParticle {
	private final Quaternionf facing;
	private final BlockPos support;
	private final BlockState supportState;

	protected BulletHoleParticle(ClientLevel level, double x, double y, double z, double nx, double ny, double nz,
			TextureAtlasSprite sprite) {
		super(level, x, y, z, sprite);
		this.xd = this.yd = this.zd = 0;
		this.hasPhysics = false;
		this.lifetime = 900;
		this.quadSize = 0.055f + this.random.nextFloat() * 0.02f;
		this.facing = new Quaternionf().rotationTo(0, 0, 1, (float) nx, (float) ny, (float) nz)
				.rotateZ(this.random.nextFloat() * 6.283f);
		this.support = BlockPos.containing(x - nx * 0.05, y - ny * 0.05, z - nz * 0.05);
		this.supportState = level.getBlockState(this.support);
	}

	@Override
	public void tick() {
		this.xo = this.x;
		this.yo = this.y;
		this.zo = this.z;
		if (++this.age >= this.lifetime || this.level.getBlockState(this.support) != this.supportState) {
			this.remove();
			return;
		}
		int fade = this.lifetime - this.age;
		if (fade < 100) this.alpha = fade / 100f;
	}

	@Override
	public void extract(QuadParticleRenderState state, Camera camera, float partial) {
		this.extractRotatedQuad(state, camera, this.facing, partial);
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
				double nx, double ny, double nz, RandomSource random) {
			return new BulletHoleParticle(level, x, y, z, nx, ny, nz, this.sprites.get(random));
		}
	}
}
