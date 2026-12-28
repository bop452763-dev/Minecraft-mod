package dev.warfare.test;

import dev.warfare.registry.ModBlocks;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** The ores in real terrain: a normal world is generated and every block of an area is counted. */
public class OreClientTest implements FabricClientGameTest {
	/** Chunks along one side of the area that is counted. */
	private static final int CHUNKS = 12;
	/** ore -> lowest and highest block it may be found at, the veins reaching a few blocks past the configured ends. */
	private static final Map<String, int[]> HEIGHTS = Map.of("tin", new int[] {0, 96}, "zinc", new int[] {-16, 72},
			"lead", new int[] {-48, 64}, "nickel", new int[] {-56, 24}, "bauxite", new int[] {32, 128},
			"sulfur", new int[] {-64, 64}, "titanium", new int[] {-64, -8}, "tungsten", new int[] {-64, -8});

	private static final class Found {
		int count;
		int low = Integer.MAX_VALUE;
		int high = Integer.MIN_VALUE;
		/** Blocks with air beside them: what somebody walking through a cave sees. */
		int open;
		BlockPos shown;
	}

	private final List<String> failures = new ArrayList<>();

	private void check(boolean ok, String what) {
		System.out.println("[warfare-test] " + (ok ? "PASS " : "FAIL ") + what);
		if (!ok) this.failures.add(what);
	}

	private static Map<String, Found> count(ServerLevel level) {
		Map<String, Found> found = new HashMap<>();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int cx = 0; cx < CHUNKS; cx++) {
			for (int cz = 0; cz < CHUNKS; cz++) {
				var chunk = level.getChunk(cx, cz);
				for (int x = cx * 16; x < cx * 16 + 16; x++) {
					for (int z = cz * 16; z < cz * 16 + 16; z++) {
						for (int y = -64; y < 160; y++) {
							BlockState state = chunk.getBlockState(pos.set(x, y, z));
							Block block = state.getBlock();
							String name = BuiltInRegistries.BLOCK.getKey(block).getPath();
							boolean ours = ModBlocks.ORES.contains(block);
							if (!ours && !name.endsWith("diamond_ore") && !name.endsWith("iron_ore")) continue;
							Found f = found.computeIfAbsent(name.replace("deepslate_", "").replace("_ore", ""),
									k -> new Found());
							f.count++;
							f.low = Math.min(f.low, y);
							f.high = Math.max(f.high, y);
							// Neighbours inside the chunk are enough for a sample.
							for (Direction d : Direction.values()) {
								BlockPos next = pos.relative(d);
								if (next.getX() >> 4 == cx && next.getZ() >> 4 == cz && chunk.getBlockState(next).isAir()) {
									f.open++;
									if (f.shown == null && d == Direction.UP) f.shown = pos.immutable();
									break;
								}
							}
						}
					}
				}
			}
		}
		return found;
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		try (var world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> {
			settings.setSeed("1946201");
			settings.setAllowCommands(true);
		}).create()) {
			var server = world.getServer();
			server.runCommand("gamemode spectator @p");
			server.runCommand("time set noon");
			Map<String, Found> found = server.computeOnServer(s -> count(s.overworld()));
			int chunks = CHUNKS * CHUNKS;
			found.forEach((name, f) -> System.out.println("[warfare-test] ore " + name + ": " + f.count + " in " + chunks
					+ " chunks, y " + f.low + ".." + f.high + ", next to air " + f.open));
			for (String name : ModBlocks.ORE_NAMES) {
				Found f = found.get(name);
				this.check(f != null && f.count > 0, name + " generates: " + (f == null ? 0 : f.count));
				if (f == null) continue;
				int[] range = HEIGHTS.get(name);
				this.check(f.low >= range[0] - 6 && f.high <= range[1] + 6, name + " keeps to its height: " + f.low + ".." + f.high);
			}
			int open = found.entrySet().stream().filter(e -> List.of(ModBlocks.ORE_NAMES).contains(e.getKey()))
					.mapToInt(e -> e.getValue().open).sum();
			this.check(open > 50, "ores show in cave walls: " + open);
			this.rarer(found, "tungsten", "titanium");
			this.rarer(found, "titanium", "nickel");
			this.rarer(found, "nickel", "tin");
			this.rarer(found, "tungsten", "iron");

			// Look at some of them where they lie.
			server.runCommand("effect give @p minecraft:night_vision infinite 0 true");
			context.runOnClient(c -> c.options.hideGui = true);
			int number = 0;
			for (String name : List.of("tin", "lead", "sulfur", "bauxite")) {
				Found f = found.get(name);
				if (f == null || f.shown == null) continue;
				BlockPos at = f.shown;
				server.runCommand("tp @p " + (at.getX() + 0.5) + " " + (at.getY() + 1.2) + " " + (at.getZ() + 0.5) + " 0 70");
				context.waitTicks(40);
				world.getConnection().waitForChunksRender();
				context.takeScreenshot("new_ore_cave_" + number++ + "_" + name);
			}
			context.runOnClient(c -> c.options.hideGui = false);
		}
		if (!this.failures.isEmpty()) throw new AssertionError("Failed checks: " + this.failures);
	}

	private void rarer(Map<String, Found> found, String rare, String common) {
		int a = found.containsKey(rare) ? found.get(rare).count : 0;
		int b = found.containsKey(common) ? found.get(common).count : 0;
		this.check(a < b, rare + " is rarer than " + common + ": " + a + " against " + b);
	}
}
