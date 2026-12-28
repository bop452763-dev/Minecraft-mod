package dev.warfare.item;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** Something dug up, smelted or alloyed; its tooltip says where it comes from. */
public class MaterialItem extends Item {
	/** Translation key of that line. */
	public final String source;

	public MaterialItem(String name, Properties properties) {
		super(properties);
		this.source = "source.warfare." + name;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines,
			TooltipFlag flag) {
		lines.accept(Component.translatable(this.source).withStyle(ChatFormatting.GRAY));
	}
}
