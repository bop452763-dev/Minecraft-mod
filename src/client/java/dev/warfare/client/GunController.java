package dev.warfare.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.warfare.Warfare;
import dev.warfare.item.GunItem;
import dev.warfare.item.GunSpec;
import dev.warfare.net.Payloads;
import dev.warfare.registry.ModSounds;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/** Trigger, aiming, recoil and the keys of the mod. */
public final class GunController {
	public static KeyMapping reloadKey;
	public static KeyMapping nightVisionKey;

	private static float cooldown;
	private static boolean attackWasDown;
	private static float aim;
	private static float aimOld;
	private static float kick;
	private static float kickOld;
	private static float recoilLeft;
	/** Set by the client game test, which has no real mouse. */
	public static boolean forceAim;

	public static void init() {
		KeyMapping.Category category = KeyMapping.Category.register(Warfare.id("warfare"));
		reloadKey = KeyMappingHelper.registerKeyMapping(
				new KeyMapping("key.warfare.reload", InputConstants.Type.KEYBOARD, InputConstants.KEY_R, category));
		nightVisionKey = KeyMappingHelper.registerKeyMapping(
				new KeyMapping("key.warfare.night_vision", InputConstants.Type.KEYBOARD, InputConstants.KEY_V, category));
		// With a gun in hand the left button shoots instead of punching or mining.
		ClientPreAttackCallback.EVENT.register((client, player, clicks) -> player.getMainHandItem().getItem() instanceof GunItem);
		ClientTickEvents.END_CLIENT_TICK.register(GunController::tick);
	}

	public static GunSpec heldGun() {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null) return null;
		return player.getMainHandItem().getItem() instanceof GunItem gun ? gun.spec : null;
	}

	/** How far the gun is raised to the eye, from 0 to 1. */
	public static float aim(float partial) {
		return Mth.lerp(partial, aimOld, aim);
	}

	public static float kick(float partial) {
		return Mth.lerp(partial, kickOld, kick);
	}

	public static float partialTick() {
		return Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true);
	}

	private static void tick(Minecraft client) {
		LocalPlayer player = client.player;
		aimOld = aim;
		kickOld = kick;
		kick *= 0.55f;
		if (cooldown > 0) cooldown -= 1;
		if (player == null) {
			aim = aimOld = 0;
			return;
		}
		boolean playing = client.gui.screen() == null;
		while (nightVisionKey.consumeClick()) {
			ClientPlayNetworking.send(new Payloads.Action(Payloads.Action.NIGHT_VISION));
		}

		GunSpec spec = heldGun();
		ItemStack stack = player.getMainHandItem();
		boolean reloading = spec != null && GunItem.reloadLeft(stack) > 0;
		boolean wantAim = spec != null && (forceAim || playing && client.options.keyUse.isDown())
				&& !player.isSprinting() && (!reloading || spec.perShell);
		aim = Mth.clamp(aim + (wantAim ? 0.34f : -0.34f), 0f, 1f);

		if (recoilLeft > 0.05f) {
			// The muzzle settles back part of the way after each shot.
			float back = recoilLeft * 0.25f;
			player.setXRot(player.getXRot() + back);
			recoilLeft -= back;
		}

		while (reloadKey.consumeClick()) {
			if (spec != null) ClientPlayNetworking.send(new Payloads.Action(Payloads.Action.RELOAD));
		}
		boolean attack = spec != null && playing && client.options.keyAttack.isDown();
		if (attack && (spec.auto || !attackWasDown) && cooldown <= 0) {
			if (GunItem.ammo(stack) <= 0) {
				if (!attackWasDown) {
					client.level.playLocalSound(player, ModSounds.DRY, SoundSource.PLAYERS, 1f, 1f);
					ClientPlayNetworking.send(new Payloads.Action(Payloads.Action.RELOAD));
				}
				cooldown = 4;
			} else if ((!reloading || spec.perShell) && stack.getOrDefault(dev.warfare.registry.ModComponents.CYCLE, 0) == 0) {
				shoot(player, spec);
				cooldown += spec.delay;
			}
		}
		attackWasDown = attack;
	}

	public static void shoot(LocalPlayer player, GunSpec spec) {
		ClientPlayNetworking.send(new Payloads.Fire(aim > 0.6f));
		float strength = spec.recoil * (aim > 0.6f ? 0.6f : 1f) * (player.isShiftKeyDown() ? 0.7f : 1f);
		player.setXRot(Math.max(-90f, player.getXRot() - strength));
		player.setYRot(player.getYRot() + (player.getRandom().nextFloat() - 0.5f) * strength * 0.7f);
		recoilLeft += strength * 0.55f;
		kick = Math.min(1.5f, kick + 0.45f + spec.recoil * 0.1f);
	}
}
