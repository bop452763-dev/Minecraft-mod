package dev.warfare.client.mixin;

import dev.warfare.client.GunController;
import dev.warfare.item.GunSpec;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Entity.class)
public class EntityMixin {
	/** Slower mouse while zoomed in, so that the scope can be used. */
	@ModifyVariable(method = "turn", at = @At("HEAD"), ordinal = 0, argsOnly = true)
	private double warfare$yaw(double value) {
		return value * this.warfare$sensitivity();
	}

	@ModifyVariable(method = "turn", at = @At("HEAD"), ordinal = 1, argsOnly = true)
	private double warfare$pitch(double value) {
		return value * this.warfare$sensitivity();
	}

	private double warfare$sensitivity() {
		if ((Object) this != Minecraft.getInstance().player) return 1;
		GunSpec gun = GunController.heldGun();
		if (gun == null) return 1;
		float aim = GunController.aim(1f);
		return 1 - aim * (1 - Math.max(0.2f, gun.zoom));
	}
}
