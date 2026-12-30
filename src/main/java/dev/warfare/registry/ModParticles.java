package dev.warfare.registry;

import dev.warfare.Warfare;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;

public final class ModParticles {
	public static final SimpleParticleType BULLET_HOLE = register("bullet_hole");
	public static final SimpleParticleType MUZZLE_FLASH = register("muzzle_flash");
	public static final SimpleParticleType TRACER = register("tracer");
	public static final SimpleParticleType SMOKE_CLOUD = register("smoke_cloud");
	public static final SimpleParticleType GAS_CLOUD = register("gas_cloud");
	public static final SimpleParticleType GUN_SMOKE = register("gun_smoke");

	public static final SimpleParticleType TRACER_RED = register("tracer_red");
	public static final SimpleParticleType BLOOD = register("blood");
	public static final SimpleParticleType BLOOD_SPLAT = register("blood_splat");
	public static final SimpleParticleType LASER_RED = register("laser_red");
	public static final SimpleParticleType LASER_GREEN = register("laser_green");
	public static final SimpleParticleType LASER_BLUE = register("laser_blue");

	private static SimpleParticleType register(String name) {
		return Registry.register(BuiltInRegistries.PARTICLE_TYPE, Warfare.id(name), FabricParticleTypes.simple(true));
	}

	public static void init() {
	}
}
