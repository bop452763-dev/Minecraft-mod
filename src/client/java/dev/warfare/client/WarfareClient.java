package dev.warfare.client;

import dev.warfare.client.particle.BulletHoleParticle;
import dev.warfare.client.particle.MuzzleFlashParticle;
import dev.warfare.client.particle.SmokeParticle;
import dev.warfare.client.particle.TracerParticle;
import dev.warfare.client.render.SoldierRenderer;
import dev.warfare.client.render.TripwireRenderer;
import dev.warfare.item.BlueprintItem;
import dev.warfare.net.Payloads;
import dev.warfare.registry.ModEntities;
import dev.warfare.registry.ModParticles;
import net.fabricmc.api.ClientModInitializer;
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

		ModEntities.SOLDIERS.values().forEach(type -> EntityRendererRegistry.register(type, SoldierRenderer::new));
		EntityRendererRegistry.register(ModEntities.FRAG, ThrownItemRenderer::new);
		EntityRendererRegistry.register(ModEntities.SMOKE, ThrownItemRenderer::new);
		EntityRendererRegistry.register(ModEntities.MOLOTOV, ThrownItemRenderer::new);
		EntityRendererRegistry.register(ModEntities.ROCKET, ThrownItemRenderer::new);
		EntityRendererRegistry.register(ModEntities.SHELL_40MM, ThrownItemRenderer::new);
		EntityRendererRegistry.register(ModEntities.TRIPWIRE, TripwireRenderer::new);

		ClientPlayNetworking.registerGlobalReceiver(Payloads.Muzzle.TYPE,
				(payload, context) -> ClientEffects.muzzle(payload));
		ClientPlayNetworking.registerGlobalReceiver(Payloads.Impact.TYPE,
				(payload, context) -> ClientEffects.impact(payload));

		BlueprintItem.opener = target -> Minecraft.getInstance().gui.setScreen(new BlueprintScreen(target));
		GunController.init();
		Hud.init();
	}
}
