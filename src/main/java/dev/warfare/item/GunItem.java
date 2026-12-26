package dev.warfare.item;

import dev.warfare.combat.Reloading;
import dev.warfare.registry.ModComponents;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class GunItem extends Item {
	public final GunSpec spec;

	public GunItem(GunSpec spec, Properties properties) {
		super(properties);
		this.spec = spec;
	}

	public static int ammo(ItemStack stack) {
		return stack.getOrDefault(ModComponents.AMMO, 0);
	}

	public static int reloadLeft(ItemStack stack) {
		return stack.getOrDefault(ModComponents.RELOAD, 0);
	}

	/** Lists what is on the gun. */
	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines,
			TooltipFlag flag) {
		Loadout loadout = Loadout.of(stack);
		for (Slot slot : Slot.values()) {
			Attachment attachment = loadout.get(slot);
			if (attachment != null) {
				lines.accept(Component.translatable("item.warfare." + attachment.id).withStyle(ChatFormatting.AQUA));
			}
		}
		if (loadout.ammo != AmmoKind.STANDARD) {
			lines.accept(Component.translatable("ammo_kind.warfare." + loadout.ammo.id).withStyle(ChatFormatting.GRAY));
		}
	}

	/** Right click is aiming and is handled on the client, so nothing happens here. */
	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		return InteractionResult.FAIL;
	}

	@Override
	public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, EquipmentSlot slot) {
		if (owner instanceof ServerPlayer player) {
			Reloading.tick(level, player, stack, this.spec, slot == EquipmentSlot.MAINHAND);
		}
	}

	@Override
	public boolean allowComponentsUpdateAnimation(Player player, InteractionHand hand, ItemStack oldStack, ItemStack newStack) {
		return oldStack.getItem() != newStack.getItem();
	}

	@Override
	public boolean allowContinuingBlockBreaking(Player player, ItemStack oldStack, ItemStack newStack) {
		return false;
	}
}
