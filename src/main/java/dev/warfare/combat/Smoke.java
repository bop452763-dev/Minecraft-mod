package dev.warfare.combat;

import dev.warfare.registry.ModItems;
import dev.warfare.registry.ModParticles;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Server-owned clouds: one envelope drives the particle stream and, for smoke screens, soldiers' sight. */
public final class Smoke {
	public static final double RADIUS = SmokeProfile.SCREEN_RADIUS;

	private static final class Zone {
		ServerLevel level;
		Vec3 center;
		int duration;
		int age;
		double radius;
		boolean blocksSight;
		boolean toxic;
	}

	private static final List<Zone> ZONES = new ArrayList<>();

	public static void add(Level level, Vec3 center, int ticks) {
		add(level, center, ticks, RADIUS, true, false);
	}

	/** Purely visual cloud after an explosion: soldiers keep seeing through it. */
	public static void addBlast(Level level, Vec3 center) {
		add(level, center, SmokeProfile.BLAST_TICKS, SmokeProfile.BLAST_RADIUS, false, false);
	}

	/** A cloud of poison gas: it creeps outwards and harms whoever breathes it without a gas mask. */
	public static void addGas(Level level, Vec3 center, int ticks, double radius) {
		add(level, center, ticks, radius, false, true);
	}

	/** Whether this point lies inside a gas cloud. */
	public static boolean inGas(Level level, Vec3 point) {
		for (Zone zone : ZONES) {
			if (!zone.toxic || zone.level != level) continue;
			double radius = GasProfile.radius(zone.age, zone.duration, zone.radius);
			if (SmokeProfile.intersects(point.x, point.y, point.z, point.x, point.y, point.z,
					zone.center.x, zone.center.y, zone.center.z, radius)) return true;
		}
		return false;
	}

	private static void breathe(Zone zone) {
		double reach = GasProfile.radius(zone.age, zone.duration, zone.radius);
		if (reach <= 0) return;
		for (Entity entity : zone.level.getEntities((Entity) null, new AABB(zone.center, zone.center).inflate(reach),
				e -> e instanceof LivingEntity living && living.isAlive() && !living.isSpectator())) {
			LivingEntity living = (LivingEntity) entity;
			Vec3 face = living.getEyePosition();
			if (!SmokeProfile.intersects(face.x, face.y, face.z, face.x, face.y, face.z,
					zone.center.x, zone.center.y, zone.center.z, reach)) continue;
			if (living.getItemBySlot(EquipmentSlot.HEAD).getItem() == ModItems.GAS_MASK) continue;
			harm(living, MobEffects.POISON, 80, 0);
			harm(living, MobEffects.NAUSEA, 140, 0);
			harm(living, MobEffects.SLOWNESS, 60, 1);
			harm(living, MobEffects.WEAKNESS, 60, 0);
		}
	}

	/** With an icon but without swirls around the body, which would fill the view of the one poisoned. */
	private static void harm(LivingEntity living, Holder<MobEffect> effect, int ticks, int level) {
		living.addEffect(new MobEffectInstance(effect, ticks, level, false, false, true));
	}

	private static void add(Level level, Vec3 center, int ticks, double radius, boolean blocksSight, boolean toxic) {
		if (!(level instanceof ServerLevel server) || ticks <= 0 || radius <= 0) return;
		// Repeated sources at practically the same point share a stream, not layers of duplicates.
		// Never reset growth or reverse a cloud that has already started dissolving.
		for (Zone zone : ZONES) {
			if (zone.level == level && zone.radius == radius && zone.blocksSight == blocksSight
					&& zone.toxic == toxic && zone.age < zone.duration / 2
					&& zone.center.distanceToSqr(center) < 2.25) {
				zone.duration = Math.max(zone.duration, zone.age + ticks);
				return;
			}
		}
		Zone zone = new Zone();
		zone.level = server;
		zone.center = center;
		zone.duration = ticks;
		zone.radius = radius;
		zone.blocksSight = blocksSight;
		zone.toxic = toxic;
		ZONES.add(zone);
	}

	public static boolean blocks(Level level, Vec3 from, Vec3 to) {
		for (Zone zone : ZONES) {
			if (!zone.blocksSight || zone.level != level) continue;
			double radius = SmokeProfile.radius(zone.age, zone.duration, zone.radius);
			if (SmokeProfile.intersects(from.x, from.y, from.z, to.x, to.y, to.z,
					zone.center.x, zone.center.y, zone.center.z, radius)) return true;
		}
		return false;
	}

	public static void tick() {
		ZONES.removeIf(zone -> {
			if (zone.age % SmokeProfile.EMIT_INTERVAL == 0) {
				// count=0 preserves the three parameters instead of randomizing velocities.
				// One vanilla particle packet expands into three overlapping client-side lobes.
				// Periodic snapshots also cover players arriving after the cloud was created.
				// A large combat screen must not disappear at vanilla's 32-block particle range.
				// Bound the forced packets ourselves rather than broadcasting them out to 512 blocks.
				for (var player : zone.level.players()) {
					if (player.distanceToSqr(zone.center) > SmokeProfile.VIEW_DISTANCE * SmokeProfile.VIEW_DISTANCE) continue;
					zone.level.sendParticles(player, zone.toxic ? ModParticles.GAS_CLOUD : ModParticles.SMOKE_CLOUD, true, true,
							zone.center.x, zone.center.y, zone.center.z, 0,
							zone.age, zone.duration, zone.radius, 1);
				}
			}
			if (zone.toxic && zone.age % 10 == 0) breathe(zone);
			return ++zone.age >= zone.duration;
		});
	}

	public static void clear() {
		ZONES.clear();
	}
}
