package dev.warfare.combat;

import dev.warfare.entity.RocketEntity;
import dev.warfare.entity.SoldierEntity;
import dev.warfare.item.GunSpec;
import dev.warfare.net.Net;
import dev.warfare.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Server side shooting: instant bullets, rockets, sounds and effect packets. */
public final class Ballistics {
	public static void fire(ServerLevel level, LivingEntity shooter, GunSpec spec, Vec3 direction,
			float spread, float damageScale, boolean aiming) {
		RandomSource random = level.getRandom();
		Vec3 eye = shooter.getEyePosition();
		Vec3 muzzle = muzzle(eye, direction, aiming);

		level.playSound(null, shooter.getX(), shooter.getY(), shooter.getZ(), ModSounds.shot(spec.sound),
				shooter instanceof Player ? SoundSource.PLAYERS : SoundSource.HOSTILE, 5f, 0.95f + random.nextFloat() * 0.1f);
		Heat.add(level, shooter, spec);
		Net.muzzle(level, shooter, muzzle);

		if (spec == GunSpec.RPG7 || spec == GunSpec.M32) {
			boolean rocket = spec == GunSpec.RPG7;
			Vec3 velocity = spread(direction, spread, random).scale(rocket ? 2.2 : 1.5);
			level.addFreshEntity(RocketEntity.create(level, shooter, eye.add(direction.scale(0.8)), velocity, rocket));
			return;
		}
		for (int i = 0; i < spec.pellets; i++) {
			float pelletSpread = spec.pellets > 1 ? spread + 2.5f : spread;
			bullet(level, shooter, spec, eye, muzzle, spread(direction, pelletSpread, random), damageScale);
		}
	}

	public static Vec3 muzzle(Vec3 eye, Vec3 direction, boolean aiming) {
		Vec3 right = direction.cross(new Vec3(0, 1, 0));
		right = right.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : right.normalize();
		Vec3 up = right.cross(direction).normalize();
		return eye.add(direction.scale(0.9)).add(right.scale(aiming ? 0 : 0.22)).add(up.scale(aiming ? -0.09 : -0.16));
	}

	public static Vec3 spread(Vec3 direction, float degrees, RandomSource random) {
		double amount = Math.tan(Math.toRadians(degrees)) * 0.6;
		return direction.normalize().add(random.nextGaussian() * amount, random.nextGaussian() * amount,
				random.nextGaussian() * amount).normalize();
	}

	private static void bullet(ServerLevel level, LivingEntity shooter, GunSpec spec, Vec3 start, Vec3 muzzle,
			Vec3 direction, float damageScale) {
		Vec3 end = start.add(direction.scale(spec.range));
		BlockHitResult block = level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shooter));
		Vec3 stop = block.getType() == HitResult.Type.MISS ? end : block.getLocation();

		LivingEntity victim = null;
		Vec3 victimPoint = null;
		double best = start.distanceToSqr(stop);
		for (var entity : level.getEntities(shooter, new AABB(start, stop).inflate(1.0),
				e -> e instanceof LivingEntity living && living.isAlive() && !living.isSpectator() && !friendly(shooter, living))) {
			var hit = entity.getBoundingBox().inflate(0.12).clip(start, stop);
			if (hit.isPresent() && start.distanceToSqr(hit.get()) < best) {
				best = start.distanceToSqr(hit.get());
				victim = (LivingEntity) entity;
				victimPoint = hit.get();
			}
		}

		if (victim != null) {
			boolean head = victimPoint.y > victim.getEyeY() - 0.22;
			float damage = Combat.bulletDamage(victim, spec.damage * damageScale, head);
			// Far shots lose some energy.
			double distance = Math.sqrt(best) / spec.range;
			if (distance > 0.6) damage *= (float) (1.0 - (distance - 0.6) * 0.6);
			victim.hurtServer(level, Combat.source(level, Combat.BULLET, shooter), damage);
			Net.impact(level, muzzle, victimPoint, direction.scale(-1), BlockPos.containing(victimPoint), true);
			return;
		}
		if (block.getType() == HitResult.Type.MISS) {
			Net.impact(level, muzzle, end, Vec3.ZERO, BlockPos.containing(end), false);
			return;
		}

		BlockPos pos = block.getBlockPos();
		BlockState state = level.getBlockState(pos);
		SoundType sound = state.getSoundType();
		Net.impact(level, muzzle, block.getLocation(), Vec3.atLowerCornerOf(block.getDirection().getUnitVec3i()), pos, false);
		level.playSound(null, block.getLocation().x, block.getLocation().y, block.getLocation().z, sound.getBreakSound(),
				SoundSource.BLOCKS, 0.7f, 1.4f);
		// Bullets of players shatter glass.
		if (sound == SoundType.GLASS && shooter instanceof ServerPlayer player && player.getAbilities().mayBuild) {
			level.destroyBlock(pos, false, shooter, 32);
		}
		if ((sound == SoundType.METAL || sound == SoundType.STONE) && level.getRandom().nextFloat() < 0.25f) {
			level.playSound(null, pos.getX(), pos.getY(), pos.getZ(), ModSounds.RICOCHET, SoundSource.BLOCKS, 1f,
					0.8f + level.getRandom().nextFloat() * 0.5f);
		}
	}

	/** Soldiers never hit their own side; allies also never hit players. */
	public static boolean friendly(LivingEntity shooter, LivingEntity target) {
		if (!(shooter instanceof SoldierEntity soldier)) return false;
		if (target instanceof SoldierEntity other) return soldier.isAlly() == other.isAlly();
		return soldier.isAlly() && target instanceof Player;
	}
}
