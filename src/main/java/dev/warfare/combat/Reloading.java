package dev.warfare.combat;

import dev.warfare.item.GunItem;
import dev.warfare.item.GunSpec;
import dev.warfare.registry.ModComponents;
import dev.warfare.registry.ModItems;
import dev.warfare.registry.ModSounds;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;

/**
 * Reload and pump/bolt timers. The model stage in custom_model_data drives the animation:
 * 0 ready, 1 magazine out, 2 magazine going in, 3 charging handle pulled, 4 pump or bolt cycling.
 */
public final class Reloading {
	public static void start(ServerPlayer player, ItemStack stack, GunSpec spec) {
		if (GunItem.reloadLeft(stack) > 0 || GunItem.ammo(stack) >= spec.magazine) return;
		if (!player.hasInfiniteMaterials() && count(player, spec) == 0) {
			player.sendOverlayMessage(Component.translatable("message.warfare.no_ammo",
					Component.translatable("item.warfare." + spec.ammo.id)));
			return;
		}
		stack.set(ModComponents.RELOAD, spec.reload);
		stack.remove(ModComponents.CYCLE);
		if (!spec.perShell) sound(player, ModSounds.mech(spec, "mag_out"));
	}

	public static void cancel(ItemStack stack) {
		if (stack.has(ModComponents.RELOAD)) {
			stack.remove(ModComponents.RELOAD);
			stage(stack, 0);
		}
	}

	public static void tick(ServerLevel level, ServerPlayer player, ItemStack stack, GunSpec spec, boolean held) {
		int reload = GunItem.reloadLeft(stack);
		int cycle = stack.getOrDefault(ModComponents.CYCLE, 0);
		if (!held) {
			if (reload > 0) cancel(stack);
			return;
		}
		if (reload > 0) {
			reload--;
			float progress = 1f - (float) reload / spec.reload;
			int before = stage(stack);
			// The charging handle is only needed when the magazine ran dry.
			boolean empty = GunItem.ammo(stack) == 0;
			int next;
			if (spec.perShell) next = progress < 0.55f ? 1 : 2;
			else if (progress < 0.14f) next = 0;
			else if (progress < 0.55f) next = 1;
			else if (progress < 0.74f) next = 2;
			else if (progress < 0.9f) next = empty ? 3 : 2;
			else next = 0;
			if (next != before) {
				if (next == 2) sound(player, ModSounds.mech(spec, spec.perShell ? "shell" : "mag_in"));
				if (next == 3) sound(player, ModSounds.mech(spec, "bolt_fwd"));
				stage(stack, next);
			}
			if (reload == 0) {
				finish(player, stack, spec);
			} else {
				stack.set(ModComponents.RELOAD, reload);
			}
		} else if (cycle > 0) {
			cycle--;
			if (cycle == spec.cycle * 3 / 4) sound(player, ModSounds.mech(spec, "bolt_back"));
			if (cycle == spec.cycle * 9 / 20) sound(player, ModSounds.mech(spec, "bolt_fwd"));
			stage(stack, cycle > 2 && cycle < spec.cycle - 2 ? 4 : 0);
			if (cycle == 0) stack.remove(ModComponents.CYCLE);
			else stack.set(ModComponents.CYCLE, cycle);
		} else if (stage(stack) != 0) {
			stage(stack, 0);
		}
	}

	private static void finish(ServerPlayer player, ItemStack stack, GunSpec spec) {
		stack.remove(ModComponents.RELOAD);
		int ammo = GunItem.ammo(stack);
		int want = spec.perShell ? 1 : spec.magazine - ammo;
		int got = player.hasInfiniteMaterials() ? want : take(player, spec, want);
		stack.set(ModComponents.AMMO, ammo + got);
		stage(stack, 0);
		if (spec.perShell && got > 0 && ammo + got < spec.magazine) {
			if (player.hasInfiniteMaterials() || count(player, spec) > 0) stack.set(ModComponents.RELOAD, spec.reload);
		}
	}

	public static int count(ServerPlayer player, GunSpec spec) {
		Item item = ModItems.ammo(spec.ammo);
		Inventory inventory = player.getInventory();
		int count = 0;
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack slot = inventory.getItem(i);
			if (slot.getItem() == item) count += slot.getCount();
		}
		return count;
	}

	private static int take(ServerPlayer player, GunSpec spec, int want) {
		Item item = ModItems.ammo(spec.ammo);
		Inventory inventory = player.getInventory();
		int taken = 0;
		for (int i = 0; i < inventory.getContainerSize() && taken < want; i++) {
			ItemStack slot = inventory.getItem(i);
			if (slot.getItem() == item) {
				int amount = Math.min(want - taken, slot.getCount());
				slot.shrink(amount);
				taken += amount;
			}
		}
		return taken;
	}

	private static int stage(ItemStack stack) {
		CustomModelData data = stack.get(DataComponents.CUSTOM_MODEL_DATA);
		Float value = data == null ? null : data.getFloat(0);
		return value == null ? 0 : value.intValue();
	}

	public static void stage(ItemStack stack, int stage) {
		if (stage(stack) == stage) return;
		stack.set(DataComponents.CUSTOM_MODEL_DATA,
				new CustomModelData(List.of((float) stage), List.of(), List.of(), List.of()));
	}

	/** For everyone else: the player's own client plays these in step with its animation. */
	private static void sound(ServerPlayer player, SoundEvent sound) {
		player.level().playSound(player, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, 1f, 1f);
	}
}
