package dev.warfare.item;

import dev.warfare.Warfare;
import dev.warfare.combat.Gore;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.Weapon;
import net.minecraft.world.phys.Vec3;

public class MeleeItem extends Item {
	public final MeleeKind kind;

	public MeleeItem(MeleeKind kind, Properties properties) {
		super(properties);
		this.kind = kind;
	}

	public static Properties properties(MeleeKind kind) {
		ItemAttributeModifiers.Builder modifiers = ItemAttributeModifiers.builder()
				// The player's own 1 damage and 4 attacks per second are added to these.
				.add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, kind.damage - 1,
						AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
				.add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, kind.speed - 4,
						AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
		if (kind.knockback > 0) {
			modifiers.add(Attributes.ATTACK_KNOCKBACK, new AttributeModifier(Warfare.id(kind.id + "_knockback"), kind.knockback,
					AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
		}
		return new Properties().durability(kind.durability).component(DataComponents.WEAPON, new Weapon(1))
				.attributes(modifiers.build());
	}

	/** A knife in the back does double damage. */
	@Override
	public float getAttackDamageBonus(Entity target, float damage, DamageSource source) {
		if (this.kind != MeleeKind.KNIFE || !(source.getDirectEntity() instanceof LivingEntity attacker)
				|| !(target instanceof LivingEntity victim)) return 0f;
		Vec3 facing = victim.getViewVector(1f).multiply(1, 0, 1).normalize();
		Vec3 blow = victim.position().subtract(attacker.position()).multiply(1, 0, 1).normalize();
		return facing.dot(blow) > 0.5 ? damage : 0f;
	}

	@Override
	public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		if (!(target.level() instanceof ServerLevel level)) return;
		switch (this.kind) {
			case MACHETE -> Gore.bleed(level, target, attacker);
			case SLEDGEHAMMER -> target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 2), attacker);
			case WOODEN_BAT, IRON_BAT -> target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20, 1), attacker);
			default -> {
			}
		}
	}
}
