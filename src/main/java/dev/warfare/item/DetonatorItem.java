package dev.warfare.item;

import dev.warfare.entity.DeviceEntity;
import dev.warfare.entity.DeviceKind;
import dev.warfare.registry.ModEntities;
import dev.warfare.registry.ModSounds;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** A remote for the charges its holder has set. */
public class DetonatorItem extends Item {
	public static final double RANGE = 128;

	public DetonatorItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level world, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (world instanceof ServerLevel level) {
			var charges = level.getEntities(ModEntities.DEVICES.get(DeviceKind.C4),
					e -> e.ownedBy(player) && e.distanceToSqr(player) <= RANGE * RANGE);
			for (DeviceEntity charge : charges) {
				// A moment between the click and the blast.
				if (charge.timer() < 0 || charge.timer() > 10) charge.setTimer(10);
			}
			level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.MINE_TRIGGER, SoundSource.PLAYERS, 0.8f, 1.4f);
			player.sendOverlayMessage(charges.isEmpty() ? Component.translatable("message.warfare.detonator.none")
					: Component.translatable("message.warfare.detonator.fired", charges.size()));
			player.getCooldowns().addCooldown(stack, 20);
		}
		return InteractionResult.SUCCESS;
	}
}
