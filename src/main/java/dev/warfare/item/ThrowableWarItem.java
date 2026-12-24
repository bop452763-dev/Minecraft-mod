package dev.warfare.item;

import dev.warfare.entity.GrenadeEntity;
import dev.warfare.registry.ModSounds;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class ThrowableWarItem extends Item {
	public final GrenadeEntity.Kind kind;

	public ThrowableWarItem(GrenadeEntity.Kind kind, Properties properties) {
		super(properties);
		this.kind = kind;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!level.isClientSide()) {
			// Sneaking gives a short lob, for example around a corner.
			double power = player.isShiftKeyDown() ? 0.55 : 1.25;
			Vec3 look = player.getLookAngle();
			GrenadeEntity grenade = GrenadeEntity.create(level, this.kind, player,
					player.getEyePosition().add(look.scale(0.4)).add(0, -0.15, 0), look.scale(power).add(0, 0.12, 0));
			level.addFreshEntity(grenade);
			level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.PIN, SoundSource.PLAYERS, 1f, 1f);
			player.getCooldowns().addCooldown(stack, 20);
			if (!player.hasInfiniteMaterials()) stack.shrink(1);
		}
		return InteractionResult.SUCCESS;
	}
}
