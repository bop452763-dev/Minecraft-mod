package dev.warfare.item;

import dev.warfare.entity.TripwireEntity;
import dev.warfare.registry.ModComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** First click fixes the grenade, second click stretches the wire. Longer wire costs more string. */
public class TripwireItem extends Item {
	public static final double MIN_LENGTH = 1.0;
	public static final double MAX_LENGTH = 16.0;

	public TripwireItem(Properties properties) {
		super(properties);
	}

	/** One string for every block of length, at least two. */
	public static int stringsFor(double length) {
		return Math.max(2, (int) Math.ceil(length - 0.01));
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Player player = context.getPlayer();
		Level level = context.getLevel();
		if (player == null) return InteractionResult.PASS;
		if (level.isClientSide()) return InteractionResult.SUCCESS;

		ItemStack stack = context.getItemInHand();
		Vec3 point = context.getClickLocation().add(Vec3.atLowerCornerOf(context.getClickedFace().getUnitVec3i()).scale(0.08));
		Vec3 anchor = stack.get(ModComponents.ANCHOR);
		if (anchor == null || player.isShiftKeyDown()) {
			stack.set(ModComponents.ANCHOR, point);
			level.playSound(null, point.x, point.y, point.z, SoundEvents.TRIPWIRE_ATTACH, SoundSource.PLAYERS, 1f, 1f);
			player.sendOverlayMessage(Component.translatable("message.warfare.tripwire.anchored"));
			return InteractionResult.SUCCESS;
		}

		double length = anchor.distanceTo(point);
		if (length < MIN_LENGTH || length > MAX_LENGTH) {
			player.sendOverlayMessage(Component.translatable("message.warfare.tripwire.length", (int) MIN_LENGTH, (int) MAX_LENGTH));
			return InteractionResult.FAIL;
		}
		if (level.clip(new ClipContext(anchor, point, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player))
				.getType() != HitResult.Type.MISS) {
			player.sendOverlayMessage(Component.translatable("message.warfare.tripwire.blocked"));
			return InteractionResult.FAIL;
		}
		int needed = stringsFor(length);
		if (!player.hasInfiniteMaterials()) {
			Inventory inventory = player.getInventory();
			int have = 0;
			for (int i = 0; i < inventory.getContainerSize(); i++) {
				ItemStack slot = inventory.getItem(i);
				if (slot.getItem() == Items.STRING) have += slot.getCount();
			}
			if (have < needed) {
				player.sendOverlayMessage(Component.translatable("message.warfare.tripwire.string", needed, have));
				return InteractionResult.FAIL;
			}
			int left = needed;
			for (int i = 0; i < inventory.getContainerSize() && left > 0; i++) {
				ItemStack slot = inventory.getItem(i);
				if (slot.getItem() == Items.STRING) {
					int take = Math.min(left, slot.getCount());
					slot.shrink(take);
					left -= take;
				}
			}
		}
		level.addFreshEntity(TripwireEntity.create(level, anchor, point, player, player.hasInfiniteMaterials() ? 0 : needed));
		level.playSound(null, point.x, point.y, point.z, SoundEvents.TRIPWIRE_ATTACH, SoundSource.PLAYERS, 1f, 1.3f);
		player.sendOverlayMessage(Component.translatable("message.warfare.tripwire.armed", needed));
		stack.remove(ModComponents.ANCHOR);
		if (!player.hasInfiniteMaterials()) stack.shrink(1);
		return InteractionResult.SUCCESS;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.isShiftKeyDown() && stack.get(ModComponents.ANCHOR) != null) {
			if (!level.isClientSide()) {
				stack.remove(ModComponents.ANCHOR);
				player.sendOverlayMessage(Component.translatable("message.warfare.tripwire.reset"));
			}
			return InteractionResult.SUCCESS;
		}
		return InteractionResult.PASS;
	}
}
