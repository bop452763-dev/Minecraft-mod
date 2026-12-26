package dev.warfare.combat;

import dev.warfare.item.AmmoKind;
import dev.warfare.item.GunItem;
import dev.warfare.item.GunSpec;
import dev.warfare.item.Loadout;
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
		Loadout loadout = Loadout.of(stack);
		if (GunItem.reloadLeft(stack) > 0 || GunItem.ammo(stack) >= loadout.magazine) return;
		if (!player.hasInfiniteMaterials() && count(player, spec, loadout.ammo) == 0) {
			// Nothing left of this kind: an empty gun takes whatever else fits it.
			AmmoKind other = GunItem.ammo(stack) == 0 ? nextKind(player, spec, loadout.ammo) : null;
			if (other == null) {
				player.sendOverlayMessage(Component.translatable("message.warfare.no_ammo",
						ammoName(spec, loadout.ammo)));
				return;
			}
			setKind(stack, other);
			loadout = Loadout.of(stack);
		}
		stack.set(ModComponents.RELOAD, loadout.reload);
		stack.remove(ModComponents.CYCLE);
		if (!spec.perShell) sound(player, ModSounds.mech(spec, "mag_out"));
	}

	/** Unloads the gun and loads the next kind of ammo that is at hand. */
	public static void switchKind(ServerPlayer player, ItemStack stack, GunSpec spec) {
		Loadout loadout = Loadout.of(stack);
		AmmoKind next = nextKind(player, spec, loadout.ammo);
		if (next == null) {
			player.sendOverlayMessage(Component.translatable("message.warfare.no_other_ammo"));
			return;
		}
		cancel(stack);
		unload(player, stack, spec, loadout.ammo, GunItem.ammo(stack));
		setKind(stack, next);
		player.sendOverlayMessage(Component.translatable("message.warfare.ammo_kind", ammoName(spec, next)));
		start(player, stack, spec);
	}

	private static AmmoKind nextKind(ServerPlayer player, GunSpec spec, AmmoKind current) {
		AmmoKind[] kinds = AmmoKind.values();
		for (int i = 1; i < kinds.length; i++) {
			AmmoKind kind = kinds[(current.ordinal() + i) % kinds.length];
			if (kind.fits(spec.ammo) && (player.hasInfiniteMaterials() || count(player, spec, kind) > 0)) return kind;
		}
		return null;
	}

	private static void setKind(ItemStack stack, AmmoKind kind) {
		if (kind == AmmoKind.STANDARD) stack.remove(ModComponents.AMMO_KIND);
		else stack.set(ModComponents.AMMO_KIND, kind.id);
	}

	private static Component ammoName(GunSpec spec, AmmoKind kind) {
		return Component.translatable("item.warfare." + spec.ammo.id + kind.suffix);
	}

	/** Takes rounds out of the gun and gives them back to the player. */
	public static void unload(ServerPlayer player, ItemStack stack, GunSpec spec, AmmoKind kind, int rounds) {
		if (rounds <= 0) return;
		stack.set(ModComponents.AMMO, GunItem.ammo(stack) - rounds);
		if (!player.hasInfiniteMaterials()) give(player, new ItemStack(ModItems.ammo(spec.ammo, kind), rounds));
	}

	public static void give(ServerPlayer player, ItemStack stack) {
		if (!player.getInventory().add(stack)) player.spawnAtLocation(player.level(), stack);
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
			float progress = 1f - (float) reload / Loadout.of(stack).reload;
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
		Loadout loadout = Loadout.of(stack);
		int ammo = GunItem.ammo(stack);
		int want = spec.perShell ? 1 : loadout.magazine - ammo;
		int got = player.hasInfiniteMaterials() ? want : take(player, spec, loadout.ammo, want);
		stack.set(ModComponents.AMMO, ammo + got);
		stage(stack, 0);
		if (spec.perShell && got > 0 && ammo + got < loadout.magazine) {
			if (player.hasInfiniteMaterials() || count(player, spec, loadout.ammo) > 0) {
				stack.set(ModComponents.RELOAD, loadout.reload);
			}
		}
	}

	public static int count(ServerPlayer player, GunSpec spec, AmmoKind kind) {
		Item item = ModItems.ammo(spec.ammo, kind);
		Inventory inventory = player.getInventory();
		int count = 0;
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack slot = inventory.getItem(i);
			if (slot.getItem() == item) count += slot.getCount();
		}
		return count;
	}

	private static int take(ServerPlayer player, GunSpec spec, AmmoKind kind, int want) {
		Item item = ModItems.ammo(spec.ammo, kind);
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
