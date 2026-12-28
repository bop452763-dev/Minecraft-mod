package dev.warfare.item;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;

/** An ore block in the hand; its tooltip says how deep it lies. */
public class OreItem extends BlockItem {
	/** Translation key of that line, the same for stone and deepslate. */
	public final String source;

	public OreItem(Block block, String name, Properties properties) {
		super(block, properties);
		this.source = "source.warfare." + name.replace("deepslate_", "");
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines,
			TooltipFlag flag) {
		lines.accept(Component.translatable(this.source).withStyle(ChatFormatting.GRAY));
	}
}
