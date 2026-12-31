package dev.warfare.test;

import dev.warfare.combat.Blast;
import dev.warfare.client.particle.SmokeParticle;
import dev.warfare.combat.Smoke;
import dev.warfare.combat.SmokeProfile;
import dev.warfare.entity.GrenadeEntity;
import dev.warfare.entity.RocketEntity;
import dev.warfare.entity.SoldierEntity;
import dev.warfare.entity.SoldierRole;
import dev.warfare.registry.ModEntities;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Separate from the large weapon matrix so smoke can also be exercised locally in isolation. */
public class SmokeClientTest implements FabricClientGameTest {
	private int checks;

	private void check(boolean ok, String description) {
		System.out.println("[warfare-smoke-test] " + (ok ? "PASS " : "FAIL ") + description);
		if (!ok) throw new AssertionError(description);
		this.checks++;
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		this.check(context.computeOnClient(c -> !SmokeParticle.CLOUD_LAYER.pipeline().getDepthStencilState().writeDepth()),
				"soft smoke layers never punch transparent depth holes through each other");
		this.manyClouds(context);
		this.lifecycleAndSources(context);
		System.out.println("[warfare-smoke-test] completed " + this.checks + " checks");
	}

	private void configure(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("time set noon");
		server.runCommand("weather clear");
		server.runCommand("gamemode creative @p");
		context.runOnClient(c -> {
			c.options.renderDistance().set(6);
			c.options.framerateLimit().set(260);
			c.options.enableVsync().set(false);
			c.options.broadcastOptions();
		});
		server.runOnServer(s -> s.getPlayerList().setViewDistance(6));
	}

	/** Same client, 16 sources inside packet range, camera, settings and timings at base and head. */
	private void manyClouds(ClientGameTestContext context) {
		try (var world = context.worldBuilder().create()) {
			var server = world.getServer();
			world.getConnection().waitForChunksRender();
			this.configure(context, server);
			server.runCommand("tp @p 0 -54 -10 0 12");
			world.getConnection().waitForChunksRender(false);
			context.waitTicks(80);
			measure(context, "clear");
			server.runOnServer(s -> {
				for (int x = 0; x < 4; x++) for (int z = 0; z < 4; z++) {
					var grenade = GrenadeEntity.create(s.overworld(), GrenadeEntity.Kind.SMOKE, null,
							new Vec3((x - 1.5) * 5, -59.9, 2 + z * 5), Vec3.ZERO);
					s.overworld().addFreshEntity(grenade);
				}
			});
			context.waitTicks(150);
			context.takeScreenshot("smoke_many_dense");
			measure(context, "16-clouds");
			this.check(particleCount(context) > 400, "sixteen clouds produce visible layered particles");
			this.check(particleCount(context) <= SmokeProfile.CLIENT_PARTICLE_BUDGET, "sixteen clouds stay inside native particle budget");
			server.runOnServer(s -> {
				for (int x = 0; x < 8; x++) for (int z = 0; z < 8; z++) {
					Smoke.add(s.overworld(), new Vec3((x - 3.5) * 2, -58.3, z * 2),
							SmokeProfile.SCREEN_TICKS);
				}
			});
			context.waitTicks(160);
			int particles = particleCount(context);
			this.check(particles > 500 && particles <= SmokeProfile.CLIENT_PARTICLE_BUDGET,
					"overload: 80 simultaneous sources, actual particles=" + particles + ", cap=768");
		}
	}

	private static int particleCount(ClientGameTestContext context) {
		String stats = context.computeOnClient(c -> c.particleEngine.countParticles());
		return Integer.parseInt(stats.split(" ")[1]); // Minecraft reports "SQ <count> T <count>".
	}

	private static void measure(ClientGameTestContext context, String label) {
		for (int sample = 0; sample < 5; sample++) {
			context.waitTicks(20);
			int fps = context.computeOnClient(c -> c.getFps());
			String particles = context.computeOnClient(c -> c.particleEngine.countParticles());
			System.out.println("[warfare-smoke-perf] " + label + " sample=" + sample + " fps=" + fps + " particles=" + particles);
		}
	}

	private boolean blocked(TestServerContext server, double x) {
		return server.computeOnServer(s -> Smoke.blocks(s.overworld(),
				new Vec3(x, -58.3, -4), new Vec3(x, -58.3, 24)));
	}

