package dev.warfare;

import dev.warfare.combat.Defusal;
import dev.warfare.combat.Gore;
import dev.warfare.combat.Heat;
import dev.warfare.combat.Smoke;
import dev.warfare.net.Net;
import dev.warfare.registry.ModBlocks;
import dev.warfare.registry.ModComponents;
import dev.warfare.registry.ModEntities;
import dev.warfare.registry.ModItems;
import dev.warfare.registry.ModParticles;
import dev.warfare.registry.ModSounds;
import dev.warfare.world.ModLoot;
import dev.warfare.world.ModOres;
import dev.warfare.world.ModSpawns;
import dev.warfare.world.IsolatedStructurePlacement;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.resources.Identifier;

public class Warfare implements ModInitializer {
	public static final String MOD_ID = "warfare";

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		IsolatedStructurePlacement.init();
		ModComponents.init();
		ModSounds.init();
		ModParticles.init();
		ModEntities.init();
		ModBlocks.init();
		ModItems.init();
		Net.init();
		ModLoot.init();
		Gore.init();
		ModSpawns.init();
		ModOres.init();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			Heat.tick();
			Smoke.tick();
			Gore.tick();
			Defusal.tick();
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			Heat.clear();
			Smoke.clear();
			Gore.clear();
			Defusal.clear();
		});
	}
}
