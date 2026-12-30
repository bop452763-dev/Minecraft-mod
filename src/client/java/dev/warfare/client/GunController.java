package dev.warfare.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.warfare.Warfare;
import dev.warfare.item.AmmoKind;
import dev.warfare.item.Attachment;
import dev.warfare.item.GunItem;
import dev.warfare.item.GunSpec;
import dev.warfare.item.Loadout;
import dev.warfare.net.Payloads;
import dev.warfare.registry.ModSounds;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/** Trigger, aiming, recoil and the keys of the mod. */
public final class GunController {
	public static KeyMapping reloadKey;
	public static KeyMapping nightVisionKey;
	public static KeyMapping modifyKey;
	public static KeyMapping ammoKey;
	public static KeyMapping maskKey;

	private static float cooldown;
	private static boolean attackWasDown;
	private static float aim;
	private static float aimOld;
	/** Recoil still to be applied to the view, and how much of it will settle back down. */
	private static float pendingPitch;
	private static float pendingYaw;
	private static float settle;
	private static long lastFrame;
	/** Set by the client game test, which has no real mouse. */
	public static boolean forceAim;

	public static void init() {
		KeyMapping.Category category = KeyMapping.Category.register(Warfare.id("warfare"));
		reloadKey = key("key.warfare.reload", InputConstants.KEY_R, category);
		nightVisionKey = key("key.warfare.night_vision", InputConstants.KEY_V, category);
		modifyKey = key("key.warfare.modify", InputConstants.KEY_H, category);
		ammoKey = key("key.warfare.ammo_kind", InputConstants.KEY_B, category);
		maskKey = key("key.warfare.gas_mask", InputConstants.KEY_G, category);
		// With a gun in hand the left button shoots instead of punching or mining.
		ClientPreAttackCallback.EVENT.register((client, player, clicks) -> player.getMainHandItem().getItem() instanceof GunItem);
		ClientTickEvents.END_CLIENT_TICK.register(GunController::tick);
	}

	private static KeyMapping key(String name, int code, KeyMapping.Category category) {
		return KeyMappingHelper.registerKeyMapping(new KeyMapping(name, InputConstants.Type.KEYBOARD, code, category));
	}

	public static GunSpec heldGun() {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null) return null;
		return player.getMainHandItem().getItem() instanceof GunItem gun ? gun.spec : null;
	}

	/** The gun in hand with everything on it, or null. */
	public static Loadout held() {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null || !(player.getMainHandItem().getItem() instanceof GunItem)) return null;
		return Loadout.of(player.getMainHandItem());
	}

	/** How far the gun is raised to the eye, from 0 to 1, easing at both ends. */
	public static float aim(float partial) {
		float a = Mth.lerp(partial, aimOld, aim);
		return a * a * (3 - 2 * a);
	}

	/** Moves the view a little every frame, so recoil is a smooth kick and not a jump. */
	public static void frame() {
		Minecraft client = Minecraft.getInstance();
		long now = System.nanoTime();
		float seconds = Math.min(0.05f, (now - lastFrame) / 1e9f);
		lastFrame = now;
		LocalPlayer player = client.player;
		if (player == null || client.isPaused()) return;
		float rise = 1 - (float) Math.exp(-seconds * 32);
		float pitch = pendingPitch * rise;
		float yaw = pendingYaw * rise;
		pendingPitch -= pitch;
		pendingYaw -= yaw;
		float back = settle * (1 - (float) Math.exp(-seconds * 6));
		settle -= back;
		float up = pitch - back;
		// turn() takes mouse units and moves the previous rotation along, which keeps the camera steady.
		if (Math.abs(up) > 1e-4f || Math.abs(yaw) > 1e-4f) player.turn(yaw / 0.15, -up / 0.15);
	}

	public static float partialTick() {
		return Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true);
	}

	private static void tick(Minecraft client) {
		LocalPlayer player = client.player;
		aimOld = aim;
		GunAnim.tick(client);
		GunAudio.tick();
		ClientEffects.lasers(client);
		if (cooldown > 0) cooldown -= 1;
		if (player == null) {
			aim = aimOld = 0;
			return;
		}
		boolean playing = client.gui.screen() == null;
		while (nightVisionKey.consumeClick()) {
			ClientPlayNetworking.send(new Payloads.Action(Payloads.Action.NIGHT_VISION));
		}

		while (maskKey.consumeClick()) {
			ClientPlayNetworking.send(new Payloads.Action(Payloads.Action.GAS_MASK));
		}

		ItemStack stack = player.getMainHandItem();
		Loadout loadout = held();
		GunSpec spec = loadout == null ? null : loadout.gun;
		boolean reloading = spec != null && GunItem.reloadLeft(stack) > 0;
		boolean wantAim = spec != null && (forceAim || playing && client.options.keyUse.isDown())
				&& !player.isSprinting() && (!reloading || spec.perShell);
		float step = 0.25f * (loadout == null ? 1f : loadout.aimSpeed);
		aim = Mth.clamp(aim + (wantAim ? step : -step), 0f, 1f);

		while (reloadKey.consumeClick()) {
			if (spec != null) ClientPlayNetworking.send(new Payloads.Action(Payloads.Action.RELOAD));
		}
		while (ammoKey.consumeClick()) {
			if (spec != null) ClientPlayNetworking.send(new Payloads.Action(Payloads.Action.AMMO_KIND));
		}
		while (modifyKey.consumeClick()) {
			if (spec != null && playing) client.gui.setScreen(new GunModScreen());
		}
		boolean attack = spec != null && playing && client.options.keyAttack.isDown();
		if (attack && (spec.auto || !attackWasDown) && cooldown <= 0) {
			if (GunItem.ammo(stack) <= 0) {
				if (!attackWasDown) {
					GunAudio.own(ModSounds.mech(spec, "dry"), 1f, 1f);
					ClientPlayNetworking.send(new Payloads.Action(Payloads.Action.RELOAD));
				}
				cooldown = 4;
			} else if ((!reloading || spec.perShell) && stack.getOrDefault(dev.warfare.registry.ModComponents.CYCLE, 0) == 0) {
				shoot(player, loadout);
				cooldown += spec.delay;
			}
		}
		attackWasDown = attack;
	}

	public static void shoot(LocalPlayer player, Loadout loadout) {
		ClientPlayNetworking.send(new Payloads.Fire(aim > 0.6f));
		float strength = loadout.recoil * (aim > 0.6f ? 0.6f : 1f) * (player.isShiftKeyDown() ? 0.7f : 1f);
		if (loadout.has(Attachment.BIPOD) && player.isShiftKeyDown()) strength *= Attachment.BIPOD.recoil;
		pendingPitch += strength;
		pendingYaw += (player.getRandom().nextFloat() - 0.5f) * strength * 0.7f;
		settle += strength * 0.55f;
		GunAnim.shot();
		int flags = (loadout.suppressed ? Payloads.Muzzle.SUPPRESSED : 0) | (loadout.flash ? 0 : Payloads.Muzzle.NO_FLASH)
				| (loadout.ammo == AmmoKind.SUBSONIC ? Payloads.Muzzle.SUBSONIC : 0);
		GunAudio.shot(player.getId(), loadout.gun, player.getEyePosition(), true, flags);
	}
}
