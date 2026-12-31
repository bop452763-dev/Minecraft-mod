package dev.warfare.client.particle;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.warfare.Warfare;
import dev.warfare.combat.GasProfile;
import dev.warfare.combat.SmokeProfile;
import java.util.Optional;
import net.fabricmc.fabric.api.client.particle.v1.FabricSpriteSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.particles.ParticleLimit;
import net.minecraft.util.RandomSource;

/** Large overlapping lobes, batched by Minecraft's existing translucent particle atlas. */
public class SmokeParticle extends SingleQuadParticle {
	private static final ParticleLimit CLOUD_LIMIT = new ParticleLimit(SmokeProfile.CLIENT_PARTICLE_BUDGET);
	private static final ParticleLimit TRAIL_LIMIT = new ParticleLimit(SmokeProfile.CLIENT_TRAIL_BUDGET);
	// Vanilla's non-OIT translucent particle pipeline writes depth. A nearly invisible,
	// newly born lobe would therefore punch a hole through older dense lobes behind it.
	// Reuse the vanilla shader/atlas and OIT path, but never let soft smoke write depth.
	public static final SingleQuadParticle.Layer CLOUD_LAYER = cloudLayer();

	private static SingleQuadParticle.Layer cloudLayer() {
		var builder = RenderPipeline.builder().withLocation(Warfare.id("pipeline/smoke"))
				.withVertexShader("core/particle").withFragmentShader("core/particle")
				.withVertexBinding(0, DefaultVertexFormat.PARTICLE)
				.withPrimitiveTopology(PrimitiveTopology.QUADS)
				.withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
				.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT));
		// Include the projection/globals inherited by vanilla, not just its local samplers.
		RenderPipelines.TRANSLUCENT_PARTICLE.getBindGroupLayouts().forEach(builder::withBindGroupLayout);
		return new SingleQuadParticle.Layer(true, TextureAtlas.LOCATION_PARTICLES, builder.build(),
				RenderPipelines.OIT_PARTICLE);
	}
	private final boolean cloud;
	/** Poison gas: coloured, spreading as GasProfile says instead of like smoke. */
	private final boolean gas;
	private final double centerX, centerY, centerZ;
	private final double offsetX, offsetY, offsetZ;
	private final double maximumRadius;
	private final int cloudAge;
	private final int duration;
	private final float size;
	private final float phase;

	protected SmokeParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd,
			boolean cloud, boolean core, boolean gas, TextureAtlasSprite sprite) {
		super(level, x, y, z, sprite);
		this.cloud = cloud;
		this.gas = gas;
		this.hasPhysics = false; // No per-puff block collision queries; clouds do not climb away from their screen.
		this.centerX = x;
		this.centerY = y;
		this.centerZ = z;
		this.cloudAge = cloud ? (int) xd : 0;
		this.duration = cloud ? (int) yd : 0;
		this.maximumRadius = cloud ? zd : 0;
		this.lifetime = cloud ? Math.min(SmokeProfile.PUFF_TICKS, this.duration - this.cloudAge)
				: 75 + this.random.nextInt(30);
		double angle = this.random.nextDouble() * Math.PI * 2;
		// Gas lies wider and lumpier than a smoke screen.
		double distance = Math.sqrt(this.random.nextDouble()) * (core ? 0.18 : gas ? 0.75 : 0.57);
		this.offsetX = Math.cos(angle) * distance;
		this.offsetZ = Math.sin(angle) * distance;
		this.offsetY = -0.10 + this.random.nextDouble() * 0.30;
		this.size = cloud ? (gas ? 0.27f : 0.36f) + this.random.nextFloat() * (gas ? 0.11f : 0.06f) : 0.09f;
		this.phase = this.random.nextFloat() * 6.283f;
		this.xd = cloud ? 0 : xd;
		this.yd = cloud ? 0 : 0.012 + Math.abs(yd) * 0.2;
		this.zd = cloud ? 0 : zd;
		float shade = cloud ? 0.66f + this.random.nextFloat() * 0.15f : 0.8f;
		if (gas) {
			// Darker and lighter, yellower and greener puffs, so that the cloud has some depth.
			float light = 0.5f + this.random.nextFloat() * 0.45f;
			this.setColor(light * (0.5f + this.random.nextFloat() * 0.35f), light, light * 0.16f);
		} else {
			this.setColor(shade, shade, shade);
		}
		this.alpha = 0;
		this.quadSize = 0;
		this.roll = this.oRoll = this.phase;
		if (cloud) {
			this.placeCloud();
			this.xo = this.x;
			this.yo = this.y;
			this.zo = this.z;
		}
	}

	private void placeCloud() {
		double radius = this.gas ? GasProfile.radius(this.cloudAge + this.age, this.duration, this.maximumRadius)
				: SmokeProfile.radius(this.cloudAge + this.age, this.duration, this.maximumRadius);
		double drift = Math.sin((this.cloudAge + this.age) * 0.012 + this.phase) * 0.015;
		this.setPos(this.centerX + (this.offsetX + drift) * radius,
				this.centerY + this.offsetY * radius, this.centerZ + (this.offsetZ - drift) * radius);
		this.quadSize = (float) radius * this.size * (0.8f + 0.2f * (float) SmokeProfile.smooth(this.age / 24.0));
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
		float in = (float) SmokeProfile.smooth(this.age / 20.0);
		float out = (float) SmokeProfile.smooth((this.lifetime - this.age) / 40.0);
		if (this.cloud) {
			this.placeCloud();
			// Gas is much thinner than a smoke screen: from inside, shapes still show through it.
			this.alpha = in * out * (float) (this.gas ? 0.24 * GasProfile.density(this.cloudAge + this.age, this.duration)
					: 0.97 * SmokeProfile.envelope(this.cloudAge + this.age, this.duration));
		} else {
			this.move(this.xd, this.yd, this.zd);
			this.xd *= 0.96;
			this.zd *= 0.96;
			this.quadSize = this.size * (1 + 2f * this.age / this.lifetime);
			this.alpha = 0.48f * in * out;
		}
		this.oRoll = this.roll;
		this.roll += 0.001f;
	}

	@Override
	public Optional<ParticleLimit> getParticleLimit() {
		// Native admission/counting also handles particle eviction, clears and dimension changes.
		return Optional.of(this.cloud ? CLOUD_LIMIT : TRAIL_LIMIT);
	}

	@Override
	protected SingleQuadParticle.Layer getLayer() {
		return CLOUD_LAYER;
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
			if (!this.thick) {
				return new SmokeParticle(level, x, y, z, xd, yd, zd, false, false, false, this.sprites.get(random));
			}
			return lobes(this.sprites, false, level, x, y, z, xd, yd, zd, random);
		}
	}

	/** The same lobes in green for a cloud of poison gas. */
	public static class GasProvider implements ParticleProvider<SimpleParticleType> {
		private final FabricSpriteSet sprites;

		public GasProvider(FabricSpriteSet sprites) {
			this.sprites = sprites;
		}

		@Override
		public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
				double xd, double yd, double zd, RandomSource random) {
			return lobes(this.sprites, true, level, x, y, z, xd, yd, zd, random);
		}
	}

	/** One packet of a cloud (its age, duration and radius) becomes a few overlapping puffs. */
	private static Particle lobes(FabricSpriteSet sprites, boolean gas, ClientLevel level, double x, double y, double z,
			double age, double duration, double radius, RandomSource random) {
		if (duration <= age || radius <= 0) return null;
		Particle first = null;
		for (int i = 0; i < SmokeProfile.PUFFS_PER_EMISSION; i++) {
			Particle puff = new SmokeParticle(level, x, y, z, age, duration, radius, true, i == 0, gas, sprites.get(random));
			if (first == null) first = puff;
			else Minecraft.getInstance().particleEngine.add(puff);
		}
		return first;
	}
}
