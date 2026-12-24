package dev.warfare.combat;

import dev.warfare.item.GunSpec;
import dev.warfare.registry.ModParticles;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Long bursts heat the barrel, and a hot barrel smokes for a while. */
public final class Heat {
	private static final class Barrel {
		ServerLevel level;
		LivingEntity owner;
		float heat;
		int quiet;
		int age;
	}

	private static final Map<UUID, Barrel> BARRELS = new HashMap<>();

	public static void add(ServerLevel level, LivingEntity owner, GunSpec spec) {
		Barrel barrel = BARRELS.computeIfAbsent(owner.getUUID(), id -> new Barrel());
		barrel.level = level;
		barrel.owner = owner;
		barrel.quiet = 0;
		barrel.heat = Math.min(60f, barrel.heat + (spec.auto ? 1f : 2.5f));
	}

	public static void tick() {
		BARRELS.values().removeIf(barrel -> {
			barrel.quiet++;
			barrel.age++;
			if (barrel.quiet > 3) barrel.heat -= 0.3f;
			if (barrel.heat > 12f && barrel.quiet > 2 && barrel.age % 3 == 0 && barrel.owner.isAlive()) {
				Vec3 at = Ballistics.muzzle(barrel.owner.getEyePosition(), barrel.owner.getLookAngle(), false);
				barrel.level.sendParticles(ModParticles.GUN_SMOKE, at.x, at.y, at.z, 1, 0.02, 0.02, 0.02, 0.004);
			}
			return barrel.heat <= 0 || !barrel.owner.isAlive();
		});
	}

	public static void clear() {
		BARRELS.clear();
	}
}
