package dev.warfare.client;

import dev.warfare.client.particle.BloodParticle;
import dev.warfare.client.particle.BloodSplatParticle;
import dev.warfare.client.particle.BulletHoleParticle;
import dev.warfare.client.particle.LaserDotParticle;
import dev.warfare.client.particle.MuzzleFlashParticle;
import dev.warfare.client.particle.SmokeParticle;
import dev.warfare.client.particle.TracerParticle;
import dev.warfare.client.render.DeviceRenderer;
import dev.warfare.client.render.SoldierRenderer;
import dev.warfare.client.render.TripwireRenderer;
import dev.warfare.entity.DeviceEntity;
import dev.warfare.item.BlueprintItem;
import dev.warfare.net.Payloads;
import dev.warfare.registry.ModEntities;
import dev.warfare.registry.ModParticles;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;

public class WarfareClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ParticleProviderRegistry particles = ParticleProviderRegistry.getInstance();
		particles.register(ModParticles.BULLET_HOLE, BulletHoleParticle.Provider::new);
		particles.register(ModParticles.MUZZLE_FLASH, MuzzleFlashParticle.Provider::new);
		particles.register(ModParticles.TRACER, TracerParticle.Provider::new);
		particles.register(ModParticles.SMOKE_CLOUD, sprites -> new SmokeParticle.Provider(sprites, true));
		particles.register(ModParticles.GUN_SMOKE, sprites -> new SmokeParticle.Provider(sprites, false));
		particles.register(ModParticles.GAS_CLOUD, SmokeParticle.GasProvider::new);
		particles.register(ModParticles.TRACER_RED, sprites -> new TracerParticle.Provider(sprites, 0.07f));
		particles.register(ModParticles.BLOOD, BloodParticle.Provider::new);
		particles.register(ModParticles.BLOOD_SPLAT, BloodSplatParticle.Provider::new);
		particles.register(ModParticles.LASER_RED, LaserDotParticle.Provider::new);
		particles.register(ModParticles.LASER_GREEN, LaserDotParticle.Provider::new);
		particles.register(ModParticles.LASER_BLUE, LaserDotParticle.Provider::new);

		ModEntities.SOLDIERS.values().forEach(type -> EntityRendererRegistry.register(type, SoldierRenderer::new));
		EntityRendererRegistry.register(ModEntities.FRAG, ThrownItemRenderer::new);
		EntityRendererRegistry.register(ModEntities.SMOKE, ThrownItemRenderer::new);
		EntityRendererRegistry.register(ModEntities.MOLOTOV, ThrownItemRenderer::new);
		EntityRendererRegistry.register(ModEntities.ROCKET, ThrownItemRenderer::new);
		EntityRendererRegistry.register(ModEntities.SHELL_40MM, ThrownItemRenderer::new);
		EntityRendererRegistry.register(ModEntities.TRIPWIRE, TripwireRenderer::new);
		EntityRendererRegistry.register(ModEntities.GAS, ThrownItemRenderer::new);
		ModEntities.DEVICES.values().forEach(type -> EntityRendererRegistry.register(type, DeviceRenderer::new));

		ClientPlayNetworking.registerGlobalReceiver(Payloads.DefuseState.TYPE,
				(payload, context) -> DefuseScreen.receive(payload));
		DeviceEntity.statusOpener = device -> Minecraft.getInstance().gui.setScreen(new C4Screen(device));
		ClientTickEvents.END_CLIENT_TICK.register(Detector::tick);

		ClientPlayNetworking.registerGlobalReceiver(Payloads.Muzzle.TYPE,
				(payload, context) -> ClientEffects.muzzle(payload));
		ClientPlayNetworking.registerGlobalReceiver(Payloads.Impact.TYPE,
				(payload, context) -> ClientEffects.impact(payload));

		BlueprintItem.opener = target -> Minecraft.getInstance().gui.setScreen(new BlueprintScreen(target));
		GunController.init();
		Hud.init();
	}
}
