package dev.warfare.world;

import dev.warfare.item.AmmoType;
import dev.warfare.registry.ModItems;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/** Blueprints, ammo and parts in vanilla treasure chests, everywhere except villages. */
public final class ModLoot {
	private static final float BLUEPRINT_CHANCE = 0.2f;

	public static void init() {
		LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
			var key = table.unwrapKey().orElse(null);
			if (key == null) return;
			var id = key.identifier();
			String path = id.getPath();
			if (!id.getNamespace().equals("minecraft") || !path.startsWith("chests/") || path.contains("village")
					|| path.contains("spawn_bonus")) return;
			RandomSource random = context.getRandom();
			if (random.nextFloat() < BLUEPRINT_CHANCE) drops.add(new ItemStack(ModItems.randomBlueprint(random)));
			if (random.nextFloat() < 0.35f) {
				AmmoType[] types = AmmoType.values();
				drops.add(new ItemStack(ModItems.ammo(types[random.nextInt(types.length - 2)]), 4 + random.nextInt(12)));
			}
			if (random.nextFloat() < 0.3f) drops.add(ModItems.randomComponent(random, 2 + random.nextInt(4)));
		});
	}
}
