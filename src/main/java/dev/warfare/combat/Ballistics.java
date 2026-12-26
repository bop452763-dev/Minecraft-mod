package dev.warfare.combat;

import dev.warfare.entity.RocketEntity;
import dev.warfare.entity.SoldierEntity;
import dev.warfare.item.AmmoKind;
import dev.warfare.item.GunSpec;
import dev.warfare.item.Loadout;
import dev.warfare.net.Net;
import dev.warfare.registry.ModSounds;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Server side shooting: instant bullets, rockets, sounds and effect packets. */
public final class Ballistics {
	public static void fire(ServerLevel level, LivingEntity shooter, Loadout loadout, Vec3 direction,
			float spread, float damageScale, boolean aiming) {
		GunSpec spec = loadout.gun;
		RandomSource random = level.getRandom();
		Vec3 eye = shooter.getEyePosition();
		Vec3 muzzle = muzzle(eye, direction, aiming);

		Heat.add(level, shooter, spec);
		// Every client builds the sound of the shot itself, from how far away and in what surroundings it was fired.
		Net.muzzle(level, shooter, loadout, muzzle);

		if (spec == GunSpec.RPG7 || spec == GunSpec.M32) {
			boolean rocket = spec == GunSpec.RPG7;
			Vec3 velocity = spread(direction, spread, random).scale(rocket ? 2.2 : 1.5);
			level.addFreshEntity(RocketEntity.create(level, shooter, eye.add(direction.scale(0.8)), velocity, rocket));
			return;
		}
		for (int i = 0; i < loadout.pellets; i++) {
			float pelletSpread = loadout.pellets > 1 ? spread + 2.5f : spread;
			bullet(level, shooter, loadout, eye, muzzle, spread(direction, pelletSpread, random), damageScale);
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

	private record Hit(LivingEntity victim, Vec3 point, double distance) {
	}

	private static void bullet(ServerLevel level, LivingEntity shooter, Loadout loadout, Vec3 start, Vec3 muzzle,
			Vec3 direction, float damageScale) {
		AmmoKind kind = loadout.ammo;
		Vec3 end = start.add(direction.scale(loadout.range));
		BlockHitResult block = level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shooter));
		Vec3 stop = block.getType() == HitResult.Type.MISS ? end : block.getLocation();

		List<Hit> hits = new ArrayList<>();
		for (var entity : level.getEntities(shooter, new AABB(start, stop).inflate(1.0),
				e -> e instanceof LivingEntity living && living.isAlive() && !living.isSpectator() && !friendly(shooter, living))) {
			var hit = entity.getBoundingBox().inflate(0.12).clip(start, stop);
			if (hit.isPresent()) hits.add(new Hit((LivingEntity) entity, hit.get(), Math.sqrt(start.distanceToSqr(hit.get()))));
		}
		hits.sort(Comparator.comparingDouble(Hit::distance));

		boolean piercing = kind == AmmoKind.PIERCING;
		// Armor piercing rounds go on into whoever stands behind.
		int through = Math.min(hits.size(), piercing ? 2 : 1);
		for (int i = 0; i < through; i++) {
			Hit hit = hits.get(i);
			LivingEntity victim = hit.victim();
			boolean head = hit.point().y > victim.getEyeY() - 0.22;
			float damage = loadout.damage * damageScale * (i == 0 ? 1f : 0.6f);
			// Hollow points tear flesh and flatten on armor.
			if (kind == AmmoKind.HOLLOW) damage *= victim.getArmorValue() < 8 ? 1.4f : 0.7f;
			damage = Combat.bulletDamage(victim, damage, head, piercing);
			// Far shots lose some energy.
			double distance = hit.distance() / loadout.range;
			if (distance > 0.6) damage *= (float) (1.0 - (distance - 0.6) * 0.6);
			victim.hurtServer(level, Combat.source(level, piercing ? Combat.BULLET_AP : Combat.BULLET, shooter), damage);
			if (kind == AmmoKind.INCENDIARY) victim.igniteForSeconds(4f);
			if (kind == AmmoKind.TRACER) victim.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0, false, false));
			Gore.spray(level, victim, hit.point(), direction, kind == AmmoKind.HOLLOW ? 14 : loadout.pellets > 1 ? 3 : 8);
		}
		if (through > 0) {
			Hit last = hits.get(through - 1);
			Net.impact(level, muzzle, last.point(), direction.scale(-1), BlockPos.containing(last.point()), true, kind);
			return;
		}
		if (block.getType() == HitResult.Type.MISS) {
			Net.impact(level, muzzle, end, Vec3.ZERO, BlockPos.containing(end), false, kind);
			return;
		}

		BlockPos pos = block.getBlockPos();
		BlockState state = level.getBlockState(pos);
		SoundType sound = state.getSoundType();
		Net.impact(level, muzzle, block.getLocation(), Vec3.atLowerCornerOf(block.getDirection().getUnitVec3i()), pos, false, kind);
		level.playSound(null, block.getLocation().x, block.getLocation().y, block.getLocation().z, sound.getBreakSound(),
				SoundSource.BLOCKS, 0.7f, 1.4f);
		boolean mayBuild = shooter instanceof ServerPlayer player && player.getAbilities().mayBuild;
		// Bullets of players shatter glass.
		if (sound == SoundType.GLASS && mayBuild) level.destroyBlock(pos, false, shooter, 32);
		if (kind == AmmoKind.INCENDIARY && mayBuild && level.getRandom().nextFloat() < 0.3f) {
			BlockPos side = pos.relative(block.getDirection());
			if (BaseFireBlock.canBePlacedAt(level, side, block.getDirection())) {
				level.setBlockAndUpdate(side, BaseFireBlock.getState(level, side));
			}
		}
		if ((sound == SoundType.METAL || sound == SoundType.STONE) && level.getRandom().nextFloat() < 0.25f) {
			level.playSound(null, pos.getX(), pos.getY(), pos.getZ(), ModSounds.RICOCHET, SoundSource.BLOCKS, 1f,
					0.85f + level.getRandom().nextFloat() * 0.3f);
		}
	}

	/** Soldiers never hit their own side; allies also never hit players. */
	public static boolean friendly(LivingEntity shooter, LivingEntity target) {
		if (!(shooter instanceof SoldierEntity soldier)) return false;
		if (target instanceof SoldierEntity other) return soldier.isAlly() == other.isAlly();
		return soldier.isAlly() && target instanceof Player;
	}
}
