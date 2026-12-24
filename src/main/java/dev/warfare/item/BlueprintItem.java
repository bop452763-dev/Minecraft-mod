package dev.warfare.item;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** A found recipe. It goes into the crafting grid and is returned after crafting. */
public class BlueprintItem extends Item {
	/** Set by the client: opens the recipe screen of a blueprint. */
	public static Consumer<String> opener = target -> {
	};

	public final String target;

	public BlueprintItem(String target, Properties properties) {
		super(properties);
		this.target = target;
	}

	@Override
	public ItemStackTemplate getCraftingRemainder(ItemStack stack) {
		return new ItemStackTemplate(this);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level.isClientSide()) opener.accept(this.target);
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
			Consumer<Component> lines, TooltipFlag flag) {
		lines.accept(Component.translatable("tooltip.warfare.blueprint").withStyle(ChatFormatting.AQUA));
		for (BlueprintData.Recipe recipe : BlueprintData.RECIPES.get(this.target)) {
			Item result = BuiltInRegistries.ITEM.getValue(Identifier.parse(recipe.result()));
			lines.accept(Component.literal("• ").append(result.getName(new ItemStack(result))).withStyle(ChatFormatting.GRAY));
		}
		lines.accept(Component.translatable("blueprint.warfare.reusable").withStyle(ChatFormatting.DARK_GREEN));
	}
}
