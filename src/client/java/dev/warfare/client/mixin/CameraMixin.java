package dev.warfare.client.mixin;

import dev.warfare.client.GunController;
import dev.warfare.item.GunSpec;
import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public class CameraMixin {
	/** Zoom while aiming. */
	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void warfare$zoom(float partial, CallbackInfoReturnable<Float> info) {
		// Runs every frame: the place to move the view smoothly.
		GunController.frame();
		GunSpec gun = GunController.heldGun();
		if (gun == null) return;
		float aim = GunController.aim(partial);
		if (aim > 0) info.setReturnValue(info.getReturnValueF() * Mth.lerp(aim, 1f, gun.zoom));
	}
}
