package dev.warfare.registry;

import dev.warfare.Warfare;
import dev.warfare.entity.DeviceKind;
import dev.warfare.entity.GrenadeEntity;
import dev.warfare.entity.SoldierRole;
import dev.warfare.item.AmmoKind;
import dev.warfare.item.AmmoType;
import dev.warfare.item.Attachment;
import dev.warfare.item.AttachmentItem;
import dev.warfare.item.ManualItem;
import dev.warfare.item.MaterialItem;
import dev.warfare.item.OreItem;
import dev.warfare.item.MeleeItem;
import dev.warfare.item.MeleeKind;
import dev.warfare.item.BlueprintItem;
import dev.warfare.item.DetonatorItem;
import dev.warfare.item.DeviceItem;
import dev.warfare.item.GunItem;
import dev.warfare.item.GunSpec;
import dev.warfare.item.ThrowableWarItem;
import dev.warfare.item.TripwireItem;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.Equippable;

public final class ModItems {
	/** Everything in creative tab order. */
	public static final List<Item> ALL = new ArrayList<>();
	public static final List<Item> BLUEPRINTS = new ArrayList<>();
	private static final Map<GunSpec, Item> GUNS = new EnumMap<>(GunSpec.class);
	private static final Map<AmmoType, Map<AmmoKind, Item>> AMMO = new EnumMap<>(AmmoType.class);
	private static final Map<Attachment, Item> ATTACHMENTS = new EnumMap<>(Attachment.class);
	/** Metals and other materials, then the parts guns are assembled from. */
	public static final String[] MATERIALS = {"steel_ingot", "brass_ingot", "polymer", "copper_plate", "copper_wire",
			"spring", "lens", "circuit_board", "pistol_casings", "rifle_casings", "heavy_casings", "shell_hulls"};
	/** What the ores give when broken. */
	public static final String[] RAW = {"raw_tin", "raw_zinc", "raw_lead", "raw_nickel", "bauxite", "raw_sulfur",
			"raw_titanium", "raw_tungsten"};
	/** Out of the furnace, then alloys and other halfway goods. */
	public static final String[] METALS = {"tin_ingot", "zinc_ingot", "lead_ingot", "nickel_ingot", "alumina",
			"aluminium_ingot", "titanium_ingot", "tungsten_ingot", "solder", "alloy_steel_ingot", "lead_core",
			"tungsten_core", "armor_plate", "titanium_plate"};
	/** Materials that turn up in chests and on soldiers: titanium and tungsten have to be dug. */
	private static final String[] FOUND = {"tin_ingot", "zinc_ingot", "lead_ingot", "nickel_ingot", "aluminium_ingot",
			"solder", "alloy_steel_ingot", "lead_core"};
	/** Ores, what they give and what is made of it: a creative tab of their own, apart from the weapons. */
	public static final List<Item> RESOURCES = new ArrayList<>();
	public static final String[] PARTS = {"pistol_receiver", "rifle_receiver", "heavy_receiver", "pistol_barrel",
			"rifle_barrel", "shotgun_barrel", "sniper_barrel", "launcher_tube", "pistol_slide", "rifle_bolt",
			"heavy_bolt", "trigger_group", "polymer_grip", "polymer_furniture", "wood_furniture", "pistol_magazine",
			"rifle_magazine", "box_magazine", "shell_tube", "revolver_cylinder"};
	private static final Map<String, Item> COMPONENTS = new HashMap<>();

	static {
		for (GunSpec spec : GunSpec.values()) {
			GUNS.put(spec, register(spec.id, p -> new GunItem(spec, p), new Item.Properties().stacksTo(1)));
		}
		for (AmmoType type : AmmoType.values()) {
			Map<AmmoKind, Item> kinds = new EnumMap<>(AmmoKind.class);
			for (AmmoKind kind : AmmoKind.values()) {
				if (kind.fits(type)) {
					kinds.put(kind, register(type.id + kind.suffix, Item::new, new Item.Properties().stacksTo(type.stack)));
				}
			}
			AMMO.put(type, kinds);
		}
		for (Attachment attachment : Attachment.values()) {
			ATTACHMENTS.put(attachment, register(attachment.id, p -> new AttachmentItem(attachment, p),
					new Item.Properties().stacksTo(1)));
		}
		for (Block block : ModBlocks.ORES) {
			String name = BuiltInRegistries.BLOCK.getKey(block).getPath();
			RESOURCES.add(register(name, p -> new OreItem(block, name, p),
					new Item.Properties().useBlockDescriptionPrefix()));
		}
		for (String name : RAW) resource(name, register(name, p -> new MaterialItem(name, p), new Item.Properties()));
		for (String name : METALS) resource(name, register(name, p -> new MaterialItem(name, p), new Item.Properties()));
		for (String name : MATERIALS) resource(name, register(name, Item::new, new Item.Properties()));
		for (String name : PARTS) resource(name, register(name, Item::new, new Item.Properties().stacksTo(16)));
	}

	static {
		for (MeleeKind kind : MeleeKind.values()) {
			register(kind.id, p -> new MeleeItem(kind, p), MeleeItem.properties(kind));
		}
	}

	public static final Item MANUAL = register("gunsmith_manual", ManualItem::new, new Item.Properties().stacksTo(1));

	public static final Item AMMO_ROCKET = ammo(AmmoType.ROCKET);
	public static final Item AMMO_40MM = ammo(AmmoType.MM40);

