package dev.warfare.item;

import dev.warfare.entity.DeviceEntity;
import dev.warfare.entity.DeviceKind;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A mine or a C4 charge in the hand; used on a block it is put down there. */
public class DeviceItem extends Item {
	public final DeviceKind kind;

	public DeviceItem(DeviceKind kind, Properties properties) {
		super(properties);
		this.kind = kind;
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Player player = context.getPlayer();
		Level level = context.getLevel();
		if (player == null) return InteractionResult.PASS;
		if (level.isClientSide()) return InteractionResult.SUCCESS;

		Direction face = context.getClickedFace();
		if (!this.kind.anyFace && face != Direction.UP) {
			player.sendOverlayMessage(Component.translatable("message.warfare.mine.floor"));
			return InteractionResult.FAIL;
		}
		Vec3 point = context.getClickLocation();
		if (!level.getEntitiesOfClass(DeviceEntity.class, new AABB(point, point).inflate(0.25), e -> true).isEmpty()) {
			player.sendOverlayMessage(Component.translatable("message.warfare.mine.taken"));
			return InteractionResult.FAIL;
		}
		level.addFreshEntity(DeviceEntity.create(level, this.kind, point, face, player));
		level.playSound(null, point.x, point.y, point.z, SoundEvents.TRIPWIRE_ATTACH, SoundSource.PLAYERS, 1f, 0.8f);
		player.sendOverlayMessage(Component.translatable(this.kind == DeviceKind.C4
				? "message.warfare.c4.placed" : "message.warfare.mine.placed"));
		if (!player.hasInfiniteMaterials()) context.getItemInHand().shrink(1);
		return InteractionResult.SUCCESS;
	}
}
