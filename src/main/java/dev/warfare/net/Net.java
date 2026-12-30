package dev.warfare.net;

import dev.warfare.combat.Ballistics;
import dev.warfare.combat.Defusal;
import dev.warfare.combat.Reloading;
import dev.warfare.entity.DeviceEntity;
import dev.warfare.entity.DeviceKind;
import dev.warfare.item.AmmoKind;
import dev.warfare.item.Attachment;
import dev.warfare.item.GunItem;
import dev.warfare.item.GunSpec;
import dev.warfare.item.Loadout;
import dev.warfare.item.Slot;
import dev.warfare.registry.ModComponents;
import dev.warfare.registry.ModItems;
import dev.warfare.registry.ModSounds;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public final class Net {
	/** The earliest game time of each player's next shot. */
	private static final Map<UUID, Double> NEXT_SHOT = new HashMap<>();

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(Payloads.Fire.TYPE, Payloads.Fire.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Payloads.Action.TYPE, Payloads.Action.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Payloads.Attach.TYPE, Payloads.Attach.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Payloads.DefuseInput.TYPE, Payloads.DefuseInput.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Payloads.ChargeCommand.TYPE, Payloads.ChargeCommand.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Payloads.DefuseState.TYPE, Payloads.DefuseState.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Payloads.Muzzle.TYPE, Payloads.Muzzle.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Payloads.DefuseInput.TYPE,
				(payload, context) -> Defusal.input(context.player(), payload.entity(), payload.position()));
		ServerPlayNetworking.registerGlobalReceiver(Payloads.ChargeCommand.TYPE,
				(payload, context) -> charge(context.player(), payload.entity(), payload.command()));
		PayloadTypeRegistry.clientboundPlay().register(Payloads.Impact.TYPE, Payloads.Impact.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Payloads.Fire.TYPE,
				(payload, context) -> fire(context.player(), payload.aiming()));
		ServerPlayNetworking.registerGlobalReceiver(Payloads.Action.TYPE,
				(payload, context) -> action(context.player(), payload.action()));
		ServerPlayNetworking.registerGlobalReceiver(Payloads.Attach.TYPE,
				(payload, context) -> attach(context.player(), payload.slot()));
		ServerTickEvents.END_SERVER_TICK.register(server ->
				server.getPlayerList().getPlayers().forEach(Net::equipment));
	}

	public static void fire(ServerPlayer player, boolean aiming) {
		ItemStack stack = player.getMainHandItem();
		if (!(stack.getItem() instanceof GunItem gun) || player.isSpectator() || !player.isAlive()) return;
		GunSpec spec = gun.spec;
		if (stack.getOrDefault(ModComponents.CYCLE, 0) > 0) return;
		int ammo = GunItem.ammo(stack);
		if (ammo <= 0) return;
		if (GunItem.reloadLeft(stack) > 0) {
			// Shell by shell reloads can be interrupted by shooting.
			if (!spec.perShell) return;
			Reloading.cancel(stack);
		}
		double now = player.level().getGameTime();
		double next = NEXT_SHOT.getOrDefault(player.getUUID(), 0.0);
		if (next > now + 2.0 && next < now + 100) return;
		NEXT_SHOT.put(player.getUUID(), Math.max(next, now - 1.0) + spec.delay);

		stack.set(ModComponents.AMMO, ammo - 1);
		if (spec.cycle > 0 && ammo > 1) stack.set(ModComponents.CYCLE, spec.cycle);
		Loadout loadout = Loadout.of(stack);
		float spread = aiming ? loadout.aimSpread : loadout.hipSpread;
		if (loadout.has(Attachment.BIPOD) && player.isShiftKeyDown()) spread *= Attachment.BIPOD.aim;
		if (player.isSprinting() || !player.onGround()) spread += 2.5f;
		else if (player.isShiftKeyDown()) spread *= 0.7f;
		Ballistics.fire(player.level(), player, loadout, player.getLookAngle(), spread, 1f, aiming);
	}

	private static void action(ServerPlayer player, int action) {
		if (action == Payloads.Action.RELOAD) {
			ItemStack stack = player.getMainHandItem();
			if (stack.getItem() instanceof GunItem gun) Reloading.start(player, stack, gun.spec);
		} else if (action == Payloads.Action.AMMO_KIND) {
			ItemStack stack = player.getMainHandItem();
			if (stack.getItem() instanceof GunItem gun) Reloading.switchKind(player, stack, gun.spec);
		} else if (action == Payloads.Action.GAS_MASK) {
			gasMask(player);
		} else if (action == Payloads.Action.NIGHT_VISION) {
			ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
			if (helmet.getItem() != ModItems.NVG_HELMET) return;
			boolean on = !helmet.getOrDefault(ModComponents.NVG_ON, false);
			helmet.set(ModComponents.NVG_ON, on);
			if (!on) player.removeEffect(MobEffects.NIGHT_VISION);
			player.level().playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.NVG, SoundSource.PLAYERS,
					1f, on ? 1f : 0.7f);
		}
	}

	/**
	 * Cycles one slot through the attachments the player carries: each call puts on the next one, and after the
	 * last the slot is left empty.
	 */
	public static void attach(ServerPlayer player, int index) {
		ItemStack stack = player.getMainHandItem();
		if (!(stack.getItem() instanceof GunItem gun) || index < 0 || index >= Slot.values().length
				|| player.isSpectator() || !player.isAlive()) return;
		Slot slot = Slot.values()[index];
		Loadout before = Loadout.of(stack);
		Attachment current = before.get(slot);
		Attachment next = null;
		Attachment[] all = Attachment.values();
		for (int i = current == null ? 0 : current.ordinal() + 1; i < all.length && next == null; i++) {
			if (all[i].slot == slot && all[i].fits(gun.spec)
					&& (player.hasInfiniteMaterials() || player.getInventory().countItem(ModItems.attachment(all[i])) > 0)) {
				next = all[i];
			}
		}
		if (next == null && current == null) {
			player.sendOverlayMessage(Component.translatable("message.warfare.no_attachment"));
			return;
		}
		Reloading.cancel(stack);
		if (!player.hasInfiniteMaterials()) {
			if (next != null) take(player, ModItems.attachment(next));
			if (current != null) Reloading.give(player, new ItemStack(ModItems.attachment(current)));
		}
		if (next == null) stack.remove(ModComponents.attachment(slot));
		else stack.set(ModComponents.attachment(slot), next.id);
		// A smaller magazine does not hold what was in the bigger one.
		Reloading.unload(player, stack, gun.spec, before.ammo, GunItem.ammo(stack) - Loadout.of(stack).magazine);
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.mech(gun.spec, "mag_in"),
				SoundSource.PLAYERS, 1f, 1.2f);
	}

	private static void take(ServerPlayer player, Item item) {
		Inventory inventory = player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			if (inventory.getItem(i).getItem() == item) {
				inventory.getItem(i).shrink(1);
				return;
			}
		}
	}

	/** A button on the screen of a C4 charge. Only its owner, standing next to it, is obeyed. */
	public static void charge(ServerPlayer player, int entity, int command) {
		if (!(player.level() instanceof ServerLevel level) || !(level.getEntity(entity) instanceof DeviceEntity device)) return;
		if (device.kind() != DeviceKind.C4 || !device.ownedBy(player) || player.distanceToSqr(device) > 64) return;
		if (command == -1) {
			if (device.timer() < 0) device.disarm(level);
		} else if (command == 0) {
			device.setTimer(-1);
		} else if (command == 10 || command == 30 || command == 60) {
			device.setTimer(command * 20);
		}
	}

	/** The gas mask key: takes it off the head, or puts on the first one carried. */
	public static void gasMask(ServerPlayer player) {
		if (player.isSpectator() || !player.isAlive()) return;
		ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
		Inventory inventory = player.getInventory();
		if (helmet.getItem() == ModItems.GAS_MASK) {
			ItemStack mask = helmet.copy();
			if (!inventory.add(mask)) {
				player.sendOverlayMessage(Component.translatable("message.warfare.mask.full"));
				return;
			}
			player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
			player.sendOverlayMessage(Component.translatable("message.warfare.mask.off"));
		} else {
			int found = -1;
			for (int i = 0; i < inventory.getContainerSize() && found < 0; i++) {
				if (inventory.getItem(i).getItem() == ModItems.GAS_MASK) found = i;
			}
			if (found < 0) {
				player.sendOverlayMessage(Component.translatable("message.warfare.mask.none"));
				return;
			}
			// Whatever was on the head takes the place of the mask.
			ItemStack mask = inventory.getItem(found);
			ItemStack worn = helmet.copy();
			inventory.setItem(found, worn);
			player.setItemSlot(EquipmentSlot.HEAD, mask);
			player.sendOverlayMessage(Component.translatable("message.warfare.mask.on"));
		}
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.MASK_ON, SoundSource.PLAYERS, 1f, 1f);
	}

	/** Passive effects of worn equipment. */
	private static void equipment(ServerPlayer player) {
		ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
		if (helmet.getItem() == ModItems.NVG_HELMET && helmet.getOrDefault(ModComponents.NVG_ON, false)) {
			MobEffectInstance current = player.getEffect(MobEffects.NIGHT_VISION);
			if (current == null || current.getDuration() < 220) {
				player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 260, 0, false, false, false));
			}
		}
		if (helmet.getItem() == ModItems.GAS_MASK) {
			player.removeEffect(MobEffects.POISON);
			player.removeEffect(MobEffects.NAUSEA);
		}
	}

	public static void muzzle(ServerLevel level, LivingEntity shooter, Loadout loadout, Vec3 pos) {
		int flags = (loadout.suppressed ? Payloads.Muzzle.SUPPRESSED : 0) | (loadout.flash ? 0 : Payloads.Muzzle.NO_FLASH)
				| (loadout.ammo == AmmoKind.SUBSONIC ? Payloads.Muzzle.SUBSONIC : 0);
		// Shots are heard further than anything is seen; a suppressed one not nearly as far.
		double reach = loadout.suppressed ? 64 : 208;
		for (ServerPlayer player : level.players()) {
			if (player.position().distanceToSqr(pos) < reach * reach) {
				ServerPlayNetworking.send(player, new Payloads.Muzzle(shooter.getId(), loadout.gun.ordinal(), pos, flags));
			}
		}
	}

	public static void impact(ServerLevel level, Vec3 from, Vec3 to, Vec3 normal, BlockPos block, boolean flesh,
			AmmoKind ammo) {
		send(level, to, new Payloads.Impact(from, to, normal, block, flesh, ammo.ordinal()));
	}

	private static void send(ServerLevel level, Vec3 near, CustomPacketPayload payload) {
		for (ServerPlayer player : level.players()) {
			if (player.position().distanceToSqr(near) < 160 * 160) ServerPlayNetworking.send(player, payload);
		}
	}
}
