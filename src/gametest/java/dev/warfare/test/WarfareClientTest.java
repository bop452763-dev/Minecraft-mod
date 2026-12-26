package dev.warfare.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.warfare.client.BlueprintScreen;
import dev.warfare.client.GunController;
import dev.warfare.item.GunSpec;
import dev.warfare.registry.ModItems;
import java.io.IOException;
import java.io.InputStreamReader;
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

			this.data(server);
			this.guns(context, world, server);
			this.shooting(context, world, server);
			this.grenades(context, world, server);
			this.soldiers(context, world, server);
			this.gear(context, world, server);
			this.structures(context, world, server);
			this.crafting(server);
			this.loot(context, server);
			this.damage(context, server);
			this.sides(context, server);
			this.russian(context, server);
		}
		if (!this.failures.isEmpty()) throw new AssertionError("Failed checks: " + this.failures);
	}

	/** Recipes, loot tables and structures are loaded from the data pack. */
	private void data(TestServerContext server) {
		long recipes = server.computeOnServer(s -> s.getRecipeManager().getRecipes().stream()
				.filter(r -> r.id().identifier().getNamespace().equals("warfare")).count());
		this.check(recipes == 40, "recipes loaded: " + recipes);
		int structures = server.computeOnServer(s -> (int) s.registryAccess().lookupOrThrow(Registries.STRUCTURE).keySet()
				.stream().filter(k -> k.getNamespace().equals("warfare")).count());
		this.check(structures == 4, "structures registered: " + structures);
		for (String table : List.of("outpost", "camp", "armory", "bunker")) {
			boolean found = server.computeOnServer(s -> s.reloadableRegistries().lookup().lookupOrThrow(Registries.LOOT_TABLE)
					.listElementIds().anyMatch(k -> k.identifier().toString().equals("warfare:chests/" + table)));
			this.check(found, "loot table " + table);
		}
	}

	/** Every recipe can really be crafted, and the blueprint stays in the grid. */
	private void crafting(TestServerContext server) {
		String[] names = {"aa12", "ak74", "ammo_12g", "ammo_338", "ammo_40mm", "ammo_50ae", "ammo_50bmg", "ammo_556", "ammo_762x39", "ammo_762x51", "ammo_9mm", "ammo_rocket", "assault_helmet", "aug", "awp", "camo_pants", "combat_helmet", "deagle", "frag_grenade", "gas_mask", "ghillie_cloak", "glock17", "juggernaut_vest", "m249", "m32", "m4a1", "m82", "m870", "molotov", "mp5", "nvg_helmet", "p90", "plate_carrier", "rpg7", "scar", "smoke_grenade", "svd", "tactical_boots", "tripwire_kit", "uzi"};
		for (String name : names) {
			String problem = server.computeOnServer(s -> {
				JsonObject json;
				try (var in = WarfareClientTest.class.getResourceAsStream("/data/warfare/recipe/" + name + ".json")) {
					json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
				} catch (IOException e) {
					return e.toString();
				}
				List<ItemStack> grid = new ArrayList<>();
				var pattern = json.getAsJsonArray("pattern");
				int width = pattern.get(0).getAsString().length();
				for (var row : pattern) {
					for (char key : row.getAsString().toCharArray()) {
						if (key == ' ') {
							grid.add(ItemStack.EMPTY);
							continue;
						}
						String id = json.getAsJsonObject("key").get(String.valueOf(key)).getAsString()
								.replace("#minecraft:planks", "minecraft:oak_planks")
								.replace("#minecraft:wool", "minecraft:white_wool")
								.replace("#minecraft:leaves", "minecraft:oak_leaves");
						grid.add(new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id))));
					}
				}
				CraftingInput input = CraftingInput.of(width, pattern.size(), grid);
				var found = s.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, s.overworld());
				if (found.isEmpty()) return "no match";
				ItemStack result = found.get().value().assemble(input);
				String wanted = json.getAsJsonObject("result").get("id").getAsString();
				if (!BuiltInRegistries.ITEM.getKey(result.getItem()).toString().equals(wanted)) return "gives " + result;
				boolean blueprint = grid.stream().anyMatch(i -> ModItems.BLUEPRINTS.contains(i.getItem()));
				boolean kept = found.get().value().getRemainingItems(input).stream()
						.anyMatch(i -> ModItems.BLUEPRINTS.contains(i.getItem()));
				return blueprint && !kept ? "blueprint used up" : "";
			});
			if (!problem.isEmpty()) this.check(false, "recipe " + name + ": " + problem);
		}
		this.check(true, "crafted recipes: " + names.length);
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
		// Reloads, sampled along the way so the animation can be looked at.
		server.runCommand("gamemode survival @p");
		this.reload(context, server, GunSpec.AK74, 6, 11, 17, 24, 30, 37, 41, 46);
		this.reload(context, server, GunSpec.GLOCK17, 6, 10, 16, 22, 24, 26);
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
		server.runCommand("item replace entity @p weapon.mainhand with warfare:m4a1[warfare:ammo=30]");
		context.runOnClient(c -> c.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
		context.waitTicks(20);
		context.takeScreenshot("gear_third_person");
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

	private void structures(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server) {
		Map<String, Block> marks = Map.of("enemy_outpost", Blocks.DARK_OAK_PLANKS, "enemy_base", BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.parse("minecraft:gray_concrete")),
				"ally_camp", Blocks.OAK_PLANKS, "bunker", Blocks.DEEPSLATE_BRICKS);
		int x = 200;
		for (String name : List.of("enemy_outpost", "enemy_base", "ally_camp", "bunker")) {
			server.runCommand("kill @e[type=!minecraft:player]");
			server.runCommand("gamemode spectator @p");
			server.runCommand("tp @p " + x + " -40 8 0 45");
			context.waitTicks(40);
			server.runCommand("place structure warfare:" + name + " " + x + " -60 8");
			context.waitTicks(20);
			int centre = x;
			Block mark = marks.get(name);
			// The structure is turned at random, so find where it ended up.
			int placed = server.computeOnServer(s -> {
				int found = 0;
				for (BlockPos pos : BlockPos.betweenClosed(centre - 48, -64, -48, centre + 48, 40, 64)) {
					if (s.overworld().getBlockState(pos).is(mark)) found++;
				}
				return found;
			});
			this.check(placed > 20, name + " blocks placed: " + placed);
			int soldiers = server.computeOnServer(s -> s.overworld().getEntitiesOfClass(dev.warfare.entity.SoldierEntity.class,
					new AABB(centre - 50, -64, -50, centre + 50, 45, 70), e -> true).size());
			this.check(soldiers >= 2, name + " placed with soldiers: " + soldiers);
			if (placed > 0 && !name.equals("bunker")) {
				// The structure is turned at random: everything above the flat ground belongs to it.
				int[] box = server.computeOnServer(s -> {
					int[] found = {Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE};
					for (BlockPos pos : BlockPos.betweenClosed(centre - 48, -60, -48, centre + 48, -45, 64)) {
						if (s.overworld().getBlockState(pos).isAir()) continue;
						found[0] = Math.min(found[0], pos.getX());
						found[1] = Math.max(found[1], pos.getX());
						found[2] = Math.min(found[2], pos.getZ());
						found[3] = Math.max(found[3], pos.getZ());
					}
					return found;
				});
				int size = Math.max(box[1] - box[0], box[3] - box[2]);
				server.runCommand("tp @p " + (box[0] + box[1]) / 2 + " " + (-50 + size * 2 / 3) + " "
						+ (box[2] - size / 3 - 4) + " 0 40");
				context.waitTicks(40);
				context.takeScreenshot("structure_" + name);
			}
			x += 120;
		}
		server.runCommand("kill @e[type=!minecraft:player]");
	}
}
