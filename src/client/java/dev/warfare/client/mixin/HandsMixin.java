package dev.warfare.client.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.warfare.client.GunController;
import dev.warfare.client.GunModelData;
import dev.warfare.item.GunItem;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

/** First person animation of guns: raising to the eye, recoil and reload movement. */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public class HandsMixin {
	@WrapMethod(method = "submitArmWithItem")
	private void warfare$gun(PlayerRenderState player, FirstPersonHandsAndItemsRenderState hands, float partial, float pitch,
			InteractionHand hand, float attack, ItemStack stack, float equip, PoseStack pose, SubmitNodeCollector collector,
			int light, Operation<Void> original) {
		if (hand != InteractionHand.MAIN_HAND) {
			// Both hands are busy with the gun.
			if (hands.mainHandItem.getItem() instanceof GunItem) return;
			original.call(player, hands, partial, pitch, hand, attack, stack, equip, pose, collector, light);
			return;
		}
		if (!(stack.getItem() instanceof GunItem gun)) {
			original.call(player, hands, partial, pitch, hand, attack, stack, equip, pose, collector, light);
			return;
		}
		float aim = GunController.aim(partial);
		if (gun.spec.scoped && aim > 0.85f) return;

		float kick = GunController.kick(partial);
		float reload = 0;
		int left = GunItem.reloadLeft(stack);
		if (left > 0) {
			float progress = Mth.clamp(1f - (left - partial) / gun.spec.reload, 0f, 1f);
			// Ease in at the start and out at the end.
			reload = gun.spec.perShell ? 0.6f : Mth.clamp(Math.min(progress * 6f, (1f - progress) * 6f), 0f, 1f);
		}
		float[] offset = GunModelData.aimOffset(gun.spec);
		pose.pushPose();
		pose.translate(offset[0] * aim, offset[1] * aim, offset[2] * aim);
		// While reloading the gun comes up towards the middle so the magazine can be seen.
		pose.translate(-0.2f * reload, 0.2f * reload, -0.06f * reload);
		pose.translate(0f, 0.015f * kick * (1f - aim * 0.7f), 0.09f * kick);
		// Rotations turn around the place where the gun is held.
		pose.translate(0.56f, -0.52f, -0.72f);
		pose.rotateDegrees(Axis.XP, kick * (5f - 3.5f * aim) + reload * 8f);
		pose.rotateDegrees(Axis.ZP, reload * -22f);
		pose.rotateDegrees(Axis.YP, reload * 14f);
		pose.translate(-0.56f, 0.52f, 0.72f);
		original.call(player, hands, partial, pitch, hand, 0f, stack, equip, pose, collector, light);
		pose.popPose();
	}
}
