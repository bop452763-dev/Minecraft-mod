package dev.warfare.combat;

import dev.warfare.Warfare;
import dev.warfare.registry.ModItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Damage types of the mod and the extra protection given by its equipment. */
public final class Combat {
	public static final ResourceKey<DamageType> BULLET = key("bullet");
	/** Armor piercing: the game's armor does not count against it. */
	public static final ResourceKey<DamageType> BULLET_AP = key("bullet_ap");
	public static final ResourceKey<DamageType> SHRAPNEL = key("shrapnel");

	private static ResourceKey<DamageType> key(String name) {
		return ResourceKey.create(Registries.DAMAGE_TYPE, Warfare.id(name));
	}

	public static DamageSource source(Level level, ResourceKey<DamageType> type, Entity attacker) {
		return attacker == null ? level.damageSources().source(type) : level.damageSources().source(type, attacker);
	}

	public static boolean wears(LivingEntity entity, EquipmentSlot slot, Item item) {
		return entity.getItemBySlot(slot).getItem() == item;
	}

	/** Damage of one bullet after headshot bonus and equipment. */
	public static float bulletDamage(LivingEntity target, float damage, boolean head, boolean piercing) {
		var helmet = target.getItemBySlot(EquipmentSlot.HEAD).getItem();
		if (head) {
			boolean protectedHead = helmet == ModItems.COMBAT_HELMET || helmet == ModItems.ASSAULT_HELMET
					|| helmet == ModItems.NVG_HELMET;
			if (!protectedHead || piercing) damage *= 1.7f;
			else if (helmet == ModItems.ASSAULT_HELMET) damage *= 0.75f;
		} else if (!piercing) {
			if (wears(target, EquipmentSlot.CHEST, ModItems.PLATE_CARRIER)) damage *= 0.7f;
			if (wears(target, EquipmentSlot.CHEST, ModItems.JUGGERNAUT_VEST)) damage *= 0.5f;
		}
		return damage;
	}

	public static float blastDamage(LivingEntity target, float damage) {
		if (wears(target, EquipmentSlot.CHEST, ModItems.JUGGERNAUT_VEST)) damage *= 0.4f;
		else if (wears(target, EquipmentSlot.CHEST, ModItems.PLATE_CARRIER)) damage *= 0.75f;
		return damage;
	}
}
