package dev.warfare.client.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.warfare.client.GunController;
import dev.warfare.client.GunRenderer;
import dev.warfare.item.GunItem;
import dev.warfare.item.Loadout;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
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
		if (GunController.aim(partial) > 0.85f && Loadout.of(stack).overlay != Loadout.Overlay.NONE) return;
		GunRenderer.render(gun.spec, stack, partial, equip, pose, collector, light);
	}
}
