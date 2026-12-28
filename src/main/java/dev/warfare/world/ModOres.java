package dev.warfare.world;

import dev.warfare.Warfare;
import java.util.Arrays;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.GenerationStep;

/**
 * Puts the ores into newly generated chunks. How big, how often and how deep is data, written by tools/gen_ores.py
 * into data/warfare/worldgen; here is only which biomes get what.
 */
public final class ModOres {
	private static final String[] EVERYWHERE = {"ore_tin", "ore_zinc", "ore_lead", "ore_nickel", "ore_bauxite",
			"ore_sulfur", "ore_titanium", "ore_tungsten"};

	public static void init() {
		for (String name : EVERYWHERE) add(name, BiomeSelectors.foundInOverworld());
		// Richer finds reward looking for the right place.
		add("ore_lead_dripstone", biomes("dripstone_caves"));
		add("ore_sulfur_caves", biomes("sulfur_caves"));
		add("ore_tungsten_deep_dark", biomes("deep_dark"));
		add("ore_bauxite_tropics", biomes("jungle", "sparse_jungle", "bamboo_jungle", "savanna", "savanna_plateau",
				"windswept_savanna", "badlands", "eroded_badlands", "wooded_badlands"));
	}

	private static java.util.function.Predicate<net.fabricmc.fabric.api.biome.v1.BiomeSelectionContext> biomes(
			String... names) {
		@SuppressWarnings("unchecked")
		ResourceKey<Biome>[] keys = Arrays.stream(names)
				.map(n -> ResourceKey.create(Registries.BIOME, Identifier.withDefaultNamespace(n)))
				.toArray(ResourceKey[]::new);
		return BiomeSelectors.includeByKey(keys);
	}

	private static void add(String name,
			java.util.function.Predicate<net.fabricmc.fabric.api.biome.v1.BiomeSelectionContext> where) {
		BiomeModifications.addFeature(where, GenerationStep.Decoration.UNDERGROUND_ORES,
				ResourceKey.create(Registries.PLACED_FEATURE, Warfare.id(name)));
	}
}
