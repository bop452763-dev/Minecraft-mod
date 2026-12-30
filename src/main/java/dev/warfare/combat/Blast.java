package dev.warfare.combat;

import dev.warfare.entity.DeviceEntity;
import dev.warfare.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Fragmentation blast: hurts living things, never destroys blocks. */
public final class Blast {
	public static void explode(ServerLevel level, Vec3 center, Entity attacker, float maxDamage, double radius) {
		// Two layers: the crack close by and the rumble that carries much further.
		float pitch = 0.9f + level.getRandom().nextFloat() * 0.2f;
		level.playSound(null, center.x, center.y, center.z, ModSounds.EXPLOSION, SoundSource.BLOCKS, 1f, pitch);
		level.playSound(null, center.x, center.y, center.z, ModSounds.EXPLOSION_FAR, SoundSource.BLOCKS, 1f, pitch);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y + 0.2, center.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.CRIT, center.x, center.y + 0.3, center.z, 60, 0.4, 0.3, 0.4, 0.9);
		Smoke.addBlast(level, center.add(0, 1.7, 0));
		for (Entity entity : level.getEntities((Entity) null, new AABB(center, center).inflate(radius),
				e -> e instanceof LivingEntity living && living.isAlive() && !living.isSpectator())) {
			LivingEntity living = (LivingEntity) entity;
			Vec3 body = living.position().add(0, living.getBbHeight() * 0.5, 0);
			double distance = body.distanceTo(center);
			if (distance > radius) continue;
			Vec3 from = center.add(0, 0.25, 0);
			boolean covered = level.clip(new ClipContext(from, body, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, living))
					.getType() != HitResult.Type.MISS
					&& level.clip(new ClipContext(from, living.getEyePosition(), ClipContext.Block.COLLIDER,
							ClipContext.Fluid.NONE, living)).getType() != HitResult.Type.MISS;
			if (covered) continue;
			float damage = Combat.blastDamage(living, (float) (maxDamage * (1.0 - distance / (radius + 1))));
			living.hurtServer(level, Combat.source(level, Combat.SHRAPNEL, attacker), damage);
			Vec3 push = body.subtract(center).normalize().scale(0.8 * (1.0 - distance / (radius + 1)));
			living.push(push.x, push.y * 0.5 + 0.1, push.z);
			living.syncVelocity = true;
		}
		// Other mines and charges close by go off as well.
		for (Entity entity : level.getEntities((Entity) null, new AABB(center, center).inflate(radius * 0.7),
				e -> e instanceof DeviceEntity && !e.isRemoved())) {
			if (entity.position().distanceTo(center) <= radius * 0.7) ((DeviceEntity) entity).chain();
		}
	}
}
