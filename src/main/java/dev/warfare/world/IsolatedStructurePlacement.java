package dev.warfare.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.warfare.Warfare;
import java.util.Optional;
import net.minecraft.core.Registry;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;

/**
 * Vanilla random spread with a deterministic, generation-order-independent buffer
 * between military sites. Extending random spread keeps vanilla /locate support.
 * No saved chunks, starts, references, or templates are ever changed.
 */
public final class IsolatedStructurePlacement extends RandomSpreadStructurePlacement {
	private static final MapCodec<IsolatedStructurePlacement> ISOLATED_CODEC = RecordCodecBuilder
			.<IsolatedStructurePlacement>mapCodec(instance -> placementCodec(instance).and(instance.group(
					Codec.intRange(1, 4096).fieldOf("spacing").forGetter(IsolatedStructurePlacement::spacing),
					Codec.intRange(0, 4096).fieldOf("separation").forGetter(IsolatedStructurePlacement::separation),
					RandomSpreadType.CODEC.optionalFieldOf("spread_type", RandomSpreadType.LINEAR)
							.forGetter(IsolatedStructurePlacement::spreadType),
					Codec.intRange(1, 128).fieldOf("minimum_distance").forGetter(p -> p.minimumDistance)
			)).apply(instance, IsolatedStructurePlacement::new)).validate(p -> p.spacing() > p.separation()
					? DataResult.success(p) : DataResult.error(() -> "Spacing must exceed separation"));

	// The superclass declares MapCodec<RandomSpreadStructurePlacement>, not a wildcard.
	public static final MapCodec<RandomSpreadStructurePlacement> CODEC = ISOLATED_CODEC
			.xmap(p -> p, p -> (IsolatedStructurePlacement) p);
	private final int minimumDistance;

	public IsolatedStructurePlacement(Vec3i offset, FrequencyReductionMethod reduction, float frequency,
			int salt, Optional<ExclusionZone> exclusion, int spacing, int separation,
			RandomSpreadType spread, int minimumDistance) {
		super(offset, reduction, frequency, salt, exclusion, spacing, separation, spread);
		this.minimumDistance = minimumDistance;
	}

	public static void init() {
		Registry.register(BuiltInRegistries.STRUCTURE_PLACEMENT, Warfare.id("isolated_random_spread"), CODEC);
	}

	@Override
	public MapCodec<RandomSpreadStructurePlacement> codec() {
		return CODEC;
	}

	@Override
	protected boolean isPlacementChunk(ChunkGeneratorStructureState state, int x, int z) {
		if (!super.isPlacementChunk(state, x, z)) return false;
		for (var holder : state.possibleStructureSets()) {
			if (!(holder.value().placement() instanceof IsolatedStructurePlacement other)) continue;
			// A seed/position/salt priority avoids systematically starving rarer sets.
			// Never call the other's isStructureChunk: recursive exclusion can
			// overflow or depend on chunk generation order.
			int radius = Math.max(minimumDistance, other.minimumDistance);
			for (int rx = Math.floorDiv(x - radius, other.spacing());
					rx <= Math.floorDiv(x + radius, other.spacing()); rx++) {
				for (int rz = Math.floorDiv(z - radius, other.spacing());
						rz <= Math.floorDiv(z + radius, other.spacing()); rz++) {
					var candidate = other.getPotentialStructureChunk(state.getLevelSeed(),
							rx * other.spacing(), rz * other.spacing());
					if (Math.abs(candidate.x() - x) > radius || Math.abs(candidate.z() - z) > radius) continue;
					int order = Long.compareUnsigned(priority(state.getLevelSeed(), candidate.x(), candidate.z(), other.salt()),
							priority(state.getLevelSeed(), x, z, salt()));
					if (order == 0) order = Integer.compare(other.salt(), salt());
					if (order == 0) order = Integer.compare(candidate.x(), x);
					if (order == 0) order = Integer.compare(candidate.z(), z);
					// Don't let a candidate forbidden by a village erase another site.
					// These inherited checks don't invoke military placement again.
					if (order < 0 && other.applyAdditionalChunkRestrictions(candidate.x(), candidate.z(), state.getLevelSeed())
							&& other.applyInteractionsWithOtherStructures(state, candidate.x(), candidate.z()))
						return false;
				}
			}
		}
		return true;
	}

	private static long priority(long seed, int x, int z, int salt) {
		return new LegacyRandomSource(seed ^ Mth.getSeed(x, salt, z)).nextLong();
	}
}