	public static final Item FRAG_GRENADE = throwable("frag_grenade", GrenadeEntity.Kind.FRAG);
	public static final Item SMOKE_GRENADE = throwable("smoke_grenade", GrenadeEntity.Kind.SMOKE);
	public static final Item MOLOTOV = throwable("molotov", GrenadeEntity.Kind.MOLOTOV);
	public static final Item TRIPWIRE = register("tripwire_kit", TripwireItem::new, new Item.Properties().stacksTo(8));

	public static final Item GAS_GRENADE = throwable("gas_grenade", GrenadeEntity.Kind.GAS);

	private static final Map<DeviceKind, Item> DEVICES = new EnumMap<>(DeviceKind.class);

	static {
		for (DeviceKind kind : DeviceKind.values()) {
			DEVICES.put(kind, register(kind.id, p -> new DeviceItem(kind, p), new Item.Properties().stacksTo(16)));
		}
	}

	public static final Item DETONATOR = register("detonator", DetonatorItem::new, new Item.Properties().stacksTo(1));
	public static final Item DEFUSAL_KIT = register("defusal_kit", Item::new, new Item.Properties().stacksTo(1));
	public static final Item MINE_DETECTOR = register("mine_detector", Item::new, new Item.Properties().stacksTo(1));

	public static final Item COMBAT_HELMET = armor("combat_helmet", ArmorType.HELMET, 3, 18, 1f, 0f);
	public static final Item ASSAULT_HELMET = armor("assault_helmet", ArmorType.HELMET, 4, 30, 2f, 0.05f);
	public static final Item NVG_HELMET = armor("nvg_helmet", ArmorType.HELMET, 3, 22, 1f, 0f);
	/**
	 * Not an armor texture but a model of its own on the head: without an equipment asset the game draws the item there,
	 * and the camera overlay is what the eyes see through it.
	 */
	public static final Item GAS_MASK = register("gas_mask", Item::new, new Item.Properties().durability(160)
			.component(DataComponents.EQUIPPABLE, Equippable.builder(EquipmentSlot.HEAD)
					.setEquipSound(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(ModSounds.MASK_ON))
					.setCameraOverlay(Warfare.id("misc/gas_mask_overlay")).build())
			.attributes(ItemAttributeModifiers.builder().add(Attributes.ARMOR,
					new AttributeModifier(Warfare.id("gas_mask"), 1, AttributeModifier.Operation.ADD_VALUE),
					EquipmentSlotGroup.HEAD).build()));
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
		blueprint("mines");
		blueprint("sapper");
		blueprint("helmets");
		blueprint("armor");
		blueprint("uniform");
		for (String target : new String[] {"muzzles", "sights", "stocks", "lasers", "tactical", "special_ammo"}) {
			blueprint(target);
		}
		for (SoldierRole role : SoldierRole.values()) {
			register(role.id + "_spawn_egg", SpawnEggItem::new,
					new Item.Properties().spawnEgg(ModEntities.SOLDIERS.get(role)));
		}
	}

	public static Item device(DeviceKind kind) {
		return DEVICES.get(kind);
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

	private static void resource(String name, Item item) {
		COMPONENTS.put(name, item);
		RESOURCES.add(item);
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
		return AMMO.get(type).get(AmmoKind.STANDARD);
	}

	/** Null when the calibre has no such kind. */
	public static Item ammo(AmmoType type, AmmoKind kind) {
		return AMMO.get(type).get(kind);
	}

	public static Item attachment(Attachment attachment) {
		return ATTACHMENTS.get(attachment);
	}

	/** A material or gun part. */
	public static Item component(String name) {
		return COMPONENTS.get(name);
	}

	/** Whether the item is a material or a gun part. */
	public static boolean isComponent(Item item) {
		return COMPONENTS.containsValue(item);
	}

	/** A material or, less often, a finished part. */
	public static ItemStack randomComponent(RandomSource random, int count) {
		boolean part = random.nextFloat() < 0.3f;
		int material = part ? 0 : random.nextInt(MATERIALS.length + FOUND.length);
		String name = part ? PARTS[random.nextInt(PARTS.length)]
				: material < MATERIALS.length ? MATERIALS[material] : FOUND[material - MATERIALS.length];
		return new ItemStack(COMPONENTS.get(name), part ? 1 : count);
	}

	public static Item randomBlueprint(RandomSource random) {
		return BLUEPRINTS.get(random.nextInt(BLUEPRINTS.size()));
	}

	public static void init() {
		CreativeModeTab tab = FabricCreativeModeTab.builder()
				.title(Component.translatable("itemGroup.warfare"))
				.icon(() -> new ItemStack(gun(GunSpec.AK74)))
				.displayItems((parameters, output) -> ALL.stream().filter(i -> !RESOURCES.contains(i)).forEach(output::accept))
				.build();
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, Warfare.id("warfare"), tab);
		CreativeModeTab resources = FabricCreativeModeTab.builder()
				.title(Component.translatable("itemGroup.warfare_materials"))
				.icon(() -> new ItemStack(component("titanium_ingot")))
				.displayItems((parameters, output) -> {
					// Copper is the game's own ore; the mod's recipes use it, so it is listed here too.
					for (Item copper : new Item[] {Items.COPPER_ORE, Items.DEEPSLATE_COPPER_ORE, Items.RAW_COPPER,
							Items.COPPER_INGOT}) {
						output.accept(copper);
					}
					RESOURCES.forEach(output::accept);
				})
				.build();
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, Warfare.id("materials"), resources);
	}
}
