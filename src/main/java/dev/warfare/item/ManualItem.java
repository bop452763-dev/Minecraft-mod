package dev.warfare.item;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** The gunsmith's handbook: every recipe that needs no blueprint. */
public class ManualItem extends Item {
	public ManualItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level.isClientSide()) BlueprintItem.opener.accept("manual");
		return InteractionResult.SUCCESS;
	}
}
