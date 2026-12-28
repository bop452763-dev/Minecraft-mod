package dev.warfare.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.warfare.client.BlueprintScreen;
import dev.warfare.client.GunController;
import dev.warfare.client.GunModScreen;
import dev.warfare.item.Loadout;
import dev.warfare.item.Slot;
import dev.warfare.registry.ModComponents;
import dev.warfare.item.GunSpec;
import dev.warfare.registry.ModItems;
import dev.warfare.registry.ModBlocks;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

public class WarfareClientTest implements FabricClientGameTest {
	private final List<String> failures = new ArrayList<>();

	private void check(boolean ok, String what) {
		System.out.println("[warfare-test] " + (ok ? "PASS " : "FAIL ") + what);
		if (!ok) this.failures.add(what);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			TestServerContext server = world.getServer();
			server.runCommand("time set noon");
			server.runCommand("gamemode creative @p");
			server.runCommand("difficulty normal");
			if ("1".equals(System.getenv("WARFARE_MODEL_BENCHMARK_ONLY"))) {
				this.modelBenchmark(context, server);
				return; // Isolated repeatable diagnostic; unset in the full CI entrypoint.
			}
			this.modelGallery(context, server);
			if ("1".equals(System.getenv("WARFARE_MODEL_GALLERY_ONLY"))) {
				if (!this.failures.isEmpty()) throw new AssertionError("Failed checks: " + this.failures);
				return; // Explicit local capture mode; normal CI always runs every scenario below.
			}

			this.data(server);
			this.ores(context, server);
			this.guns(context, world, server);
			this.shooting(context, world, server);
			this.grenades(context, world, server);
			this.soldiers(context, world, server);
			this.gear(context, world, server);
			this.mods(context, server);
			this.melee(context, server);
			this.manual(context, server);
			this.structures(context, world, server);
			this.crafting(server);
			this.craftingScreens(context, world, server);
			this.loot(context, server);
			this.damage(context, server);
			this.sides(context, server);
			this.russian(context, server);
		}
		if (!this.failures.isEmpty()) throw new AssertionError("Failed checks: " + this.failures);
	}

	/** Recipes, loot tables and structures are loaded from the data pack. */
	private void data(TestServerContext server) {
		// Furnace work and the sulfur powder lie in folders of their own; the rest is what the blueprints teach.
		long recipes = server.computeOnServer(s -> s.getRecipeManager().getRecipes().stream()
				.filter(r -> r.id().identifier().getNamespace().equals("warfare")
						&& !r.id().identifier().getPath().contains("/")).count());
		this.check(recipes == recipeNames().size(), "recipes loaded: " + recipes + " of " + recipeNames().size());
		int structures = server.computeOnServer(s -> (int) s.registryAccess().lookupOrThrow(Registries.STRUCTURE).keySet()
				.stream().filter(k -> k.getNamespace().equals("warfare")).count());
		this.check(structures == 7, "structures registered: " + structures);
		for (String table : List.of("outpost", "camp", "armory", "bunker")) {
			boolean found = server.computeOnServer(s -> s.reloadableRegistries().lookup().lookupOrThrow(Registries.LOOT_TABLE)
					.listElementIds().anyMatch(k -> k.identifier().toString().equals("warfare:chests/" + table)));
			this.check(found, "loot table " + table);
		}
	}

	private static Item item(String name) {
		return BuiltInRegistries.ITEM.getValue(Identifier.parse(name.contains(":") ? name : "warfare:" + name));
	}

	/** What a furnace of this kind makes of an item, empty if nothing. */
	private static String cooked(TestServerContext server, RecipeType<? extends AbstractCookingRecipe> type, String from) {
		return server.computeOnServer(s -> {
			var input = new SingleRecipeInput(new ItemStack(item(from)));
			var found = s.getRecipeManager().getRecipeFor(type, input, s.overworld());
			return found.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(found.get().value().assemble(input).getItem()).getPath();
		});
	}

	/** Ore blocks, the right pickaxe for each, furnaces and the creative tab of their own. */
	private void ores(ClientGameTestContext context, TestServerContext server) {
		for (Block ore : ModBlocks.ORES) {
			String name = BuiltInRegistries.BLOCK.getKey(ore).getPath();
			String base = name.replace("deepslate_", "").replace("_ore", "");
			int tier = List.of("nickel", "titanium").contains(base) ? 2 : base.equals("tungsten") ? 3 : 1;
			boolean right = server.computeOnServer(s -> {
				var state = ore.defaultBlockState();
				return new ItemStack(Items.WOODEN_PICKAXE).isCorrectToolForDrops(state) == false
						&& new ItemStack(Items.STONE_PICKAXE).isCorrectToolForDrops(state) == (tier <= 1)
						&& new ItemStack(Items.IRON_PICKAXE).isCorrectToolForDrops(state) == (tier <= 2)
						&& new ItemStack(Items.DIAMOND_PICKAXE).isCorrectToolForDrops(state)
						&& ore.asItem() != Items.AIR;
			});
			this.check(right, name + " needs pickaxe tier " + tier);
		}
		for (String metal : List.of("tin", "zinc", "lead", "nickel")) {
			this.check(cooked(server, RecipeType.SMELTING, "raw_" + metal).equals(metal + "_ingot")
					&& cooked(server, RecipeType.BLASTING, "deepslate_" + metal + "_ore").equals(metal + "_ingot"),
					metal + " is smelted");
		}
		this.check(cooked(server, RecipeType.SMELTING, "bauxite").equals("alumina")
				&& cooked(server, RecipeType.BLASTING, "alumina").equals("aluminium_ingot")
				&& cooked(server, RecipeType.SMELTING, "alumina").isEmpty(), "aluminium takes two furnaces");
		for (String metal : List.of("titanium", "tungsten")) {
			this.check(cooked(server, RecipeType.BLASTING, "raw_" + metal).equals(metal + "_ingot")
					&& cooked(server, RecipeType.SMELTING, "raw_" + metal).isEmpty(), metal + " needs a blast furnace");
		}
		boolean powder = server.computeOnServer(s -> {
			var input = CraftingInput.of(3, 1, List.of(new ItemStack(item("raw_sulfur")), new ItemStack(Items.CHARCOAL),
					new ItemStack(Items.BONE_MEAL)));
			var found = s.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, s.overworld());
			return found.isPresent() && found.get().value().assemble(input).is(Items.GUNPOWDER);
		});
		this.check(powder, "sulfur makes gunpowder");

		// Break one of each as a player would and see what drops.
		server.runCommand("tp @p 40.5 -60 40.5 0 0");
		context.waitTicks(20);
		for (String base : ModBlocks.ORE_NAMES) {
			String drop = base.equals("bauxite") ? "bauxite" : "raw_" + base;
			server.runCommand("setblock 42 -60 44 warfare:" + base + "_ore");
			server.runCommand("loot spawn 42 -58 44 mine 42 -60 44 minecraft:diamond_pickaxe");
			context.waitTicks(3);
			boolean dropped = server.computeOnServer(s -> s.overworld().getEntitiesOfClass(ItemEntity.class,
					new AABB(38, -62, 40, 46, -54, 48), e -> e.getItem().is(item(drop))).size() > 0);
			this.check(dropped, base + " ore drops " + drop);
			server.runCommand("kill @e[type=minecraft:item]");
			server.runCommand("setblock 42 -60 44 minecraft:air");
		}

		// The blocks side by side, stone below and deepslate above, and an ordinary stone and deepslate to compare.
		server.runCommand("fill 36 -61 42 46 -61 47 minecraft:smooth_stone");
		server.runCommand("setblock 36 -60 46 minecraft:stone");
		server.runCommand("setblock 36 -59 46 minecraft:deepslate");
		for (int i = 0; i < ModBlocks.ORE_NAMES.length; i++) {
			server.runCommand("setblock " + (37 + i) + " -60 46 warfare:" + ModBlocks.ORE_NAMES[i] + "_ore");
			server.runCommand("setblock " + (37 + i) + " -59 46 warfare:deepslate_" + ModBlocks.ORE_NAMES[i] + "_ore");
		}
		server.runCommand("tp @p 41 -60 41.2 0 5");
		context.runOnClient(c -> c.options.hideGui = true);
		context.waitTicks(30);
		context.takeScreenshot("new_ores_blocks");
		context.runOnClient(c -> c.options.hideGui = false);

		// Every new item's icon at once, in a large chest.
		server.runCommand("setblock 40 -60 43 minecraft:chest[facing=north,type=left]");
		server.runCommand("setblock 41 -60 43 minecraft:chest[facing=north,type=right]");
		List<Item> resources = ModItems.RESOURCES;
		for (int i = 0; i < resources.size(); i++) {
			// A large chest is two block entities of 27 slots; which comes first only changes the order shown.
			server.runCommand("item replace block " + (i < 27 ? 40 : 41) + " -60 43 container." + (i % 27) + " with "
					+ BuiltInRegistries.ITEM.getKey(resources.get(i)));
		}
		server.runCommand("gamemode survival @p");
		server.runCommand("clear @p");
		server.runCommand("tp @p 40.9 -60 41.5 0 30");
		context.waitTicks(20);
		context.getInput().lookAt(new BlockPos(40, -60, 43));
		context.waitTicks(5);
		context.getInput().pressKey(o -> o.keyUse);
		context.waitTicks(20);
		context.takeScreenshot("new_ores_chest");
		context.getInput().pressKey(o -> o.keyInventory);
		context.waitTicks(10);
		server.runCommand("item replace entity @p weapon.mainhand with warfare:titanium_ore");
		context.waitTicks(20);
		context.takeScreenshot("new_ores_in_hand");
		server.runCommand("clear @p");
		server.runCommand("gamemode creative @p");
		context.waitTicks(10);

		// The creative tabs: resources in their own, none of them among the weapons.
		context.getInput().pressKey(o -> o.keyInventory);
		context.waitTicks(10);
		String tabs = context.computeOnClient(c -> {
			CreativeModeTabs.tryRebuildTabContents(c.player.connection.enabledFeatures(), true, c.level.registryAccess());
			var main = BuiltInRegistries.CREATIVE_MODE_TAB.getValue(Identifier.parse("warfare:warfare")).getDisplayItems();
			var own = BuiltInRegistries.CREATIVE_MODE_TAB.getValue(Identifier.parse("warfare:materials")).getDisplayItems();
			boolean apart = main.stream().noneMatch(a -> own.stream().anyMatch(b -> b.getItem() == a.getItem()));
			boolean complete = ModItems.RESOURCES.stream().allMatch(i -> own.stream().anyMatch(s -> s.is(i)));
			boolean noWeapons = own.stream().noneMatch(s -> s.getItem() instanceof dev.warfare.item.GunItem
					|| BuiltInRegistries.ITEM.getKey(s.getItem()).getPath().startsWith("ammo_"));
			return apart + " " + complete + " " + noWeapons + " " + own.size() + " " + main.size();
		});
		this.check(tabs.startsWith("true true true "), "creative tabs split (apart, complete, no weapons, sizes): " + tabs);
		context.getInput().pressKey(o -> o.keyInventory);
		context.waitTicks(10);
		server.runCommand("fill 36 -61 42 46 -59 47 minecraft:air");
		server.runCommand("fill 36 -61 42 46 -61 47 minecraft:grass_block");
		server.runCommand("kill @e[type=minecraft:item]");
		server.runCommand("tp @p 0.5 -60 0.5 0 0");
		context.waitTicks(10);
	}

	/** The list is written by the asset generator. */
	private static List<String> recipeNames() {
		try (InputStream in = WarfareClientTest.class.getResourceAsStream("/warfare-recipes.txt")) {
			return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().filter(l -> !l.isBlank()).toList();
		} catch (IOException e) {
			throw new AssertionError(e);
		}
	}

	private static ItemStack ingredient(String id) {
		String item = id.replace("#minecraft:planks", "minecraft:oak_planks").replace("#minecraft:wool", "minecraft:white_wool")
				.replace("#minecraft:leaves", "minecraft:oak_leaves").replace("#minecraft:coals", "minecraft:coal");
		return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(item)));
	}

	/** Every recipe can really be crafted, and the blueprint stays in the grid. */
	private void crafting(TestServerContext server) {
		List<String> names = recipeNames();
		for (String name : names) {
			String problem = server.computeOnServer(s -> {
				JsonObject json;
				try (var in = WarfareClientTest.class.getResourceAsStream("/data/warfare/recipe/" + name + ".json")) {
					json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
				} catch (IOException e) {
					return e.toString();
				}
				List<ItemStack> grid = new ArrayList<>();
				CraftingInput input;
				if (json.has("pattern")) {
					var pattern = json.getAsJsonArray("pattern");
					int width = pattern.get(0).getAsString().length();
					for (var row : pattern) {
						for (char key : row.getAsString().toCharArray()) {
							grid.add(key == ' ' ? ItemStack.EMPTY
									: ingredient(json.getAsJsonObject("key").get(String.valueOf(key)).getAsString()));
						}
					}
					input = CraftingInput.of(width, pattern.size(), grid);
				} else {
					for (var id : json.getAsJsonArray("ingredients")) grid.add(ingredient(id.getAsString()));
					while (grid.size() < 9) grid.add(ItemStack.EMPTY);
					input = CraftingInput.of(3, 3, grid);
				}
				var found = s.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, s.overworld());
				if (found.isEmpty()) return "no match";
				ItemStack result = found.get().value().assemble(input);
				String wanted = json.getAsJsonObject("result").get("id").getAsString();
				if (!BuiltInRegistries.ITEM.getKey(result.getItem()).toString().equals(wanted)) return "gives " + result;
				int expectedCount = json.getAsJsonObject("result").get("count").getAsInt();
				if (result.getCount() != expectedCount) return "wrong output count " + result.getCount();
				boolean blueprint = grid.stream().anyMatch(i -> ModItems.BLUEPRINTS.contains(i.getItem()));
				boolean kept = found.get().value().getRemainingItems(input).stream()
						.anyMatch(i -> ModItems.BLUEPRINTS.contains(i.getItem()));
				if (blueprint && !kept) return "blueprint used up";
				// Exercise vanilla output-slot extraction, consumption and remainders too,
				// not just RecipeManager matching/assemble.
				var player = s.getPlayerList().getPlayers().getFirst();
				var menu = new net.minecraft.world.inventory.CraftingMenu(123, player.getInventory(),
						net.minecraft.world.inventory.ContainerLevelAccess.create(s.overworld(), new BlockPos(0, -60, 0)));
				for (int y = 0; y < input.height(); y++) {
					for (int x = 0; x < input.width(); x++) {
						menu.getInputGridSlots().get(y * 3 + x).set(input.getItem(x, y).copy());
					}
				}
				var taken = menu.getResultSlot().safeTake(expectedCount, expectedCount, player);
				if (!ItemStack.isSameItemSameComponents(taken, result) || taken.getCount() != expectedCount)
					return "vanilla result slot gave " + taken;
				int blueprintsLeft = 0;
				for (var slot : menu.getInputGridSlots()) {
					if (ModItems.BLUEPRINTS.contains(slot.getItem().getItem())) blueprintsLeft += slot.getItem().getCount();
					else if (!slot.getItem().isEmpty()) return "ingredient not consumed: " + slot.getItem();
				}
				if (blueprintsLeft != (blueprint ? 1 : 0)) return "wrong blueprint remainder " + blueprintsLeft;
				// Removing a required input must not yield the same recipe.
				for (int i = 0; i < grid.size(); i++) {
					if (grid.get(i).isEmpty()) continue;
					List<ItemStack> missing = new ArrayList<>(grid);
					missing.set(i, ItemStack.EMPTY);
					var invalid = CraftingInput.of(input.width(), input.height(), missing);
					if (found.get().value().matches(invalid, s.overworld())) return "matches with missing ingredient " + i;
				}
				return "";
			});
			this.check(problem.isEmpty(), "recipe " + name + (problem.isEmpty() ? ": matched, taken, consumed, remainder verified" : ": " + problem));
		}
		this.check(true, "crafted recipes: " + names.size());
	}


	/** Representative real crafting-table UI: take the output with a mouse click. */
	private void craftingScreens(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server) {
		server.runCommand("gamemode survival @p");
		server.runCommand("clear @p");
		server.runCommand("tp @p 0.5 -60 0.5 0 0");
		// The structure scenario just left us thousands of blocks away. Teleport
		// packets/chunks must arrive before setblock or the table is never placed.
		context.waitTicks(20);
		world.getConnection().waitForChunksRender();
		server.runCommand("fill -1 -61 -1 1 -61 3 minecraft:smooth_stone");
		server.runCommand("setblock 0 -60 2 minecraft:crafting_table");
		this.check(server.computeOnServer(s -> s.overworld().getBlockState(new BlockPos(0, -60, 2)).is(Blocks.CRAFTING_TABLE)),
				"crafting table placed in loaded chunk");
		for (String name : List.of("glock17", "m82", "green_laser", "drum_magazine")) {
			context.getInput().lookAt(new BlockPos(0, -60, 2));
			context.waitTicks(5);
			context.getInput().pressKey(o -> o.keyUse);
			context.waitForScreen(net.minecraft.client.gui.screens.inventory.CraftingScreen.class);
			server.runOnServer(s -> {
				var player = s.getPlayerList().getPlayers().getFirst();
				var menu = (net.minecraft.world.inventory.CraftingMenu) player.containerMenu;
				try (var in = WarfareClientTest.class.getResourceAsStream("/data/warfare/recipe/" + name + ".json")) {
					var items = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
							.getAsJsonObject().getAsJsonArray("ingredients");
					for (int i = 0; i < items.size(); i++) menu.getInputGridSlots().get(i).set(ingredient(items.get(i).getAsString()));
				} catch (IOException e) { throw new AssertionError(e); }
				menu.broadcastChanges();
			});
			context.waitTicks(10);
			context.takeScreenshot("recipe_" + name + "_before_take");
			int[] corner = context.computeOnClient(c -> new int[] {
					(c.getWindow().getGuiScaledWidth() - 176) / 2, (c.getWindow().getGuiScaledHeight() - 166) / 2});
			click(context, corner[0] + 132, corner[1] + 43);
			boolean taken = server.computeOnServer(s -> {
				var player = s.getPlayerList().getPlayers().getFirst();
				return BuiltInRegistries.ITEM.getKey(player.containerMenu.getCarried().getItem()).toString().equals("warfare:" + name)
						&& player.containerMenu.slots.subList(1, 10).stream()
								.filter(slot -> ModItems.BLUEPRINTS.contains(slot.getItem().getItem())).count() == 1;
			});
			this.check(taken, "crafting table UI took " + name + " and kept blueprint");
			context.takeScreenshot("recipe_" + name + "_after_take");
			context.getInput().pressKey(o -> o.keyInventory);
			context.waitTicks(5);
			server.runCommand("clear @p");
		}
	}

	private static int count(TestServerContext server, int x, java.util.function.Predicate<ItemStack> wanted) {
		return server.computeOnServer(s -> s.overworld().getEntitiesOfClass(ItemEntity.class,
				new AABB(x - 6, -64, 144, x + 6, -40, 156), e -> wanted.test(e.getItem()))
				.stream().mapToInt(e -> e.getItem().getCount()).sum());
	}

	/** Blueprints are found in dungeons and mineshafts, never in village chests. */
	private void loot(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("tp @p 150 -50 150");
		context.waitTicks(20);
		for (int i = 0; i < 60; i++) {
			server.runCommand("loot spawn 150 -60 150 loot minecraft:chests/simple_dungeon");
			server.runCommand("loot spawn 180 -60 150 loot minecraft:chests/village/village_weaponsmith");
		}
		context.waitTicks(5);
		int dungeon = count(server, 150, i -> ModItems.BLUEPRINTS.contains(i.getItem()));
		int village = count(server, 180, i -> BuiltInRegistries.ITEM.getKey(i.getItem()).getNamespace().equals("warfare"));
		this.check(dungeon >= 3, "blueprints in 60 dungeon chests: " + dungeon);
		this.check(village == 0, "mod items in 60 village chests: " + village);
		server.runCommand("kill @e[type=minecraft:item]");
	}

	private static float golemHealth(TestServerContext server) {
		return server.computeOnServer(s -> {
			var golems = s.overworld().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
					new AABB(-20, -64, -90, 20, -40, -20),
					e -> e.isAlive() && BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath().equals("iron_golem"));
			return golems.isEmpty() ? 0f : golems.getFirst().getHealth();
		});
	}

	/** Every weapon and the frag grenade hurt what they are fired at. */
	private void damage(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("gamemode creative @p");
		// Aimed fire: from the hip the heavy rifles are meant to miss often.
		context.runOnClient(c -> GunController.forceAim = true);
		List<String> harmless = new ArrayList<>();
		for (GunSpec spec : GunSpec.values()) {
			server.runCommand("kill @e[type=!minecraft:player]");
			server.runCommand("tp @p 0.5 -60 -60.5 0 3");
			server.runCommand("summon minecraft:iron_golem 0.5 -60 -51.5 {NoAI:1b}");
			server.runCommand("item replace entity @p weapon.mainhand with warfare:" + spec.id + "[warfare:ammo=" + spec.magazine + "]");
			context.waitTicks(15);
			context.getInput().holdKey(o -> o.keyAttack);
			context.waitTicks(8);
			context.getInput().releaseKey(o -> o.keyAttack);
			context.waitTicks(30);
			float health = golemHealth(server);
			System.out.println("[warfare-test] " + spec.id + " leaves the golem with " + health);
			if (health >= 100f) harmless.add(spec.id);
		}
		this.check(harmless.isEmpty(), "every gun does damage, harmless: " + harmless);
		context.runOnClient(c -> GunController.forceAim = false);

		server.runCommand("kill @e[type=!minecraft:player]");
		server.runCommand("tp @p 0.5 -60 -60.5 0 0");
		server.runCommand("summon minecraft:iron_golem 0.5 -60 -53.5 {NoAI:1b}");
		server.runCommand("item replace entity @p weapon.mainhand with warfare:frag_grenade 2");
		context.waitTicks(15);
		context.getInput().pressKey(o -> o.keyUse);
		context.waitTicks(100);
		float health = golemHealth(server);
		this.check(health < 100f, "frag grenade does damage: golem at " + health);
		server.runCommand("kill @e[type=!minecraft:player]");
	}

	private static float playerHealth(TestServerContext server) {
		return server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getHealth());
	}

	/** Enemies shoot the player; allies never do, even when hit by the player. */
	private void sides(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("kill @e[type=!minecraft:player]");
		server.runCommand("tp @p 0.5 -60 -100.5 0 0");
		server.runCommand("clear @p");
		server.runCommand("gamemode survival @p");
		server.runCommand("effect give @p minecraft:instant_health 1 10");
		server.runCommand("summon warfare:ally_rifleman 0.5 -60 -90.5 {PersistenceRequired:1b}");
		context.waitTicks(10);
		server.runCommand("damage @e[type=warfare:ally_rifleman,limit=1] 2 minecraft:player_attack by @p");
		context.waitTicks(100);
		float health = playerHealth(server);
		this.check(health >= 20f, "ally does not shoot back at the player: health " + health);
		server.runCommand("kill @e[type=!minecraft:player]");
		server.runCommand("summon warfare:enemy_rifleman 0.5 -60 -90.5 {PersistenceRequired:1b,Rotation:[180f,0f]}");
		context.waitTicks(80);
		health = playerHealth(server);
		this.check(health < 20f, "enemy shoots the player: health " + health);
		server.runCommand("kill @e[type=!minecraft:player]");
		server.runCommand("gamemode creative @p");
		server.runCommand("effect give @p minecraft:instant_health 1 10");
	}

	private void russian(ClientGameTestContext context, TestServerContext server) {
		context.runOnClient(c -> {
			c.getLanguageManager().setSelected("ru_ru");
			c.options.languageCode = "ru_ru";
			c.reloadResourcePacks();
		});
		context.waitTicks(400);
		server.runCommand("tp @p 0.5 -60 -140.5 0 0");
		server.runCommand("item replace entity @p weapon.mainhand with warfare:ak74[warfare:ammo=30]");
		context.waitTicks(20);
		context.takeScreenshot("russian_gun");
		server.runCommand("item replace entity @p weapon.mainhand with warfare:tripwire_kit");
		context.waitTicks(10);
		context.takeScreenshot("russian_tripwire");
		server.runCommand("item replace entity @p weapon.mainhand with warfare:nvg_helmet");
		context.waitTicks(10);
		context.takeScreenshot("russian_helmet");
		// Chips flying off a wooden wall.
		server.runCommand("fill -2 -60 -137 2 -57 -137 minecraft:spruce_planks");
		server.runCommand("item replace entity @p weapon.mainhand with warfare:m870[warfare:ammo=6]");
		context.waitTicks(20);
		context.getInput().holdKey(o -> o.keyAttack);
		context.waitTicks(3);
		context.takeScreenshot("wood_splinters");
		context.getInput().releaseKey(o -> o.keyAttack);
	}

	/** Same client, scene, camera and warmup for base/head software-renderer comparison. */
	private void modelBenchmark(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("tp @p 0 -60 0 0 0");
		for (GunSpec spec : GunSpec.values()) {
			server.runCommand("item replace entity @p weapon.mainhand with warfare:" + spec.id + "[warfare:ammo=1]");
			context.waitTicks(40);
			for (int sample = 0; sample < 3; sample++) {
				context.waitTicks(20);
				int fps = context.computeOnClient(c -> c.getFps());
				System.out.println("[warfare-model-perf] " + spec.id + " " + sample + " fps=" + fps);
			}
		}
	}

	/** Matching real-client views and interaction checks for every model, not just the AK. */
	private void modelGallery(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("kill @e[type=!minecraft:player]");
		server.runCommand("time set noon");
		server.runCommand("weather clear");
		server.runCommand("tp @p 0 -60 0 0 0");
		context.waitTicks(20);
		server.runCommand("fill -8 -60 -8 8 -54 40 minecraft:air");
		for (GunSpec spec : GunSpec.values()) {
			server.runCommand("clear @p");
			server.runCommand("gamemode survival @p");
			server.runCommand("item replace entity @p weapon.mainhand with warfare:" + spec.id + "[warfare:ammo=" + spec.magazine + "]");
			context.waitTicks(20);
			context.takeScreenshot("model_" + spec.id + "_hip");
			context.runOnClient(c -> GunController.forceAim = true);
			context.waitTicks(12);
			context.takeScreenshot("model_" + spec.id + "_aim");
			context.runOnClient(c -> GunController.forceAim = false);
			context.waitTicks(8);
			context.getInput().holdKey(o -> o.keyAttack);
			context.waitTicks(2);
			context.takeScreenshot("model_" + spec.id + "_fire");
			context.getInput().releaseKey(o -> o.keyAttack);
			context.waitTicks(30);
			this.check(mainHand(server).getOrDefault(ModComponents.AMMO, 0) < spec.magazine,
					"model fires in game: " + spec.id);
			// Side-on display uses the actual world item model, with the same transform on both revisions.
			server.runCommand("summon minecraft:item_display 0 -58.5 3 {Tags:[\"model_gallery\"],"
					+ "item:{id:\"warfare:" + spec.id + "\",count:1},item_display:\"fixed\","
					+ "transformation:{scale:[2.5f,2.5f,2.5f],translation:[0f,0f,0f],"
					+ "left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f]}}");
			server.runCommand("item replace entity @p weapon.mainhand with minecraft:air");
			context.waitTicks(15);
			context.takeScreenshot("model_" + spec.id + "_side");
			server.runCommand("kill @e[type=minecraft:item_display]");
			server.runCommand("item replace entity @p weapon.mainhand with warfare:" + spec.id + "[warfare:ammo=0]");
			context.runOnClient(c -> c.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
			context.waitTicks(12);
			context.takeScreenshot("model_" + spec.id + "_third");
			context.runOnClient(c -> c.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
			context.getInput().pressKey(o -> o.keyDrop);
			server.runCommand("tp @p 0 -60 0 0 35");
			context.waitTicks(12);
			context.takeScreenshot("model_" + spec.id + "_dropped");
			server.runCommand("tp @p 0 -60 0 0 0");
			this.check(server.computeOnServer(s -> !s.overworld().getEntitiesOfClass(ItemEntity.class,
					new AABB(-5, -64, -5, 5, -54, 8), e -> e.getItem().is(ModItems.gun(spec))).isEmpty()),
					"world item exists: " + spec.id);
			server.runCommand("kill @e[type=minecraft:item]");
			this.reload(context, server, spec, Math.max(1, spec.reload / 3), Math.max(2, spec.reload * 2 / 3));
			// Exercise every supported attachment via H and the real six-slot screen.
			for (Slot slot : Slot.values()) {
				var candidates = java.util.Arrays.stream(dev.warfare.item.Attachment.values())
						.filter(a -> a.slot == slot && a.fits(spec)).toList();
				for (var attachment : candidates) {
					server.runCommand("give @p warfare:" + attachment.id);
					context.waitTicks(3);
					context.getInput().pressKey(GunController.modifyKey);
					context.waitForScreen(GunModScreen.class);
					click(context, 81, 31 + slot.ordinal() * 20);
					this.check(mainHand(server).getOrDefault(ModComponents.attachment(slot), "").equals(attachment.id),
							"model attachment " + spec.id + ": " + attachment.id);
					context.getInput().pressKey(GunController.modifyKey);
					context.waitTicks(3);
					context.takeScreenshot("model_" + spec.id + "_att_" + attachment.id);
					context.runOnClient(c -> GunController.forceAim = true);
					context.waitTicks(8);
					if (slot == Slot.SIGHT) context.takeScreenshot("model_" + spec.id + "_aim_" + attachment.id);
					context.runOnClient(c -> GunController.forceAim = false);
					context.getInput().pressKey(GunController.modifyKey);
					context.waitForScreen(GunModScreen.class);
					click(context, 81, 31 + slot.ordinal() * 20);
					this.check(mainHand(server).getOrDefault(ModComponents.attachment(slot), "").isEmpty(),
							"model attachment removed " + spec.id + ": " + attachment.id);
					context.getInput().pressKey(GunController.modifyKey);
					server.runCommand("clear @p warfare:" + attachment.id);
				}
			}
			this.modelCombined(context, server, spec);
		}
		server.runCommand("gamemode creative @p");
	}

	/** A whole loadout must still aim, fire and reload, not only fit in isolation. */
	private void modelCombined(ClientGameTestContext context, TestServerContext server, GunSpec spec) {
		for (Slot slot : Slot.values()) {
			var first = java.util.Arrays.stream(dev.warfare.item.Attachment.values())
					.filter(a -> a.slot == slot && a.fits(spec)).findFirst();
			if (first.isEmpty()) continue;
			var attachment = first.get();
			server.runCommand("give @p warfare:" + attachment.id);
			context.waitTicks(3);
			context.getInput().pressKey(GunController.modifyKey);
			context.waitForScreen(GunModScreen.class);
			click(context, 81, 31 + slot.ordinal() * 20);
			this.check(mainHand(server).getOrDefault(ModComponents.attachment(slot), "").equals(attachment.id),
					"combined model attachment " + spec.id + ": " + slot.id);
			context.getInput().pressKey(GunController.modifyKey);
			context.waitTicks(3);
		}
		context.takeScreenshot("model_" + spec.id + "_combined_hip");
		context.runOnClient(c -> GunController.forceAim = true);
		context.waitTicks(12);
		context.takeScreenshot("model_" + spec.id + "_combined_aim");
		context.runOnClient(c -> GunController.forceAim = false);
		context.runOnClient(c -> c.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
		context.waitTicks(12);
		context.takeScreenshot("model_" + spec.id + "_combined_third");
		context.runOnClient(c -> c.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
		int before = mainHand(server).getOrDefault(ModComponents.AMMO, 0);
		context.getInput().holdKey(o -> o.keyAttack);
		context.waitTicks(2);
		context.getInput().releaseKey(o -> o.keyAttack);
		context.waitTicks(30);
		this.check(mainHand(server).getOrDefault(ModComponents.AMMO, 0) < before, "combined model fires: " + spec.id);
		server.runCommand("give @p warfare:" + spec.ammo.id + " 512");
		Loadout fitted = Loadout.of(mainHand(server));
		context.getInput().pressKey(GunController.reloadKey);
		context.waitTicks(Math.max(1, fitted.reload / 3));
		context.takeScreenshot("model_" + spec.id + "_combined_reload");
		context.waitTicks((spec.perShell ? fitted.reload * fitted.magazine : fitted.reload) + 15);
		this.check(mainHand(server).getOrDefault(ModComponents.AMMO, 0) == fitted.magazine,
				"combined model reloads: " + spec.id);
	}

	private void guns(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server) {
		server.runCommand("tp @p 0 -60 0 0 0");
		for (GunSpec spec : GunSpec.values()) {
			server.runCommand("item replace entity @p weapon.mainhand with warfare:" + spec.id + "[warfare:ammo=" + spec.magazine + "]");
			context.waitTicks(12);
			context.takeScreenshot("gun_" + spec.id + "_hip");
			context.runOnClient(c -> GunController.forceAim = true);
			context.waitTicks(8);
			context.takeScreenshot("gun_" + spec.id + "_aim");
			context.runOnClient(c -> GunController.forceAim = false);
			context.waitTicks(4);
		}
		// Every suppressor as the player sees it while fitting it: it must continue the barrel.
		for (GunSpec spec : GunSpec.values()) {
			var suppressor = java.util.Arrays.stream(dev.warfare.item.Attachment.values())
					.filter(a -> a.id.endsWith("suppressor") && a.fits(spec)).findFirst();
			if (suppressor.isEmpty()) continue;
			server.runCommand("item replace entity @p weapon.mainhand with warfare:" + spec.id + "[warfare:ammo=" + spec.magazine
					+ ",warfare:att_muzzle=\"" + suppressor.get().id + "\"]");
			context.waitTicks(6);
			context.getInput().pressKey(GunController.modifyKey);
			context.waitForScreen(GunModScreen.class);
			context.waitTicks(14);
			context.takeScreenshot("suppressor_" + spec.id);
			context.getInput().pressKey(GunController.modifyKey);
			context.waitTicks(8);
		}
		// Reloads, sampled along the way so the animation can be looked at.
		server.runCommand("gamemode survival @p");
		this.reload(context, server, GunSpec.AK74, 6, 11, 17, 24, 30, 37, 41, 46);
		this.reload(context, server, GunSpec.GLOCK17, 6, 10, 16, 22, 24, 26);
		this.reload(context, server, GunSpec.DEAGLE, 6, 8, 16, 18, 22);
		this.reload(context, server, GunSpec.P90, 8, 14, 22, 30);
		this.reload(context, server, GunSpec.M870, 3, 6, 9);
		this.reload(context, server, GunSpec.AWP, 9, 30, 46, 53);
		this.reload(context, server, GunSpec.RPG7, 8, 20, 34);
		// Working the bolt and the pump after a shot.
		server.runCommand("gamemode creative @p");
		for (GunSpec spec : new GunSpec[] {GunSpec.AWP, GunSpec.M870}) {
			server.runCommand("item replace entity @p weapon.mainhand with warfare:" + spec.id + "[warfare:ammo=3]");
			context.waitTicks(30);
			context.getInput().holdKey(o -> o.keyAttack);
			context.waitTicks(2);
			context.getInput().releaseKey(o -> o.keyAttack);
			context.takeScreenshot("anim_" + spec.id + "_fired");
			context.waitTicks(spec.cycle / 2 - 3);
			context.takeScreenshot("anim_" + spec.id + "_cycle");
			context.waitTicks(40);
		}
		List<String> silent = context.computeOnClient(c -> BuiltInRegistries.SOUND_EVENT.keySet().stream()
				.filter(id -> id.getNamespace().equals("warfare") && c.getSoundManager().getSoundEvent(id) == null)
				.map(Object::toString).toList());
		this.check(silent.isEmpty(), "every sound of the mod is described in sounds.json " + silent);
	}

	private void reload(ClientGameTestContext context, TestServerContext server, GunSpec spec, int... moments) {
		server.runCommand("clear @p");
		server.runCommand("item replace entity @p weapon.mainhand with warfare:" + spec.id + "[warfare:ammo=0]");
		server.runCommand("give @p warfare:" + spec.ammo.id + " 64");
		context.waitTicks(15);
		context.getInput().pressKey(GunController.reloadKey);
		int at = 0;
		for (int moment : moments) {
			context.waitTicks(moment - at);
			at = moment;
			context.takeScreenshot("anim_" + spec.id + "_" + (moment < 10 ? "0" : "") + moment);
		}
		context.waitTicks((spec.perShell ? spec.reload * spec.magazine : spec.reload) - at + 10);
		int ammo = server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getMainHandItem()
				.getOrDefault(dev.warfare.registry.ModComponents.AMMO, 0));
		int full = Math.min(spec.magazine, 64);
		this.check(ammo == full, "reloading the " + spec.id + " filled it: " + ammo);
	}

	private void shooting(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server) {
		server.runCommand("gamemode creative @p");
		server.runCommand("fill -4 -60 6 -1 -57 6 minecraft:oak_planks");
		server.runCommand("fill 0 -60 6 2 -57 6 minecraft:stone");
		server.runCommand("fill 3 -60 6 5 -57 6 minecraft:glass");
		server.runCommand("tp @p 0.5 -60 1.5 0 0");
		server.runCommand("item replace entity @p weapon.mainhand with warfare:ak74[warfare:ammo=30]");
		context.waitTicks(20);
		context.getInput().holdKey(o -> o.keyAttack);
		context.waitTicks(3);
		context.takeScreenshot("shooting_flash");
		context.waitTicks(40);
		context.takeScreenshot("shooting_smoke");
		context.getInput().releaseKey(o -> o.keyAttack);
		context.waitTicks(10);
		int left = server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getMainHandItem()
				.getOrDefault(dev.warfare.registry.ModComponents.AMMO, 0));
		this.check(left < 20, "holding the left button fires: ammo left " + left);
		server.runCommand("tp @p 0.5 -60 3.5 25 5");
		context.waitTicks(10);
		context.takeScreenshot("bullet_holes");
		server.runCommand("fill -4 -60 6 5 -57 6 minecraft:air");
	}

	private void grenades(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server) {
		server.runCommand("tp @p 0.5 -60 0.5 0 5");
		server.runCommand("item replace entity @p weapon.mainhand with warfare:smoke_grenade 4");
		context.waitTicks(10);
		context.takeScreenshot("grenade_in_hand");
		context.getInput().pressKey(o -> o.keyUse);
		context.waitTicks(120);
		context.takeScreenshot("smoke");
		server.runCommand("item replace entity @p weapon.mainhand with warfare:molotov 4");
		server.runCommand("tp @p 20.5 -60 0.5 0 20");
		context.waitTicks(10);
		context.getInput().pressKey(o -> o.keyUse);
		context.waitTicks(30);
		context.takeScreenshot("molotov");
		server.runCommand("fill 12 -61 -4 28 -55 14 minecraft:air replace minecraft:fire");

		// Tripwire across the player's view: two clicks on the floor.
		server.runCommand("tp @p 40.5 -60 0.5 0 0");
		server.runCommand("item replace entity @p weapon.mainhand with warfare:tripwire_kit 2");
		context.waitTicks(10);
		context.getInput().lookAt(new BlockPos(38, -61, 3));
		context.waitTicks(3);
		context.getInput().pressKey(o -> o.keyUse);
		context.waitTicks(5);
		context.getInput().lookAt(new BlockPos(43, -61, 3));
		context.waitTicks(3);
		context.takeScreenshot("tripwire_length_hint");
		context.getInput().pressKey(o -> o.keyUse);
		context.waitTicks(10);
		context.getInput().lookAt(0, 30);
		context.waitTicks(3);
		context.takeScreenshot("tripwire");
		int wires = server.computeOnServer(s -> s.overworld().getEntities(dev.warfare.registry.ModEntities.TRIPWIRE, e -> true).size());
		this.check(wires == 1, "tripwire placed: " + wires);
		double[] middle = server.computeOnServer(s -> {
			var wire = s.overworld().getEntities(dev.warfare.registry.ModEntities.TRIPWIRE, e -> true).getFirst();
			return new double[] {wire.getX() + wire.end().x() / 2, wire.getZ() + wire.end().z() / 2};
		});
		server.runCommand("summon minecraft:pig " + middle[0] + " -60 " + middle[1] + " {NoAI:1b}");
		context.waitTicks(60);
		wires = server.computeOnServer(s -> s.overworld().getEntities(dev.warfare.registry.ModEntities.TRIPWIRE, e -> true).size());
		this.check(wires == 0, "tripwire explodes when crossed: left " + wires);

		// In survival the string is taken from the inventory, more for a longer wire.
		server.runCommand("kill @e[type=!minecraft:player]");
		server.runCommand("clear @p");
		server.runCommand("gamemode survival @p");
		server.runCommand("tp @p 40.5 -60 -39.5 0 0");
		server.runCommand("item replace entity @p weapon.mainhand with warfare:tripwire_kit 1");
		server.runCommand("give @p minecraft:string 64");
		int[] used = new int[2];
		for (int attempt = 0; attempt < 2; attempt++) {
			int half = attempt == 0 ? 1 : 3;
			server.runCommand("item replace entity @p weapon.mainhand with warfare:tripwire_kit 1");
			context.waitTicks(10);
			int before = strings(server);
			context.getInput().lookAt(new BlockPos(40 - half, -61, -36));
			context.waitTicks(3);
			context.getInput().pressKey(o -> o.keyUse);
			context.waitTicks(8);
			context.getInput().lookAt(new BlockPos(40 + half, -61, -36));
			context.waitTicks(3);
			context.getInput().pressKey(o -> o.keyUse);
			context.waitTicks(8);
			used[attempt] = before - strings(server);
		}
		this.check(used[0] >= 2 && used[1] > used[0], "longer tripwire takes more string: " + used[0] + " then " + used[1]);
		server.runCommand("kill @e[type=!minecraft:player]");
		server.runCommand("gamemode creative @p");
	}

	private static int strings(TestServerContext server) {
		return server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getInventory()
				.countItem(net.minecraft.world.item.Items.STRING));
	}

	private void soldiers(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server) {
		server.runCommand("kill @e[type=!minecraft:player]");
		server.runCommand("tp @p 60.5 -60 0.5 0 8");
		int i = 0;
		for (String side : List.of("ally", "enemy")) {
			for (String role : List.of("rifleman", "assault", "gunner", "sniper")) {
				server.runCommand("summon warfare:" + side + "_" + role + " " + (57 + i) + " -60 6 {NoAI:1b,Rotation:[180f,0f]}");
				i++;
			}
		}
		context.waitTicks(30);
		context.takeScreenshot("soldiers");
		server.runCommand("kill @e[type=!minecraft:player]");

		// A firefight between the sides; the player watches.
		server.runCommand("summon warfare:ally_rifleman 54 -60 14 {PersistenceRequired:1b}");
		server.runCommand("summon warfare:enemy_rifleman 68 -60 14 {PersistenceRequired:1b}");
		context.waitTicks(50);
		context.takeScreenshot("firefight");
		context.waitTicks(100);
		int alive = server.computeOnServer(s -> s.overworld().getEntitiesOfClass(dev.warfare.entity.SoldierEntity.class,
				new AABB(30, -64, -20, 90, -40, 40), e -> e.isAlive() && e.getHealth() >= e.getMaxHealth()).size());
		this.check(alive < 2, "soldiers of different sides fight: unhurt " + alive);
		server.runCommand("kill @e[type=!minecraft:player]");

		// Blueprints drop from about 15% of soldiers killed by a player.
		int drops = server.computeOnServer(s -> {
			var level = s.overworld();
			var player = s.getPlayerList().getPlayers().getFirst();
			var type = dev.warfare.registry.ModEntities.SOLDIERS.get(dev.warfare.entity.SoldierRole.ENEMY_RIFLEMAN);
			for (int k = 0; k < 200; k++) {
				var soldier = type.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
				soldier.setPos(100.5, -60, 100.5);
				level.addFreshEntity(soldier);
				soldier.hurtServer(level, level.damageSources().playerAttack(player), 1000f);
			}
			return level.getEntitiesOfClass(ItemEntity.class, new AABB(90, -64, 90, 112, -40, 112),
					e -> ModItems.BLUEPRINTS.contains(e.getItem().getItem())).stream().mapToInt(e -> e.getItem().getCount()).sum();
		});
		this.check(drops >= 12 && drops <= 50, "blueprints from 200 kills: " + drops);
		server.runCommand("kill @e[type=!minecraft:player]");
	}

	private void gear(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server) {
		server.runCommand("tp @p 80.5 -60 0.5 0 0");
		server.runCommand("item replace entity @p armor.head with warfare:nvg_helmet");
		server.runCommand("item replace entity @p armor.chest with warfare:plate_carrier");
		server.runCommand("item replace entity @p armor.legs with warfare:camo_pants");
		server.runCommand("item replace entity @p armor.feet with warfare:tactical_boots");
		server.runCommand("item replace entity @p weapon.mainhand with warfare:m4a1[warfare:ammo=30,warfare:att_muzzle=\"rifle_suppressor\","
				+ "warfare:att_sight=\"holo_sight\",warfare:att_stock=\"heavy_stock\",warfare:att_magazine=\"drum_magazine\"]");
		context.runOnClient(c -> c.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
		context.waitTicks(20);
		context.takeScreenshot("gear_third_person");
		context.takeScreenshot("new_00_third_person");
		context.runOnClient(c -> c.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
		server.runCommand("time set midnight");
		context.waitTicks(10);
		context.takeScreenshot("night_without_nvg");
		context.getInput().pressKey(GunController.nightVisionKey);
		context.waitTicks(20);
		context.takeScreenshot("night_with_nvg");
		boolean vision = server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst()
				.hasEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION));
		this.check(vision, "night vision key works");
		context.getInput().pressKey(GunController.nightVisionKey);
		server.runCommand("time set noon");
		server.runCommand("item replace entity @p armor.head with minecraft:air");
		server.runCommand("item replace entity @p weapon.mainhand with warfare:frag_grenade");
		context.waitTicks(10);
		context.takeScreenshot("hint_grenade");
		server.runCommand("item replace entity @p weapon.mainhand with warfare:blueprint_explosives");
		context.waitTicks(10);
		context.takeScreenshot("hint_blueprint");
		context.setScreen(() -> new BlueprintScreen("explosives"));
		context.waitTicks(5);
		context.takeScreenshot("blueprint_screen");
		context.setScreen(() -> null);
		boolean head = server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst()
				.getItemBySlot(EquipmentSlot.CHEST).getItem() == ModItems.PLATE_CARRIER);
		this.check(head, "equipment worn");
		this.check(BuiltInRegistries.ITEM.keySet().stream().anyMatch(k -> k.getNamespace().equals("warfare")), "items registered");
	}

	private static ItemStack mainHand(TestServerContext server) {
		return server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getMainHandItem().copy());
	}

	private static int carried(TestServerContext server, String id) {
		return server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getInventory()
				.countItem(BuiltInRegistries.ITEM.getValue(Identifier.parse("warfare:" + id))));
	}

	/** A real click at a place of the screen, in interface coordinates. */
	private static void click(ClientGameTestContext context, int x, int y) {
		double scale = context.computeOnClient(c -> (double) c.getWindow().getGuiScale());
		context.getInput().setCursorPos(x * scale, y * scale);
		context.waitTick();
		// Minecraft 26.3 numbers the left mouse button as 1, not the old GLFW value 0.
		context.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(8);
	}

	/** Attachments are put on through their screen, change the stats and can be taken off again. */
	private void mods(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("kill @e[type=!minecraft:player]");
		server.runCommand("gamemode survival @p");
		server.runCommand("clear @p");
		server.runCommand("tp @p 0.5 -60 -200.5 0 0");
		server.runCommand("fill -4 -60 -193 4 -56 -193 minecraft:smooth_stone");
		server.runCommand("item replace entity @p weapon.mainhand with warfare:ak74[warfare:ammo=30]");
		String[] wanted = {"rifle_suppressor", "red_dot", "heavy_stock", "green_laser", "vertical_grip", "drum_magazine"};
		for (String item : wanted) server.runCommand("give @p warfare:" + item);
		context.waitTicks(20);
		context.getInput().pressKey(GunController.modifyKey);
		context.waitForScreen(GunModScreen.class);
		context.waitTicks(10);
		context.takeScreenshot("new_01_screen_empty");
		for (int i = 0; i < wanted.length; i++) click(context, 81, 31 + i * 20);
		context.waitTicks(10);
		ItemStack gun = mainHand(server);
		for (Slot slot : Slot.values()) {
			String on = gun.getOrDefault(ModComponents.attachment(slot), "");
			this.check(on.equals(wanted[slot.ordinal()]), "attached to " + slot.id + ": " + on);
			this.check(carried(server, wanted[slot.ordinal()]) == 0, wanted[slot.ordinal()] + " left the inventory");
		}
		context.takeScreenshot("new_02_screen_full");
		click(context, 81, 31 + Slot.STOCK.ordinal() * 20);
		this.check(!gun.getOrDefault(ModComponents.attachment(Slot.STOCK), "").isEmpty()
				&& mainHand(server).getOrDefault(ModComponents.attachment(Slot.STOCK), "").isEmpty()
				&& carried(server, "heavy_stock") == 1, "the stock comes off and back into the inventory");
		click(context, 81, 31 + Slot.STOCK.ordinal() * 20);
		this.check(mainHand(server).getOrDefault(ModComponents.attachment(Slot.STOCK), "").equals("heavy_stock")
				&& carried(server, "heavy_stock") == 0, "the stock can be fitted again");
		context.getInput().pressKey(GunController.modifyKey);
		context.waitTicks(20);
		this.check(context.computeOnClient(c -> c.gui.screen() == null), "the same key closes the screen");
		context.takeScreenshot("new_03_modded_hip");
		context.runOnClient(c -> GunController.forceAim = true);
		context.waitTicks(12);
		context.takeScreenshot("new_04_modded_aim");
		context.runOnClient(c -> GunController.forceAim = false);
		context.waitTicks(8);

		Loadout modded = Loadout.of(mainHand(server));
		Loadout bare = Loadout.of(GunSpec.AK74);
		this.check(modded.recoil < bare.recoil * 0.5f, "attachments tame the recoil: " + modded.recoil + " from " + bare.recoil);
		this.check(modded.suppressed && modded.loudness < 0.5f, "the suppressor quietens the shot: " + modded.loudness);
		this.check(modded.magazine == 75, "drum magazine size: " + modded.magazine);

		server.runCommand("give @p warfare:ammo_762x39 64");
		context.waitTicks(5);
		context.getInput().pressKey(GunController.reloadKey);
		context.waitTicks(modded.reload + 15);
		this.check(mainHand(server).getOrDefault(ModComponents.AMMO, 0) == 75, "the drum fills up to 75: "
				+ mainHand(server).getOrDefault(ModComponents.AMMO, 0));

		server.runCommand("give @p warfare:ammo_762x39_ap 40");
		context.waitTicks(5);
		context.getInput().pressKey(GunController.ammoKey);
		context.waitTicks(modded.reload + 15);
		gun = mainHand(server);
		this.check(gun.getOrDefault(ModComponents.AMMO_KIND, "").equals("piercing")
				&& gun.getOrDefault(ModComponents.AMMO, 0) == 40, "switched to armour piercing: "
				+ gun.getOrDefault(ModComponents.AMMO_KIND, "") + " " + gun.getOrDefault(ModComponents.AMMO, 0));
		this.check(carried(server, "ammo_762x39") == 94, "the ordinary rounds came back: " + carried(server, "ammo_762x39"));

		context.getInput().pressKey(GunController.modifyKey);
		context.waitForScreen(GunModScreen.class);
		context.waitTicks(5);
		click(context, 81, 31 + Slot.MAGAZINE.ordinal() * 20);
		context.getInput().pressKey(GunController.modifyKey);
		context.waitTicks(10);
		gun = mainHand(server);
		this.check(gun.getOrDefault(ModComponents.AMMO, 0) == 30 && carried(server, "ammo_762x39_ap") == 10,
				"a smaller magazine hands the excess back: " + gun.getOrDefault(ModComponents.AMMO, 0));

		context.getInput().holdKey(o -> o.keyAttack);
		context.waitTicks(3);
		context.takeScreenshot("new_05_suppressed_shot");
		context.getInput().releaseKey(o -> o.keyAttack);

		for (String item : List.of("steel_ingot", "brass_ingot", "polymer", "copper_plate", "copper_wire", "spring", "lens",
				"circuit_board", "rifle_receiver", "rifle_bolt", "trigger_group", "wood_furniture", "gunsmith_manual",
				"blueprint_sights", "combat_knife", "machete", "sledgehammer", "iron_bat", "wooden_bat", "acog_scope",
				"ammo_12g_slug", "ammo_9mm_tr")) {
			server.runCommand("give @p warfare:" + item);
		}
		context.waitTicks(5);
		context.getInput().pressKey(o -> o.keyInventory);
		context.waitTicks(10);
		context.takeScreenshot("new_06_inventory");
		context.getInput().pressKey(o -> o.keyInventory);
		context.waitTicks(5);
		server.runCommand("fill -4 -60 -193 4 -56 -193 minecraft:air");
	}

	private static float health(TestServerContext server, String type) {
		return server.computeOnServer(s -> {
			var found = s.overworld().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
					new AABB(-10, -64, -250, 10, -40, -215),
					e -> e.isAlive() && BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath().equals(type));
			return found.isEmpty() ? 0f : found.getFirst().getHealth();
		});
	}

	/** Melee weapons hit, the machete leaves a bleeding wound, and blood flies. */
	private void melee(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("kill @e[type=!minecraft:player]");
		server.runCommand("gamemode creative @p");
		server.runCommand("clear @p");
		server.runCommand("tp @p 0.5 -60 -230.5 0 18");
		server.runCommand("summon minecraft:cow 0.5 -60 -227.5 {NoAI:1b}");
		server.runCommand("item replace entity @p weapon.mainhand with warfare:m4a1[warfare:ammo=30]");
		context.waitTicks(20);
		context.getInput().holdKey(o -> o.keyAttack);
		context.waitTicks(2);
		context.takeScreenshot("new_07_blood_shot");
		context.getInput().releaseKey(o -> o.keyAttack);
		context.waitTicks(30);
		context.takeScreenshot("new_08_blood_ground");

		server.runCommand("kill @e[type=!minecraft:player]");
		context.waitTicks(40);
		server.runCommand("tp @p 0.5 -60 -229.5 0 45");
		server.runCommand("summon minecraft:cow 0.5 -60 -228 {NoAI:1b,Silent:1b}");
		server.runCommand("item replace entity @p weapon.mainhand with minecraft:iron_sword");
		context.getInput().pressKey(o -> o.keyToggleGui);
		context.waitTicks(30);
		context.getInput().pressKey(o -> o.keyAttack);
		context.waitTicks(4);
		context.takeScreenshot("new_08a_blood_flying");
		context.waitTicks(30);
		context.takeScreenshot("new_08b_blood_splats");
		context.getInput().pressKey(o -> o.keyToggleGui);

		server.runCommand("kill @e[type=!minecraft:player]");
		server.runCommand("tp @p 0.5 -60 -230.5 0 10");
		server.runCommand("summon minecraft:villager 0.5 -60 -228.5 {NoAI:1b}");
		server.runCommand("item replace entity @p weapon.mainhand with warfare:machete");
		context.waitTicks(30);
		context.getInput().pressKey(o -> o.keyAttack);
		context.waitTicks(3);
		context.takeScreenshot("new_09_machete");
		float struck = health(server, "villager");
		context.waitTicks(100);
		float later = health(server, "villager");
		this.check(struck < 20f && later < struck, "the machete cut keeps bleeding: " + struck + " then " + later);

		int number = 10;
		for (String weapon : List.of("combat_knife", "sledgehammer", "iron_bat", "wooden_bat")) {
			server.runCommand("kill @e[type=!minecraft:player]");
			server.runCommand("summon minecraft:iron_golem 0.5 -60 -228.5 {NoAI:1b}");
			server.runCommand("item replace entity @p weapon.mainhand with warfare:" + weapon);
			context.waitTicks(40);
			context.takeScreenshot("new_" + number++ + "_" + weapon);
			context.getInput().pressKey(o -> o.keyAttack);
			context.waitTicks(8);
			float left = health(server, "iron_golem");
			this.check(left > 0 && left < 100f, weapon + " hurts: golem at " + left);
		}
		server.runCommand("kill @e[type=!minecraft:player]");
	}

	private void manual(ClientGameTestContext context, TestServerContext server) {
		int number = 14;
		for (String target : List.of("manual", "ak74", "sights", "special_ammo")) {
			context.setScreen(() -> new BlueprintScreen(target));
			context.waitTicks(5);
			context.takeScreenshot("new_" + number++ + "_" + target);
			context.setScreen(() -> null);
		}
	}

	private void structures(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server) {
		int oldRenderDistance = context.computeOnClient(c -> c.options.renderDistance().get());
		int oldViewDistance = server.computeOnServer(s -> s.getPlayerList().getViewDistance());
		context.runOnClient(c -> {
			c.options.renderDistance().set(16);
			// The server still has the previous client-information distance until this packet.
			c.options.broadcastOptions();
		});
		world.getConnection().waitForServerboundPackets();
		server.runOnServer(s -> s.getPlayerList().setViewDistance(16));
		Block grayConcrete = BuiltInRegistries.BLOCK.getValue(Identifier.parse("minecraft:gray_concrete"));
		Block yellowConcrete = BuiltInRegistries.BLOCK.getValue(Identifier.parse("minecraft:yellow_concrete"));
		Map<String, Block> marks = Map.of(
				"enemy_outpost", Blocks.DARK_OAK_PLANKS, "enemy_base", grayConcrete,
				"ally_camp", Blocks.OAK_PLANKS, "bunker", Blocks.DEEPSLATE_BRICKS,
				"enemy_fortress", grayConcrete, "enemy_airfield", grayConcrete,
				"enemy_factory", Blocks.BRICKS);
		Map<String, Integer> garrisons = Map.of(
				"enemy_fortress", 28, "enemy_airfield", 26, "enemy_factory", 26);
		int x = 200;
		for (String name : List.of("enemy_outpost", "enemy_base", "ally_camp", "bunker",
				"enemy_fortress", "enemy_airfield", "enemy_factory")) {
			server.runCommand("kill @e[type=!minecraft:player]");
			server.runCommand("gamemode spectator @p");
			server.runCommand("tp @p " + x + " -40 8 0 45");
			// Wait for submitted visible meshes, not unloaded off-screen corners of the view square.
			world.getConnection().waitForChunksRender(false);
			context.waitTicks(20);
			int centre = x;
			// /place structure requires every chunk of its (randomly rotated) bounds loaded.
			server.runOnServer(s -> {
				for (int cx = Math.floorDiv(centre - 110, 16); cx <= Math.floorDiv(centre + 110, 16); cx++) {
					for (int cz = -7; cz <= 7; cz++) s.overworld().getChunk(cx, cz);
				}
			});
			// This exercises the registered worldgen structure/pool, not /place template.
			server.runCommand("place structure warfare:" + name + " " + x + " -60 8");
			context.waitTicks(5);
			boolean large = garrisons.containsKey(name);
			int radius = large ? 110 : 48;
			int maxY = name.equals("bunker") ? 40 : -20;
			Block mark = marks.get(name);
			int[] stats = server.computeOnServer(s -> {
				int[] result = {0, 0, 0, Integer.MAX_VALUE, Integer.MIN_VALUE,
						Integer.MAX_VALUE, Integer.MIN_VALUE, 0, 0, 0};
				for (BlockPos pos : BlockPos.betweenClosed(centre - radius, -64, 8 - radius,
						centre + radius, maxY, 8 + radius)) {
					var state = s.overworld().getBlockState(pos);
					if (state.is(mark)) result[0]++;
					if (state.is(yellowConcrete)
							&& s.overworld().getBlockState(pos.above()).is(Blocks.SEA_LANTERN)) {
						result[7] += pos.getX();
						result[8] += pos.getZ();
						result[9]++;
					}
					if (s.overworld().getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest) {
						result[1]++;
						// Reading the inventory resolves the structure's actual loot table.
						if (!chest.isEmpty()) result[2]++;
					}
					if (pos.getY() <= -60 || state.isAir()) continue;
					result[3] = Math.min(result[3], pos.getX());
					result[4] = Math.max(result[4], pos.getX());
					result[5] = Math.min(result[5], pos.getZ());
					result[6] = Math.max(result[6], pos.getZ());
				}
				return result;
			});
			this.check(stats[0] > (large ? 200 : 20), name + " blocks placed: " + stats[0]);
			int[] soldiers = server.computeOnServer(s -> {
				var found = s.overworld().getEntitiesOfClass(dev.warfare.entity.SoldierEntity.class,
						new AABB(centre - radius, -64, 8 - radius, centre + radius, maxY + 5, 8 + radius), e -> true);
				// Freeze only after worldgen spawned them; keep screenshots reproducible.
				found.forEach(e -> e.setNoAi(true));
				return new int[] {found.size(), (int) found.stream().filter(e -> !e.isAlly()).count(),
						(int) found.stream().filter(e -> e.isPersistenceRequired()).count()};
			});
			this.check(soldiers[0] >= garrisons.getOrDefault(name, 2),
					name + " placed with soldiers: " + soldiers[0]);
			if (large) {
				this.check(stats[9] == 2, name + " entrance located");
				this.check(soldiers[0] > 0 && soldiers[1] == soldiers[0], name + " garrison is hostile");
				this.check(soldiers[0] > 0 && soldiers[2] == soldiers[0], name + " garrison persists");
				this.check(stats[1] >= 8, name + " loot chests placed: " + stats[1]);
				this.check(stats[2] >= 8 && stats[2] == stats[1], name + " loot chests generate supplies: " + stats[2]);
				int footprint = Math.max(stats[4] - stats[3], stats[6] - stats[5]);
				this.check(footprint >= 64, name + " large footprint: " + footprint);
			}
			if (stats[0] > 0 && !name.equals("bunker")) {
				int size = Math.max(stats[4] - stats[3], stats[6] - stats[5]);
				// A matching three-quarter overview for both the old base and new sites.
				double distance = size * .65 + 8;
				server.runCommand("tp @p " + (stats[3] - distance) + " " + (-55 + size * .85)
						+ " " + (stats[5] - distance) + " -45 30");
				// Wait for submitted visible meshes, not unloaded off-screen corners of the view square.
			world.getConnection().waitForChunksRender(false);
				context.waitTicks(40);
				context.takeScreenshot("structure_" + name);
				if (large && stats[9] == 2) {
					// Find the two lit gateposts so the view follows worldgen's rotation.
					double gateX = stats[7] / 2.0, gateZ = stats[8] / 2.0;
					double dx = gateX - (stats[3] + stats[4]) / 2.0;
					double dz = gateZ - (stats[5] + stats[6]) / 2.0;
					int dirX = Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? 1 : -1) : 0;
					int dirZ = dirX == 0 ? (dz > 0 ? 1 : -1) : 0;
					int yaw = dirX == 1 ? 90 : dirX == -1 ? -90 : dirZ == 1 ? 180 : 0;
					server.runCommand("tp @p " + (gateX + dirX * 20) + " -42 "
							+ (gateZ + dirZ * 20) + " " + yaw + " 25");
					context.waitTicks(30);
					context.takeScreenshot("structure_" + name + "_entrance");
					int localX = name.equals("enemy_fortress") ? 32 : name.equals("enemy_airfield") ? 23 : 18;
					int localZ = name.equals("enemy_fortress") ? 19 : name.equals("enemy_airfield") ? 20 : 38;
					int insideX = dirZ == 1 ? stats[3] + localX : dirZ == -1 ? stats[4] - localX
							: dirX == 1 ? stats[3] + localZ : stats[4] - localZ;
					int insideZ = dirZ == 1 ? stats[5] + localZ : dirZ == -1 ? stats[6] - localZ
							: dirX == 1 ? stats[6] - localX : stats[5] + localX;
					server.runCommand("tp @p " + (insideX + .5) + " -58 " + (insideZ + .5) + " " + yaw + " 8");
					context.waitTicks(30);
					context.takeScreenshot("structure_" + name + "_interior");
				}
			}
			x += 300;
		}
		server.runCommand("kill @e[type=!minecraft:player]");
		context.runOnClient(c -> {
			c.options.renderDistance().set(oldRenderDistance);
			c.options.broadcastOptions();
		});
		server.runOnServer(s -> s.getPlayerList().setViewDistance(oldViewDistance));
	}
}
