package dev.warfare.registry;

import dev.warfare.Warfare;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * The ores. Each comes in stone and in deepslate, as hard as the game's iron ore; which pickaxe it needs is in the
 * block tags. Their textures, drops and places in the world are written by tools/gen_ores.py.
 */
public final class ModBlocks {
	public static final String[] ORE_NAMES = {"tin", "zinc", "lead", "nickel", "bauxite", "sulfur", "titanium",
			"tungsten"};
	/** In creative tab order. */
	public static final List<Block> ORES = new ArrayList<>();

	static {
		for (String name : ORE_NAMES) {
			// Like coal, sulfur gives experience as it is broken; the metals give it in the furnace.
			boolean experience = name.equals("sulfur");
			ore(name + "_ore", Blocks.IRON_ORE, experience);
			ore("deepslate_" + name + "_ore", Blocks.DEEPSLATE_IRON_ORE, experience);
		}
	}

	private static void ore(String name, Block like, boolean experience) {
		Function<BlockBehaviour.Properties, Block> factory = experience
				? p -> new DropExperienceBlock(UniformInt.of(0, 2), p)
				: Block::new;
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Warfare.id(name));
		ORES.add(Registry.register(BuiltInRegistries.BLOCK, key,
				factory.apply(BlockBehaviour.Properties.ofFullCopy(like).setId(key))));
	}

	public static void init() {
	}
}