	private void lifecycleAndSources(ClientGameTestContext context) {
		try (var world = context.worldBuilder().create()) {
			var server = world.getServer();
			world.getConnection().waitForChunksRender();
			this.configure(context, server);
			server.runCommand("tp @p 0 -60 -4 0 0");
			server.runCommand("fill -8 -60 22 8 -52 22 minecraft:white_concrete");
			server.runCommand("fill -2 -59 21 2 -55 21 minecraft:red_concrete");
			context.waitTicks(40);
			context.takeScreenshot("smoke_landmark_clear");
			SoldierEntity[] soldier = new SoldierEntity[1];
			ArmorStand[] target = new ArmorStand[1];
			server.runOnServer(s -> {
				soldier[0] = new SoldierEntity(ModEntities.SOLDIERS.get(SoldierRole.ENEMY_RIFLEMAN), s.overworld());
				soldier[0].setPos(-10, -60, -2);
				soldier[0].setNoAi(true);
				target[0] = new ArmorStand(s.overworld(), 0, -60, 20);
				s.overworld().addFreshEntity(soldier[0]);
				s.overworld().addFreshEntity(target[0]);
			});
			this.check(server.computeOnServer(s -> soldier[0].canSee(target[0])), "soldier can see target before smoke");
			server.runOnServer(s -> s.overworld().addFreshEntity(GrenadeEntity.create(s.overworld(),
					GrenadeEntity.Kind.SMOKE, null, new Vec3(0, -59.9, 10), Vec3.ZERO)));
			context.waitTicks(40); // ~10 ticks after ignition, still growing.
			this.check(!this.blocked(server, 6), "growing smoke does not instantly block its full radius");
			context.waitTicks(110); // ~120 ticks after ignition.
			this.check(this.blocked(server, 6), "mature screen blocks sight outside the old 4.5-block radius");
			this.check(!server.computeOnServer(s -> soldier[0].canSee(target[0])), "soldier cannot see target through mature smoke");
			this.check(!server.computeOnServer(s -> Smoke.blocks(s.getLevel(Level.NETHER),
					new Vec3(0, -58.3, -4), new Vec3(0, -58.3, 24))), "smoke does not block another dimension");
			context.takeScreenshot("smoke_single_dense");
			context.waitTicks(500); // ~620 ticks: old 400-tick smoke would already be gone.
			this.check(this.blocked(server, 6), "screen remains dense after 31 seconds (old lifetime 20 seconds)");
			context.takeScreenshot("smoke_single_lasting");
			context.waitTicks(350); // ~970 ticks, gradual dissolution in progress.
			this.check(!this.blocked(server, 6) && this.blocked(server, 0), "outer sight clears before the dense center");
			context.takeScreenshot("smoke_single_fading");
			context.waitTicks(140); // ~1110 ticks.
			context.takeScreenshot("smoke_single_almost_gone");
			context.waitTicks(110); // ~1220 ticks, beyond complete dissolution.
			this.check(!this.blocked(server, 0), "center sight restored after full dissolution");
			this.check(server.computeOnServer(s -> soldier[0].canSee(target[0])), "soldier sees target again after smoke");
			this.check(particleCount(context) == 0, "no lingering particles after cloud envelope ends");
			context.takeScreenshot("smoke_single_dispersed");

			server.runOnServer(s -> {
				Vec3 center = new Vec3(30, -58.3, 10);
				Smoke.add(s.overworld(), center, 600);
				Smoke.add(s.overworld(), center.add(0.5, 0, 0), 600);
			});
			// Move close enough to receive the merged stream.
			server.runCommand("tp @p 30 -60 -4 0 0");
			context.waitTicks(150);
			int merged = particleCount(context);
			this.check(merged > 20 && merged <= 48, "co-located sources share one emission stream: particles=" + merged);
			server.runCommand("tp @p 30 -60 -40 0 0");
			context.waitTicks(140);
			int distant = particleCount(context);
			this.check(distant > 20 && distant <= 48,
					"late snapshots remain visible beyond vanilla's 32-block range: particles=" + distant);
			server.runOnServer(s -> Smoke.clear());
			context.waitTicks(140);
			this.check(particleCount(context) == 0, "cleared cloud stream drains without leaking its particle budget");

			server.runCommand("tp @p 0 -60 -4 0 0");
			server.runOnServer(s -> Blast.explode(s.overworld(), new Vec3(0, -60, 10), null, 0, 7));
			StringBuilder seen = new StringBuilder();
			for (int i = 0; i < 8; i++) {
				context.waitTicks(10);
				String stats = context.computeOnClient(c -> c.particleEngine.countParticles());
				seen.append(" | ").append(stats);
			}
			String at = context.computeOnClient(c -> c.player.position().toString());
			this.check(particleCount(context) > 20, "fragmentation blast creates a layered cloud:" + seen + " at " + at);
			this.check(!this.blocked(server, 0), "fragmentation blast cloud does not block soldiers' sight");
			context.takeScreenshot("smoke_blast");
			server.runOnServer(s -> Smoke.clear());
			context.waitTicks(140);
			for (boolean rocket : new boolean[] {true, false}) {
				server.runCommand("fill -8 -60 22 8 -52 22 minecraft:obsidian");
				server.runOnServer(s -> s.overworld().addFreshEntity(RocketEntity.create(s.overworld(), null,
						new Vec3(0, -58, 18), new Vec3(0, 0, 1), rocket)));
				context.waitTicks(80);
				boolean sight = server.computeOnServer(s -> Smoke.blocks(s.overworld(),
						new Vec3(0, -58, 16), new Vec3(0, -58, 28)));
				this.check(particleCount(context) > 20, (rocket ? "RPG" : "40mm") + " impact creates a layered cloud");
				this.check(!sight, (rocket ? "RPG" : "40mm") + " impact cloud does not block soldiers' sight");
				server.runOnServer(s -> Smoke.clear());
				context.waitTicks(140);
			}
		}
	}
}
