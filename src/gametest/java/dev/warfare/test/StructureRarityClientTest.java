package dev.warfare.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.AbstractSpreadingStructurePlacement.ExclusionZone;
import net.minecraft.world.level.levelgen.structure.placement.AbstractSpreadingStructurePlacement.FrequencyReductionMethod;

/** Independent of weapon/smoke scenarios: real registry, vanilla /locate, new chunks, save/reopen. */
public class StructureRarityClientTest implements FabricClientGameTest {
	private static final String[] NAMES = {"enemy_outpost", "enemy_base", "ally_camp", "bunker",
			"enemy_fortress", "enemy_airfield", "enemy_factory"};
	private static final int[] OLD_SPACING = {24, 48, 32, 20, 64, 72, 64};
	private static final int[] OLD_SEPARATION = {8, 20, 12, 7, 24, 28, 24};

	private static void check(boolean success, String message) {
		System.out.println("[structure-rarity] " + (success ? "PASS " : "FAIL ") + message);
		if (!success) throw new AssertionError(message);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		String legacyExport = System.getenv("WARFARE_STRUCTURE_LEGACY_EXPORT");
		String legacyImport = System.getenv("WARFARE_STRUCTURE_LEGACY_IMPORT");
		TestWorldSave save;
		Map<String, BlockPos> found = new HashMap<>();
		try (var world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> {
			settings.setSeed("1946201");
			settings.setGenerateStructures(true);
			settings.setAllowCommands(true);
		}).create()) {
			save = world.getWorldSave();
			var server = world.getServer();
			check(server.computeOnServer(s -> !(s.overworld().getChunkSource().getGenerator()
					instanceof net.minecraft.world.level.levelgen.FlatLevelSource)), "normal terrain, not a flat /place fixture");
			server.runCommand("gamemode spectator @p");
			server.runCommand("time set noon");
			server.runCommand("weather clear");
			context.runOnClient(c -> {
				c.options.renderDistance().set(14);
				c.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
				c.options.broadcastOptions();
			});
			world.getConnection().waitForServerboundPackets();
			server.runOnServer(s -> s.getPlayerList().setViewDistance(14));
			if (legacyExport == null) server.runOnServer(s -> samplePlacements(s.overworld()));
			for (String name : NAMES) {
				BlockPos position = locate(server, name);
				found.put(name, position);
				checkNaturalStart(server, name, position);
				check(server.computeOnServer(s -> {
					try {
						s.getCommands().getDispatcher().execute("execute positioned " + position.getX() + " "
								+ position.getY() + " " + position.getZ() + " run locate structure warfare:" + name,
								s.createCommandSourceStack());
						return true;
					} catch (Exception e) { throw new AssertionError(e); }
				}), "/locate structure warfare:" + name + " works");
				if (List.of("enemy_outpost", "enemy_fortress", "enemy_factory").contains(name)) {
					var bounds = server.computeOnServer(s -> {
						var structure = s.registryAccess().lookupOrThrow(Registries.STRUCTURE)
								.getValue(Identifier.parse("warfare:" + name));
						var box = s.overworld().getChunk(position.getX() >> 4, position.getZ() >> 4)
								.getStartForStructure(structure).getBoundingBox();
						// Materialize the complete natural compound, not just its start chunk.
						for (int x = (box.minX() >> 4) - 1; x <= (box.maxX() >> 4) + 1; x++)
							for (int z = (box.minZ() >> 4) - 1; z <= (box.maxZ() >> 4) + 1; z++)
								s.overworld().getChunk(x, z);
						return box;
					});
					BlockPos target = bounds.getCenter();
					server.runCommand("tp @p " + (target.getX() - 75) + " " + (target.getY() + 65) + " "
							+ (target.getZ() - 75) + " -45 32");
					context.waitTicks(40);
					context.getInput().lookAt(target);
					context.waitFor(c -> {
						for (int x = (bounds.minX() >> 4) - 1; x <= (bounds.maxX() >> 4) + 1; x++)
							for (int z = (bounds.minZ() >> 4) - 1; z <= (bounds.maxZ() >> 4) + 1; z++)
								if (!c.level.getChunkSource().hasChunk(x, z)) return false;
						return true;
					}, 600);
					world.getConnection().waitForChunksRender(false);
					context.waitTicks(20);
					context.takeScreenshot("rarity_natural_" + name);
				}
			}
			// A sentinel in an already generated chunk must survive reopening too.
			BlockPos sentinel = new BlockPos(found.get("enemy_outpost").getX(), 200, found.get("enemy_outpost").getZ());
			server.runOnServer(s -> {
				s.overworld().getChunk(sentinel.getX() >> 4, sentinel.getZ() >> 4);
				s.overworld().setBlockAndUpdate(sentinel, net.minecraft.world.level.block.Blocks.DIAMOND_BLOCK.defaultBlockState());
			});
			check(server.computeOnServer(s -> s.overworld().getBlockState(sentinel)
					.is(net.minecraft.world.level.block.Blocks.DIAMOND_BLOCK)), "sentinel placed in loaded chunk before save");
		}
		if (legacyImport != null) {
			copyWorld(Path.of(legacyImport), save.getSaveDirectory());
			try (var reader = Files.newBufferedReader(Path.of(legacyImport, "rarity-positions.json"))) {
				var json = JsonParser.parseReader(reader).getAsJsonObject();
				found.clear();
				for (String name : NAMES) {
					var coordinates = json.getAsJsonArray(name);
					found.put(name, new BlockPos(coordinates.get(0).getAsInt(), coordinates.get(1).getAsInt(),
							coordinates.get(2).getAsInt()));
				}
			} catch (IOException e) { throw new AssertionError(e); }
		}
		try (var reopened = save.open()) {
			var server = reopened.getServer();
			for (var entry : found.entrySet()) checkNaturalStart(server, entry.getKey(), entry.getValue());
			BlockPos sentinel = new BlockPos(found.get("enemy_outpost").getX(), 200, found.get("enemy_outpost").getZ());
			check(server.computeOnServer(s -> s.overworld().getBlockState(sentinel)
					.is(net.minecraft.world.level.block.Blocks.DIAMOND_BLOCK)), "saved chunk blocks preserved after reopen");
			if (legacyImport != null) {
				check(true, "world created by the unmodified base build loads with all seven starts and sentinel intact");
				// The imported old world must also use the new placement in untouched chunks.
				check(server.computeOnServer(s -> s.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET)
						.getValue(Identifier.parse("warfare:bunker")).placement().codec()
						!= RandomSpreadStructurePlacement.CODEC), "old save uses new placement for unexplored chunks");
			}
		}
		if (legacyExport != null) {
			copyWorld(save.getSaveDirectory(), Path.of(legacyExport));
			var json = new JsonObject();
			found.forEach((name, pos) -> {
				var coordinates = new com.google.gson.JsonArray();
				coordinates.add(pos.getX()); coordinates.add(pos.getY()); coordinates.add(pos.getZ());
				json.add(name, coordinates);
			});
			try { Files.writeString(Path.of(legacyExport, "rarity-positions.json"), json.toString()); }
			catch (IOException e) { throw new AssertionError(e); }
			check(true, "legacy fixture exported to " + legacyExport);
		}
		context.restoreDefaultGameOptions();
	}

	private static void copyWorld(Path source, Path destination) {
		if (source.toAbsolutePath().normalize().equals(destination.toAbsolutePath().normalize()))
			throw new AssertionError("Fixture source and destination must differ");
		// Import the exact base save, never a mixture of old and new region files.
		try {
			if (Files.exists(destination)) try (var existing = Files.walk(destination)) {
				for (Path path : existing.sorted(java.util.Comparator.reverseOrder()).toList()) Files.delete(path);
			}
		} catch (IOException e) { throw new AssertionError(e); }
		try (var paths = Files.walk(source)) {
			for (Path path : paths.toList()) {
				Path target = destination.resolve(source.relativize(path));
				if (Files.isDirectory(path)) Files.createDirectories(target);
				else if (!path.getFileName().toString().equals("session.lock"))
					Files.copy(path, target, StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (IOException e) { throw new AssertionError(e); }
	}

	private static BlockPos locate(TestServerContext server, String name) {
		BlockPos pos = server.computeOnServer(s -> {
			var level = s.overworld();
			var structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE)
					.get(Identifier.parse("warfare:" + name)).orElseThrow();
			var nearest = level.getChunkSource().getGenerator().findNearestMapStructure(level,
					HolderSet.direct(structure), new BlockPos(0, 80, 0), 100, false);
			return nearest == null ? null : nearest.getFirst();
		});
		check(pos != null, name + " naturally locatable in a fresh world: " + pos);
		return pos;
	}

	private static void checkNaturalStart(TestServerContext server, String name, BlockPos pos) {
		check(server.computeOnServer(s -> {
			var level = s.overworld();
			var structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE)
					.getValue(Identifier.parse("warfare:" + name));
			var start = level.getChunk(pos.getX() >> 4, pos.getZ() >> 4).getStartForStructure(structure);
			return start != null && start.isValid() && !start.getPieces().isEmpty();
		}), name + " valid generated start at " + pos + " (not /place)");
	}

	private static void samplePlacements(net.minecraft.server.level.ServerLevel level) {
		var registry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET);
		var village = registry.get(Identifier.parse("minecraft:villages")).orElseThrow();
		List<Holder<StructureSet>> current = registry.listElements().map(h -> (Holder<StructureSet>) h).toList();
		List<Holder<StructureSet>> old = new ArrayList<>();
		for (var holder : current) {
			int index = -1;
			for (int i = 0; i < NAMES.length; i++)
				if (holder.is(Identifier.parse("warfare:" + NAMES[i]))) index = i;
			if (index < 0) { old.add(holder); continue; }
			var placement = new RandomSpreadStructurePlacement(Vec3i.ZERO, FrequencyReductionMethod.DEFAULT, 1,
					1946201 + index, index == 3 ? Optional.empty() : Optional.of(new ExclusionZone(village, 8)),
					OLD_SPACING[index], OLD_SEPARATION[index], RandomSpreadType.LINEAR);
			old.add(Holder.direct(new StructureSet(holder.value().structures(), placement)));
		}
		double[][] sums = new double[2][NAMES.length];
		long[][] counts = new long[2][NAMES.length];
		long[] candidates = new long[2];
		double[] minDifferent = {Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY};
		for (int seedIndex = 0; seedIndex < 64; seedIndex++) {
			long seed = seedIndex * 341873128712L - 132897987541L;
			for (int phase = 0; phase < 2; phase++) {
				var sets = phase == 0 ? old : current;
				var state = ChunkGeneratorStructureState.createForFlat(level.getChunkSource().randomState(), seed,
						new ChunkPos(0, 0), level.getChunkSource().getGenerator().getBiomeSource(), sets.stream());
				List<List<ChunkPos>> points = new ArrayList<>();
				List<RandomSpreadStructurePlacement> placements = new ArrayList<>();
				for (int i = 0; i < NAMES.length; i++) {
					final int index = i;
					var set = sets.stream().filter(h -> h.value().structures().stream()
							.anyMatch(e -> e.structure().is(Identifier.parse("warfare:" + NAMES[index])))).findFirst().orElseThrow();
					var p = (RandomSpreadStructurePlacement) set.value().placement();
					placements.add(p);
					List<ChunkPos> accepted = new ArrayList<>();
					for (int rx = Math.floorDiv(-512, p.spacing()); rx <= Math.floorDiv(512, p.spacing()); rx++) {
						for (int rz = Math.floorDiv(-512, p.spacing()); rz <= Math.floorDiv(512, p.spacing()); rz++) {
							var pos = p.getPotentialStructureChunk(seed, rx * p.spacing(), rz * p.spacing());
							if (p.isStructureChunk(state, pos.x(), pos.z())) accepted.add(pos);
						}
					}
					points.add(accepted);
					candidates[phase] += accepted.size();
					for (var pos : accepted) {
						// A large outer halo removes nearest-neighbour edge bias.
						if (Math.abs(pos.x()) > 256 || Math.abs(pos.z()) > 256) continue;
						double nearest = Double.POSITIVE_INFINITY;
						for (var other : accepted) if (other != pos)
							nearest = Math.min(nearest, Math.hypot(pos.x() - other.x(), pos.z() - other.z()));
						checkFinite(nearest);
						sums[phase][i] += nearest * 16;
						counts[phase][i]++;
					}
				}
				for (int i = 0; i < NAMES.length; i++) for (int j = 0; j < i; j++) {
					for (var a : points.get(i)) for (var b : points.get(j)) {
						double distance = Math.max(Math.abs(a.x() - b.x()), Math.abs(a.z() - b.z()));
						minDifferent[phase] = Math.min(minDifferent[phase], distance);
						if (phase == 1 && distance <= 16)
							throw new AssertionError("Adjacent military sites " + NAMES[i] + " / " + NAMES[j] + " " + a + " " + b);
					}
				}
				if (phase == 1) {
					// Deterministic even when queried in reverse generation order.
					for (int i = NAMES.length - 1; i >= 0; i--) {
						for (var pos : points.get(i))
							if (!placements.get(i).isStructureChunk(state, pos.x(), pos.z()))
								throw new AssertionError("Order-dependent placement");
					}
				}
			}
		}
		boolean ratiosInRange = true;
		for (int i = 0; i < NAMES.length; i++) {
			double before = sums[0][i] / counts[0][i], after = sums[1][i] / counts[1][i];
			System.out.printf(Locale.ROOT, "[structure-rarity] DISTANCE %s before=%.2f after=%.2f ratio=%.3f samples=%d/%d%n",
					NAMES[i], before, after, after / before, counts[0][i], counts[1][i]);
			ratiosInRange &= after / before >= 2 && after / before <= 3;
		}
		check(ratiosInRange, "all seven measured nearest same-type distances are 2–3x");
		check(minDifferent[1] > 16, "cross-type minimum Chebyshev distance chunks before="
				+ minDifferent[0] + " after=" + minDifferent[1] + "; 64 seeds, radius 512 chunks, candidates="
				+ candidates[0] + "/" + candidates[1]);
	}

	private static void checkFinite(double value) {
		if (!Double.isFinite(value)) throw new AssertionError("No nearest neighbour in sample");
	}
}
