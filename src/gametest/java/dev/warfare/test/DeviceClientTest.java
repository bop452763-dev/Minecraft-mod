package dev.warfare.test;

import dev.warfare.client.C4Screen;
import dev.warfare.client.DefuseScreen;
import dev.warfare.client.Detector;
import dev.warfare.client.GunController;
import dev.warfare.combat.Smoke;
import dev.warfare.entity.DeviceEntity;
import dev.warfare.entity.DeviceKind;
import dev.warfare.entity.TripwireEntity;
import dev.warfare.registry.ModEntities;
import dev.warfare.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Mines, C4, the sapper's kit and detector, poison gas and the gas mask, played through as a player would. */
public class DeviceClientTest implements FabricClientGameTest {
	private final List<String> failures = new ArrayList<>();

	private void check(boolean ok, String what) {
		System.out.println("[warfare-test] " + (ok ? "PASS " : "FAIL ") + what);
		if (!ok) this.failures.add(what);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		try (var world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			TestServerContext server = world.getServer();
			server.runCommand("time set noon");
			server.runCommand("weather clear");
			server.runCommand("difficulty normal");
			this.placing(context, server);
			this.detector(context, server);
			this.defusing(context, server);
			this.triggers(context, server);
			this.charges(context, server);
			this.tripwire(context, server);
			this.gas(context, server);
		}
		if (!this.failures.isEmpty()) throw new AssertionError("Failed checks: " + this.failures);
	}

	// ------------------------------------------------------------------ helpers

	private static int devices(TestServerContext server, DeviceKind kind) {
		return server.computeOnServer(s -> s.overworld().getEntities(ModEntities.DEVICES.get(kind), e -> true).size());
	}

	/** A device put into the world without anyone's hand; owned by the player only when asked. */
	private static void spawn(TestServerContext server, DeviceKind kind, double x, double y, double z, Direction face,
			boolean owned) {
		server.runOnServer(s -> s.overworld().addFreshEntity(DeviceEntity.create(s.overworld(), kind, new Vec3(x, y, z), face,
				owned ? s.getPlayerList().getPlayers().getFirst() : null)));
	}

	private static void look(ClientGameTestContext context, TestServerContext server, double x, double y, double z,
			double atX, double atY, double atZ) {
		// From the eyes: "tp ... facing" would aim from the feet.
		double dx = atX - x, dy = atY - (y + 1.62), dz = atZ - z;
		double yaw = Math.toDegrees(Math.atan2(dz, dx)) - 90;
		double pitch = -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
		server.runCommand(String.format(Locale.ROOT, "tp @p %.2f %.2f %.2f %.2f %.2f", x, y, z, yaw, pitch));
		context.waitTicks(8);
	}

	private static void use(ClientGameTestContext context) {
		context.getInput().pressKey(o -> o.keyUse);
		context.waitTicks(8);
	}

	private static void hold(ClientGameTestContext context, TestServerContext server, String item) {
		server.runCommand("item replace entity @p weapon.mainhand with " + item);
		context.waitTicks(6);
	}

