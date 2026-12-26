package dev.warfare.net;

import dev.warfare.combat.Ballistics;
import dev.warfare.combat.Reloading;
import dev.warfare.item.GunItem;
import dev.warfare.item.GunSpec;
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
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public final class Net {
	/** The earliest game time of each player's next shot. */
	private static final Map<UUID, Double> NEXT_SHOT = new HashMap<>();

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(Payloads.Fire.TYPE, Payloads.Fire.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Payloads.Action.TYPE, Payloads.Action.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Payloads.Muzzle.TYPE, Payloads.Muzzle.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Payloads.Impact.TYPE, Payloads.Impact.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Payloads.Fire.TYPE,
				(payload, context) -> fire(context.player(), payload.aiming()));
		ServerPlayNetworking.registerGlobalReceiver(Payloads.Action.TYPE,
				(payload, context) -> action(context.player(), payload.action()));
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
		float spread = aiming ? spec.aimSpread : spec.hipSpread;
		if (player.isSprinting() || !player.onGround()) spread += 2.5f;
		else if (player.isShiftKeyDown()) spread *= 0.7f;
		Ballistics.fire(player.level(), player, spec, player.getLookAngle(), spread, 1f, aiming);
	}

	private static void action(ServerPlayer player, int action) {
		if (action == Payloads.Action.RELOAD) {
			ItemStack stack = player.getMainHandItem();
			if (stack.getItem() instanceof GunItem gun) Reloading.start(player, stack, gun.spec);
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

	public static void muzzle(ServerLevel level, LivingEntity shooter, GunSpec spec, Vec3 pos) {
		// Shots are heard further than anything is seen.
		for (ServerPlayer player : level.players()) {
			if (player.position().distanceToSqr(pos) < 208 * 208) {
				ServerPlayNetworking.send(player, new Payloads.Muzzle(shooter.getId(), spec.ordinal(), pos));
			}
		}
	}

	public static void impact(ServerLevel level, Vec3 from, Vec3 to, Vec3 normal, BlockPos block, boolean flesh) {
		send(level, to, new Payloads.Impact(from, to, normal, block, flesh));
	}

	private static void send(ServerLevel level, Vec3 near, CustomPacketPayload payload) {
		for (ServerPlayer player : level.players()) {
			if (player.position().distanceToSqr(near) < 160 * 160) ServerPlayNetworking.send(player, payload);
		}
	}
}
