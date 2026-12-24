package dev.warfare.registry;

import dev.warfare.Warfare;
import java.util.Map;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;

/** Every piece of equipment has its own material: protection, durability and look. */
public final class ModArmor {
	public static ArmorMaterial material(String name, ArmorType type, int defense, int durability, float toughness, float knockback) {
		return new ArmorMaterial(durability, Map.of(type, defense), 9, SoundEvents.ARMOR_EQUIP_IRON, toughness, knockback,
				ItemTags.REPAIRS_IRON_ARMOR, ResourceKey.create(EquipmentAssets.ROOT_ID, Warfare.id(name)));
	}
}
