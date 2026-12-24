package dev.warfare.registry;

import dev.warfare.Warfare;
import dev.warfare.entity.GrenadeEntity;
import dev.warfare.entity.SoldierRole;
import dev.warfare.item.AmmoType;
import dev.warfare.item.BlueprintItem;
import dev.warfare.item.GunItem;
import dev.warfare.item.GunSpec;
import dev.warfare.item.ThrowableWarItem;
import dev.warfare.item.TripwireItem;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;

public final class ModItems {
	/** Everything in creative tab order. */
	public static final List<Item> ALL = new ArrayList<>();
	public static final List<Item> BLUEPRINTS = new ArrayList<>();
	private static final Map<GunSpec, Item> GUNS = new EnumMap<>(GunSpec.class);
	private static final Map<AmmoType, Item> AMMO = new EnumMap<>(AmmoType.class);

	static {
		for (GunSpec spec : GunSpec.values()) {
			GUNS.put(spec, register(spec.id, p -> new GunItem(spec, p), new Item.Properties().stacksTo(1)));
		}
		for (AmmoType type : AmmoType.values()) {
			AMMO.put(type, register(type.id, Item::new, new Item.Properties().stacksTo(type.stack)));
		}
	}

	public static final Item AMMO_ROCKET = AMMO.get(AmmoType.ROCKET);
	public static final Item AMMO_40MM = AMMO.get(AmmoType.MM40);

	public static final Item FRAG_GRENADE = throwable("frag_grenade", GrenadeEntity.Kind.FRAG);
	public static final Item SMOKE_GRENADE = throwable("smoke_grenade", GrenadeEntity.Kind.SMOKE);
	public static final Item MOLOTOV = throwable("molotov", GrenadeEntity.Kind.MOLOTOV);
	public static final Item TRIPWIRE = register("tripwire_kit", TripwireItem::new, new Item.Properties().stacksTo(8));

	public static final Item COMBAT_HELMET = armor("combat_helmet", ArmorType.HELMET, 3, 18, 1f, 0f);
	public static final Item ASSAULT_HELMET = armor("assault_helmet", ArmorType.HELMET, 4, 30, 2f, 0.05f);
	public static final Item NVG_HELMET = armor("nvg_helmet", ArmorType.HELMET, 3, 22, 1f, 0f);
	public static final Item GAS_MASK = armor("gas_mask", ArmorType.HELMET, 1, 12, 0f, 0f);
	public static final Item PLATE_CARRIER = armor("plate_carrier", ArmorType.CHESTPLATE, 6, 25, 2f, 0f);
	public static final Item JUGGERNAUT_VEST = armor("juggernaut_vest", ArmorType.CHESTPLATE, 8, 40, 3f, 0.3f,
			new Extra(Attributes.MOVEMENT_SPEED, -0.2));
	public static final Item GHILLIE_CLOAK = armor("ghillie_cloak", ArmorType.CHESTPLATE, 2, 14, 0f, 0f);
	public static final Item CAMO_PANTS = armor("camo_pants", ArmorType.LEGGINGS, 4, 20, 0.5f, 0f,
			new Extra(Attributes.SNEAKING_SPEED, 0.6));
	public static final Item TACTICAL_BOOTS = armor("tactical_boots", ArmorType.BOOTS, 2, 20, 0.5f, 0f,
			new Extra(Attributes.FALL_DAMAGE_MULTIPLIER, -0.5), new Extra(Attributes.MOVEMENT_SPEED, 0.08));

	static {
		for (GunSpec spec : GunSpec.values()) blueprint(spec.id);
		blueprint("explosives");
		blueprint("helmets");
		blueprint("armor");
		blueprint("uniform");
		for (SoldierRole role : SoldierRole.values()) {
			register(role.id + "_spawn_egg", SpawnEggItem::new,
					new Item.Properties().spawnEgg(ModEntities.SOLDIERS.get(role)));
		}
	}

	private record Extra(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, double amount) {
	}

	private static Item armor(String name, ArmorType type, int defense, int durability, float toughness, float knockback,
			Extra... extras) {
		ArmorMaterial material = ModArmor.material(name, type, defense, durability, toughness, knockback);
		Item.Properties properties = new Item.Properties().humanoidArmor(material, type);
		if (extras.length > 0) {
			ItemAttributeModifiers modifiers = material.createAttributes(type);
			for (int i = 0; i < extras.length; i++) {
				modifiers = modifiers.withModifierAdded(extras[i].attribute(),
						new AttributeModifier(Warfare.id(name + "_" + i), extras[i].amount(),
								AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
						EquipmentSlotGroup.bySlot(type.getSlot()));
			}
			properties.attributes(modifiers);
		}
		return register(name, Item::new, properties);
	}

	private static Item throwable(String name, GrenadeEntity.Kind kind) {
		return register(name, p -> new ThrowableWarItem(kind, p), new Item.Properties().stacksTo(16));
	}

	private static void blueprint(String target) {
		BLUEPRINTS.add(register("blueprint_" + target, p -> new BlueprintItem(target, p), new Item.Properties().stacksTo(1)));
	}

	private static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Warfare.id(name));
		Item item = Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
		ALL.add(item);
		return item;
	}

	public static Item gun(GunSpec spec) {
		return GUNS.get(spec);
	}

	public static Item ammo(AmmoType type) {
		return AMMO.get(type);
	}

	public static Item randomBlueprint(RandomSource random) {
		return BLUEPRINTS.get(random.nextInt(BLUEPRINTS.size()));
	}

	public static void init() {
		CreativeModeTab tab = FabricCreativeModeTab.builder()
				.title(Component.translatable("itemGroup.warfare"))
				.icon(() -> new ItemStack(gun(GunSpec.AK74)))
				.displayItems((parameters, output) -> ALL.forEach(output::accept))
				.build();
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, Warfare.id("warfare"), tab);
	}
}