	private static int held(TestServerContext server) {
		return server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getMainHandItem().getCount());
	}

	private static void clear(ClientGameTestContext context, TestServerContext server) {
		context.setScreen(() -> null);
		server.runCommand("kill @e[type=!minecraft:player]");
		server.runCommand("effect clear @p");
		server.runCommand("clear @p");
		context.waitTicks(30);
	}

	private static int recovered(TestServerContext server, Item item) {
		return server.computeOnServer(s -> {
			var player = s.getPlayerList().getPlayers().getFirst();
			int count = player.getInventory().countItem(item);
			for (ItemEntity entity : s.overworld().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(12),
					e -> e.getItem().is(item))) {
				count += entity.getItem().getCount();
			}
			return count;
		});
	}

	private static boolean defusing(ClientGameTestContext context) {
		return context.computeOnClient(c -> c.gui.screen() instanceof DefuseScreen);
	}

	/** Stops the marker in the middle of the green zone until the screen is gone. */
	private static void solve(ClientGameTestContext context) {
		for (int i = 0; i < 8 && defusing(context); i++) {
			context.runOnClient(c -> {
				if (c.gui.screen() instanceof DefuseScreen screen) screen.press(screen.state().center());
			});
			context.waitTicks(8);
		}
		context.waitTicks(30);
	}

	// ------------------------------------------------------------------ scenarios

	/** Every device is laid with its item: mines on the floor, C4 and the contact mine on a wall too. */
	private void placing(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("gamemode survival @p");
		server.runCommand("clear @p");
		server.runCommand("fill -5 -60 5 5 -58 5 minecraft:stone_bricks");
		context.waitTicks(10);
		DeviceKind[] floor = {DeviceKind.MINE_AP, DeviceKind.MINE_FRAG, DeviceKind.MINE_CONTACT, DeviceKind.MINE_SIGNAL,
				DeviceKind.MINE_GAS};
		for (int i = 0; i < floor.length; i++) {
			int x = -4 + i * 2;
			hold(context, server, "warfare:" + floor[i].id + " 2");
			look(context, server, x + 0.5, -60, 0.5, x + 0.5, -60, 2.5);
			use(context);
			this.check(devices(server, floor[i]) == 1 && held(server) == 1,
					floor[i].id + " is laid on the ground and used up: " + devices(server, floor[i]) + ", left " + held(server));
		}
		// From beyond the row on the floor: standing on one's own pressure mine would set it off.
		hold(context, server, "warfare:mine_ap 1");
		look(context, server, -3.5, -60, 3.4, -3.5, -59, 5);
		use(context);
		this.check(devices(server, DeviceKind.MINE_AP) == 1 && held(server) == 1, "a pressure mine is refused on a wall");
		hold(context, server, "warfare:c4_charge 1");
		look(context, server, 0.5, -60, 3.4, 0.5, -58.9, 5);
		use(context);
		boolean north = server.computeOnServer(s -> {
			var charges = s.overworld().getEntities(ModEntities.DEVICES.get(DeviceKind.C4), e -> true);
			return charges.size() == 1 && charges.getFirst().face() == Direction.NORTH;
		});
		this.check(north, "C4 sticks to a wall");
		hold(context, server, "warfare:mine_contact 1");
		look(context, server, -1.5, -60, 3.4, -1.5, -58.9, 5);
		use(context);
		this.check(devices(server, DeviceKind.MINE_CONTACT) == 2, "the contact mine sticks to a wall");
		boolean alive = server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().isAlive());
		this.check(alive, "laying mines is safe for the one who does it");

		server.runCommand("clear @p");
		server.runCommand("gamemode creative @p");
		look(context, server, 0.5, -58.6, -1.6, 0.5, -60.2, 3.5);
		context.waitTicks(20);
		context.takeScreenshot("new_dev_00_placed");
		look(context, server, -1.0, -60, 1.0, -2.5, -59.9, 2.5);
		context.takeScreenshot("new_dev_01_close");

		// Every new item's icon at once.
		String[] items = {"mine_ap", "mine_frag", "mine_contact", "mine_signal", "mine_gas", "c4_charge", "detonator",
				"mine_detector", "defusal_kit", "gas_grenade", "gas_mask", "blueprint_mines", "blueprint_sapper"};
		server.runCommand("setblock 0 -60 -4 minecraft:chest[facing=south]");
		for (int i = 0; i < items.length; i++) {
			server.runCommand("item replace block 0 -60 -4 container." + i + " with warfare:" + items[i]);
		}
		server.runCommand("gamemode survival @p");
		look(context, server, 0.5, -60, -2.2, 0.5, -59.5, -3.5);
		use(context);
		context.waitTicks(10);
		context.takeScreenshot("new_dev_02_icons");
		context.setScreen(() -> null);
		server.runCommand("setblock 0 -60 -4 minecraft:air");
		server.runCommand("gamemode creative @p");
	}

	private void detector(ClientGameTestContext context, TestServerContext server) {
		hold(context, server, "warfare:mine_detector");
		look(context, server, 0.5, -60, -2.0, 0.5, -59.9, 3);
		context.waitTicks(30);
		int found = context.computeOnClient(c -> Detector.found());
		this.check(found == 7, "the detector finds every device around: " + found);
		context.takeScreenshot("new_dev_03_detector");
		// Through a wall.
		server.runCommand("fill -5 -60 1 5 -58 1 minecraft:oak_planks");
		context.waitTicks(20);
		context.takeScreenshot("new_dev_04_detector_wall");
		server.runCommand("fill -5 -60 1 5 -58 1 minecraft:air");
		clear(context, server);
		server.runCommand("fill -5 -60 5 5 -58 5 minecraft:air");
		int left = context.computeOnClient(c -> Detector.found());
		this.check(left == 0, "without the detector nothing is read: " + left);
	}

	private void defusing(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("gamemode survival @p");
		spawn(server, DeviceKind.MINE_AP, 20.5, -60, 2.5, Direction.UP, false);
		hold(context, server, "warfare:defusal_kit");
		look(context, server, 20.5, -60, 0.6, 20.5, -59.9, 2.5);
		use(context);
		this.check(defusing(context), "the kit opens the defusal screen");
		context.takeScreenshot("new_dev_05_defuse");
		context.getInput().pressKey(o -> o.keyJump);
		context.waitTicks(8);
		int steps = context.computeOnClient(c -> c.gui.screen() instanceof DefuseScreen screen
				? screen.state().stage() + screen.state().mistakes() : -1);
		this.check(steps == 1, "the jump key stops the marker: " + steps);
		context.takeScreenshot("new_dev_06_defuse_step");
		solve(context);
		this.check(devices(server, DeviceKind.MINE_AP) == 0 && !defusing(context), "the mine is defused");
		this.check(recovered(server, ModItems.device(DeviceKind.MINE_AP)) == 1, "a defused mine gives itself back");

		// Two slips set it off.
		clear(context, server);
		server.runCommand("gamemode creative @p");
		spawn(server, DeviceKind.MINE_FRAG, 20.5, -60, 4.5, Direction.UP, false);
		hold(context, server, "warfare:defusal_kit");
		look(context, server, 20.5, -60, 0.6, 20.5, -59.7, 4.5);
		use(context);
		this.check(defusing(context), "a fragmentation mine can be worked on from four blocks");
		for (int i = 0; i < 2 && defusing(context); i++) {
			context.runOnClient(c -> {
				if (c.gui.screen() instanceof DefuseScreen screen) screen.press(screen.state().center() > 0.5f ? 0f : 1f);
			});
			context.waitTicks(8);
		}
		context.waitTicks(4);
		context.takeScreenshot("new_dev_07_defuse_failed");
		this.check(devices(server, DeviceKind.MINE_FRAG) == 0, "two slips set the mine off");
		context.waitTicks(30);
		this.check(!defusing(context), "the screen closes after the blast");

		// Closing the screen gives the work up.
		clear(context, server);
		spawn(server, DeviceKind.MINE_SIGNAL, 20.5, -60, 4.5, Direction.UP, true);
		hold(context, server, "warfare:defusal_kit");
		look(context, server, 20.5, -60, 1.6, 20.5, -59.8, 4.5);
		use(context);
		context.setScreen(() -> null);
		context.waitTicks(8);
		boolean working = server.computeOnServer(s -> dev.warfare.combat.Defusal.isDefusing(s.getPlayerList().getPlayers().getFirst()));
		this.check(!working && devices(server, DeviceKind.MINE_SIGNAL) == 1, "closing the screen stops the work");
		clear(context, server);
	}

	/** Who sets each mine off; pigs stand in for the enemy. */
	private void triggers(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("gamemode creative @p");
		server.runCommand("tp @p 60.5 -50 -20.5 0 20");
		spawn(server, DeviceKind.MINE_AP, 30.5, -60, 10.5, Direction.UP, false);
		spawn(server, DeviceKind.MINE_FRAG, 45.5, -60, 10.5, Direction.UP, false);
		server.runCommand("setblock 60 -60 11 minecraft:stone");
		spawn(server, DeviceKind.MINE_CONTACT, 60.5, -59.5, 11.0, Direction.NORTH, false);
		spawn(server, DeviceKind.MINE_SIGNAL, 75.5, -60, 10.5, Direction.UP, false);
		spawn(server, DeviceKind.MINE_GAS, 90.5, -60, 10.5, Direction.UP, false);
		context.waitTicks(80);
		this.check(devices(server, DeviceKind.MINE_AP) == 1 && devices(server, DeviceKind.MINE_FRAG) == 1
				&& devices(server, DeviceKind.MINE_CONTACT) == 1 && devices(server, DeviceKind.MINE_SIGNAL) == 1
				&& devices(server, DeviceKind.MINE_GAS) == 1, "armed mines wait quietly");

		server.runCommand("summon minecraft:pig 30.5 -60 10.5 {NoAI:1b,Tags:[\"ap\"]}");
		server.runCommand("summon minecraft:pig 47.5 -60 10.5 {NoAI:1b}");
		server.runCommand("summon minecraft:pig 60.5 -60 10.6 {NoAI:1b}");
		server.runCommand("summon minecraft:pig 77.5 -60 10.5 {NoAI:1b}");
		server.runCommand("summon minecraft:pig 92.0 -60 10.5 {NoAI:1b}");
		context.waitTicks(100);
		this.check(devices(server, DeviceKind.MINE_AP) == 0, "a pressure mine goes off underfoot");
		this.check(devices(server, DeviceKind.MINE_FRAG) == 0, "a fragmentation mine goes off when walked past");
		this.check(devices(server, DeviceKind.MINE_CONTACT) == 0, "a contact mine goes off at a touch");
		this.check(pigs(server, 47, 10, pig -> pig.getHealth() >= pig.getMaxHealth()) == 0, "the burst wounds");
		this.check(devices(server, DeviceKind.MINE_SIGNAL) == 0
				&& pigs(server, 77, 10, pig -> pig.hasEffect(MobEffects.GLOWING) && pig.getHealth() >= pig.getMaxHealth()) == 1,
				"a signal mine marks without harming");
		this.check(devices(server, DeviceKind.MINE_GAS) == 0 && pigs(server, 92, 10, pig -> pig.hasEffect(MobEffects.POISON)) == 1,
				"a gas mine poisons");

		// Its owner walks past a proximity mine; a blast sets off the mines beside it.
		clear(context, server);
		spawn(server, DeviceKind.MINE_FRAG, 30.5, -60, 30.5, Direction.UP, true);
		context.waitTicks(70);
		server.runCommand("tp @p 32.0 -60 30.5 0 0");
		context.waitTicks(30);
		this.check(devices(server, DeviceKind.MINE_FRAG) == 1, "the owner does not set off his own proximity mine");
		server.runCommand("tp @p 60.5 -50 -20.5 0 20");
		spawn(server, DeviceKind.MINE_AP, 45.5, -60, 30.5, Direction.UP, false);
		spawn(server, DeviceKind.MINE_AP, 47.0, -60, 30.5, Direction.UP, false);
		context.waitTicks(70);
		server.runCommand("summon minecraft:pig 45.3 -60 30.5 {NoAI:1b}");
		context.waitTicks(30);
		this.check(devices(server, DeviceKind.MINE_AP) == 0, "one mine sets off the next: " + devices(server, DeviceKind.MINE_AP));
		clear(context, server);
		server.runCommand("setblock 60 -60 11 minecraft:air");
	}

	private static int pigs(TestServerContext server, int x, int z, java.util.function.Predicate<LivingEntity> wanted) {
		return server.computeOnServer(s -> s.overworld().getEntitiesOfClass(LivingEntity.class,
				new AABB(x - 1, -62, z - 1, x + 2, -57, z + 2),
				e -> BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath().equals("pig") && wanted.test(e)).size());
	}

	private void charges(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("gamemode creative @p");
		server.runCommand("fill -5 -60 45 5 -57 45 minecraft:stone_bricks");
		look(context, server, 0.5, -60, 41.5, 0.5, -58.9, 45);
		hold(context, server, "warfare:c4_charge");
		use(context);
		this.check(devices(server, DeviceKind.C4) == 1, "a charge is set");
		look(context, server, 0.5, -60, 43.0, 0.5, -58.9, 45);
		context.takeScreenshot("new_dev_08_c4_on_wall");
		hold(context, server, "minecraft:air");
		use(context);
		boolean screen = context.computeOnClient(c -> c.gui.screen() instanceof C4Screen);
		this.check(screen, "a charge shows its state");
		context.takeScreenshot("new_dev_09_c4_idle");
		// The first timer button, ten seconds.
		int width = context.computeOnClient(c -> c.getWindow().getGuiScaledWidth());
		int height = context.computeOnClient(c -> c.getWindow().getGuiScaledHeight());
		double scale = context.computeOnClient(c -> (double) c.getWindow().getGuiScale());
		context.getInput().setCursorPos((width / 2 - 110 + 40) * scale, (Math.max(4, height / 2 - 75) + 77) * scale);
		context.waitTick();
		context.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(20);
		int timer = server.computeOnServer(s -> s.overworld().getEntities(ModEntities.DEVICES.get(DeviceKind.C4), e -> true)
				.getFirst().timer());
		this.check(timer > 100 && timer <= 200, "the timer button starts the countdown: " + timer);
		context.takeScreenshot("new_dev_10_c4_countdown");
		context.setScreen(() -> null);

		// The remote does not wait for the timer.
		look(context, server, 0.5, -59, 34.0, 0.5, -59, 45);
		hold(context, server, "warfare:detonator");
		context.getInput().pressKey(o -> o.keyUse);
		context.waitTicks(14);
		this.check(devices(server, DeviceKind.C4) == 0, "the detonator sets the charge off");
		context.takeScreenshot("new_dev_11_c4_blast");
		context.waitTicks(40);
		context.takeScreenshot("new_dev_12_c4_smoke");
		boolean wall = server.computeOnServer(s -> !s.overworld().getBlockState(new BlockPos(0, -59, 45)).isAir());
		this.check(wall, "the blast leaves blocks standing");

		// A running charge can be defused, and left alone it goes off by itself.
		clear(context, server);
		spawn(server, DeviceKind.C4, 20.5, -60, 45.5, Direction.UP, false);
		server.runOnServer(s -> s.overworld().getEntities(ModEntities.DEVICES.get(DeviceKind.C4), e -> true).getFirst()
				.setTimer(600));
		hold(context, server, "warfare:defusal_kit");
		look(context, server, 20.5, -60, 42.6, 20.5, -59.9, 45.5);
		use(context);
		this.check(defusing(context), "a running charge can be worked on");
		context.takeScreenshot("new_dev_13_c4_defuse");
		solve(context);
		this.check(devices(server, DeviceKind.C4) == 0 && recovered(server, ModItems.device(DeviceKind.C4)) == 1,
				"a defused charge gives itself back");
		clear(context, server);
		server.runCommand("tp @p 60.5 -50 20.5 0 20");
		spawn(server, DeviceKind.C4, 20.5, -60, 45.5, Direction.UP, false);
		server.runOnServer(s -> s.overworld().getEntities(ModEntities.DEVICES.get(DeviceKind.C4), e -> true).getFirst()
				.setTimer(40));
		context.waitTicks(70);
		this.check(devices(server, DeviceKind.C4) == 0, "the timer sets the charge off");
		server.runCommand("fill -5 -60 45 5 -57 45 minecraft:air");
	}

	private void tripwire(ClientGameTestContext context, TestServerContext server) {
		clear(context, server);
		server.runCommand("gamemode creative @p");
		server.runCommand("tp @p 120.5 -60 -5.5 0 0");
		context.waitTicks(5);
		server.runOnServer(s -> s.overworld().addFreshEntity(TripwireEntity.create(s.overworld(), new Vec3(120.5, -59.9, 4.5),
				new Vec3(124.5, -59.9, 4.5), s.getPlayerList().getPlayers().getFirst(), 0)));
		hold(context, server, "warfare:defusal_kit");
		look(context, server, 120.5, -60, 2.2, 120.5, -59.75, 4.5);
		use(context);
		this.check(defusing(context), "the kit works on a tripwire");
		solve(context);
		int wires = server.computeOnServer(s -> s.overworld().getEntities(ModEntities.TRIPWIRE, e -> true).size());
		this.check(wires == 0, "the tripwire is taken down: " + wires);
	}

	private void gas(ClientGameTestContext context, TestServerContext server) {
		clear(context, server);
		server.runCommand("gamemode survival @p");
		server.runCommand("tp @p 160.5 -60 0.5 0 35");
		hold(context, server, "warfare:gas_grenade 3");
		context.takeScreenshot("new_dev_14_gas_grenade");
		// Thrown steeply, so that the grenade comes to rest close by.
		server.runCommand("tp @p 160.5 -60 0.5 0 75");
		context.waitTicks(5);
		context.getInput().pressKey(o -> o.keyUse);
		context.waitTicks(4);
		server.runCommand("item replace entity @p weapon.mainhand with minecraft:air");
		server.runCommand("gamemode creative @p");
		server.runCommand("tp @p 160.5 -55 -16.5 0 12");
		context.waitTicks(60);
		context.takeScreenshot("new_dev_14b_gas_spreading");
		context.waitTicks(160);
		context.takeScreenshot("new_dev_15_gas_cloud");

		// Where the grenade came to rest, inside the cloud.
		server.runCommand("gamemode survival @p");
		server.runCommand("tp @p 160.5 -60 5.5 0 0");
		context.waitTicks(25);
		boolean inside = server.computeOnServer(s -> {
			var player = s.getPlayerList().getPlayers().getFirst();
			return Smoke.inGas(s.overworld(), player.getEyePosition()) && player.hasEffect(MobEffects.POISON)
					&& player.hasEffect(MobEffects.NAUSEA) && player.hasEffect(MobEffects.SLOWNESS);
		});
		this.check(inside, "gas poisons without a mask");
		context.takeScreenshot("new_dev_16_in_gas");

		server.runCommand("give @p warfare:gas_mask");
		context.waitTicks(5);
		context.getInput().pressKey(GunController.maskKey);
		context.waitTicks(5);
		boolean worn = server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst()
				.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.GAS_MASK));
		this.check(worn, "the mask key puts the mask on");
		server.runCommand("effect clear @p");
		context.waitTicks(30);
		boolean safe = server.computeOnServer(s -> {
			var player = s.getPlayerList().getPlayers().getFirst();
			return Smoke.inGas(s.overworld(), player.getEyePosition()) && !player.hasEffect(MobEffects.POISON)
					&& !player.hasEffect(MobEffects.SLOWNESS);
		});
		this.check(safe, "the mask keeps the gas out");
		context.takeScreenshot("new_dev_17_mask_view");

		server.runCommand("tp @p 190.5 -60 0.5 0 0");
		server.runCommand("summon minecraft:armor_stand 190.5 -60 3.0 {Rotation:[180f,0f],equipment:{head:{id:\"warfare:gas_mask\",count:1}}}");
		context.waitTicks(30);
		context.takeScreenshot("new_dev_18_mask_stand");
		context.runOnClient(c -> c.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		server.runCommand("kill @e[type=minecraft:armor_stand]");
		context.waitTicks(20);
		context.takeScreenshot("new_dev_19_mask_third_person");
		context.runOnClient(c -> c.options.setCameraType(CameraType.FIRST_PERSON));
		context.getInput().pressKey(GunController.maskKey);
		context.waitTicks(5);
		boolean off = server.computeOnServer(s -> {
			var player = s.getPlayerList().getPlayers().getFirst();
			return player.getItemBySlot(EquipmentSlot.HEAD).isEmpty()
					&& player.getInventory().countItem(ModItems.GAS_MASK) == 1;
		});
		this.check(off, "the mask key takes the mask off again");
		this.check(BuiltInRegistries.ITEM.getKey(ModItems.GAS_GRENADE).getPath().equals("gas_grenade"), "gas grenade registered");
		clear(context, server);
		server.runCommand("gamemode creative @p");
	}
}
