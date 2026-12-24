package dev.warfare.world;

import dev.warfare.entity.SoldierEntity;
import dev.warfare.entity.SoldierRole;
import dev.warfare.registry.ModEntities;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;

/** Rare patrols that appear on the surface. */
public final class ModSpawns {
	public static void init() {
		for (SoldierRole role : SoldierRole.values()) {
			EntityType<SoldierEntity> type = ModEntities.SOLDIERS.get(role);
			SpawnPlacements.register(type, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
					ModSpawns::canSpawn);
			boolean rare = role.distance >= 40 || role == SoldierRole.ALLY_GUNNER || role == SoldierRole.ENEMY_GUNNER;
			BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld(),
					role.ally ? MobCategory.CREATURE : MobCategory.MONSTER, type,
					role.ally ? 1 : rare ? 2 : 6, 1, rare ? 1 : 3);
		}
	}

	private static boolean canSpawn(EntityType<SoldierEntity> type, ServerLevelAccessor level, EntitySpawnReason reason,
			BlockPos pos, RandomSource random) {
		if (reason == EntitySpawnReason.SPAWNER || reason == EntitySpawnReason.SPAWN_ITEM_USE) return true;
		return level.getDifficulty() != Difficulty.PEACEFUL && level.canSeeSky(pos)
				&& level.getBlockState(pos.below()).isSolid();
	}
}
