package dev.warfare.registry;

import dev.warfare.Warfare;
import dev.warfare.entity.DeviceEntity;
import dev.warfare.entity.DeviceKind;
import dev.warfare.entity.GrenadeEntity;
import dev.warfare.entity.RocketEntity;
import dev.warfare.entity.SoldierEntity;
import dev.warfare.entity.SoldierRole;
import dev.warfare.entity.TripwireEntity;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class ModEntities {
	public static final Map<SoldierRole, EntityType<SoldierEntity>> SOLDIERS = new EnumMap<>(SoldierRole.class);
	private static final Map<EntityType<?>, SoldierRole> ROLES = new HashMap<>();

	public static final EntityType<GrenadeEntity> FRAG = projectile("frag_grenade", GrenadeEntity::new, 0.25f);
	public static final EntityType<GrenadeEntity> SMOKE = projectile("smoke_grenade", GrenadeEntity::new, 0.25f);
	public static final EntityType<GrenadeEntity> MOLOTOV = projectile("molotov", GrenadeEntity::new, 0.25f);
	public static final EntityType<GrenadeEntity> GAS = projectile("gas_grenade", GrenadeEntity::new, 0.25f);
	public static final Map<DeviceKind, EntityType<DeviceEntity>> DEVICES = new EnumMap<>(DeviceKind.class);
	private static final Map<EntityType<?>, DeviceKind> KINDS = new HashMap<>();
	public static final EntityType<RocketEntity> ROCKET = projectile("rocket", RocketEntity::new, 0.3f);
	public static final EntityType<RocketEntity> SHELL_40MM = projectile("shell_40mm", RocketEntity::new, 0.25f);
	public static final EntityType<TripwireEntity> TRIPWIRE = register("tripwire",
			EntityType.Builder.<TripwireEntity>of(TripwireEntity::new, MobCategory.MISC).sized(0.4f, 0.4f)
					.clientTrackingRange(8).updateInterval(20));

	static {
		for (DeviceKind kind : DeviceKind.values()) {
			EntityType<DeviceEntity> type = register(kind.id, EntityType.Builder.<DeviceEntity>of(DeviceEntity::new,
					MobCategory.MISC).sized(kind.width, kind.height).clientTrackingRange(8).updateInterval(2));
			DEVICES.put(kind, type);
			KINDS.put(type, kind);
		}
		for (SoldierRole role : SoldierRole.values()) {
			EntityType<SoldierEntity> type = register(role.id, EntityType.Builder.<SoldierEntity>of(SoldierEntity::new,
					role.ally ? MobCategory.CREATURE : MobCategory.MONSTER).sized(0.6f, 1.95f).eyeHeight(1.74f)
					.clientTrackingRange(10));
			SOLDIERS.put(role, type);
			ROLES.put(type, role);
		}
	}

	private static <T extends Entity> EntityType<T> projectile(String name, EntityType.EntityFactory<T> factory, float size) {
		return register(name, EntityType.Builder.of(factory, MobCategory.MISC).sized(size, size)
				.clientTrackingRange(8).updateInterval(2));
	}

	private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Warfare.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	public static SoldierRole role(EntityType<?> type) {
		return ROLES.getOrDefault(type, SoldierRole.ENEMY_RIFLEMAN);
	}

	public static DeviceKind kind(EntityType<?> type) {
		return KINDS.getOrDefault(type, DeviceKind.MINE_AP);
	}

	public static void init() {
		SOLDIERS.forEach((role, type) ->
				FabricDefaultAttributeRegistry.register(type, SoldierEntity.createAttributes(role)));
	}
}
