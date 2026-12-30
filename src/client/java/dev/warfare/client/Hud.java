package dev.warfare.client;

import dev.warfare.Warfare;
import dev.warfare.item.AmmoKind;
import dev.warfare.item.AmmoType;
import dev.warfare.item.AttachmentItem;
import dev.warfare.item.BlueprintItem;
import dev.warfare.item.GunItem;
import dev.warfare.item.GunSpec;
import dev.warfare.item.Loadout;
import dev.warfare.item.ManualItem;
import dev.warfare.item.MaterialItem;
import dev.warfare.item.OreItem;
import dev.warfare.item.TripwireItem;
import dev.warfare.registry.ModComponents;
import dev.warfare.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Hints in the lower right corner, ammo counter, scope and night vision overlays. */
public final class Hud {
	public static void init() {
		HudElementRegistry.addFirst(Warfare.id("overlay"), Hud::overlay);
		HudElementRegistry.addLast(Warfare.id("panel"), Hud::panel);
		// No crosshair while looking through the sights.
		HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, original -> (graphics, delta) -> {
			if (GunController.heldGun() == null || GunController.aim(1f) < 0.5f) original.extractRenderState(graphics, delta);
		});
	}

	private static void overlay(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft client = Minecraft.getInstance();
		LocalPlayer player = client.player;
		if (player == null || !client.options.getCameraType().isFirstPerson()) return;
		int width = graphics.guiWidth();
		int height = graphics.guiHeight();
		ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
		if (helmet.getItem() == ModItems.NVG_HELMET && helmet.getOrDefault(ModComponents.NVG_ON, false)) {
			graphics.fill(0, 0, width, height, 0x3020FF40);
			for (int y = 0; y < height; y += 4) graphics.fill(0, y, width, y + 1, 0x18003000);
			for (int i = 0; i < 12; i++) {
				graphics.outline(i * 3, i * 3, width - i * 6, height - i * 6, (0xB0 - i * 14) << 24);
			}
		}
		Loadout gun = GunController.held();
		if (gun != null && GunController.aim(delta.getGameTimeDeltaPartialTick(true)) > 0.85f) {
			if (gun.overlay == Loadout.Overlay.SNIPER) scope(graphics, width, height);
			else if (gun.overlay == Loadout.Overlay.ACOG) acog(graphics, width, height);
		}
	}

	private static void scope(GuiGraphicsExtractor graphics, int width, int height) {
		int cx = width / 2;
		int cy = height / 2;
		int radius = Math.min(width, height) / 2 - 6;
		for (int y = 0; y < height; y++) {
			int dy = y - cy;
			if (Math.abs(dy) >= radius) {
				graphics.fill(0, y, width, y + 1, 0xFF000000);
				continue;
			}
			int half = (int) Math.sqrt((double) radius * radius - (double) dy * dy);
			graphics.fill(0, y, cx - half, y + 1, 0xFF000000);
			graphics.fill(cx + half, y, width, y + 1, 0xFF000000);
			graphics.fill(cx - half, y, cx - half + 3, y + 1, 0x90000000);
			graphics.fill(cx + half - 3, y, cx + half, y + 1, 0x90000000);
		}
		graphics.fill(cx - radius, cy, cx - 6, cy + 1, 0xFF000000);
		graphics.fill(cx + 6, cy, cx + radius, cy + 1, 0xFF000000);
		graphics.fill(cx, cy + 6, cx + 1, cy + radius, 0xFF000000);
		graphics.fill(cx, cy - radius, cx + 1, cy - 6, 0xFF000000);
		for (int i = 1; i <= 4; i++) graphics.fill(cx - 4, cy + i * 12, cx + 5, cy + i * 12 + 1, 0xFF000000);
		graphics.fill(cx, cy, cx + 1, cy + 1, 0xFFFF2020);
	}

	/** A wider, clearer glass than the sniper scope, with a red chevron to aim with. */
	private static void acog(GuiGraphicsExtractor graphics, int width, int height) {
		int cx = width / 2;
		int cy = height / 2;
		int radius = Math.min(width, height) / 2 - 2;
		for (int y = 0; y < height; y++) {
			int dy = y - cy;
			if (Math.abs(dy) >= radius) {
				graphics.fill(0, y, width, y + 1, 0xD8000000);
				continue;
			}
			int half = (int) Math.sqrt((double) radius * radius - (double) dy * dy);
			graphics.fill(0, y, cx - half, y + 1, 0xD8000000);
			graphics.fill(cx + half, y, width, y + 1, 0xD8000000);
			graphics.fill(cx - half, y, cx - half + 4, y + 1, 0xC0000000);
			graphics.fill(cx + half - 4, y, cx + half, y + 1, 0xC0000000);
		}
		for (int i = 0; i < 6; i++) {
			graphics.fill(cx - i, cy + i, cx - i + 1, cy + i + 2, 0xFFFF2020);
			graphics.fill(cx + i, cy + i, cx + i + 1, cy + i + 2, 0xFFFF2020);
		}
		graphics.fill(cx, cy + 10, cx + 1, cy + radius / 2, 0xFF000000);
		for (int i = 1; i <= 3; i++) graphics.fill(cx - 6 + i, cy + 10 + i * 10, cx + 7 - i, cy + 11 + i * 10, 0xFF000000);
	}

	private static void panel(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft client = Minecraft.getInstance();
		LocalPlayer player = client.player;
		if (player == null || player.isSpectator() || client.gui.screen() != null) return;
		ItemStack stack = player.getMainHandItem();
		if (!isOurs(stack)) stack = player.getOffhandItem();
		if (!isOurs(stack)) return;

		Font font = client.font;
		List<Component> lines = new ArrayList<>();
		lines.add(stack.getItem().getName(stack).copy().withStyle(ChatFormatting.GOLD));
		lines.addAll(hints(client, stack));

		Loadout gun = stack.getItem() instanceof GunItem ? Loadout.of(stack) : null;
		if (gun != null) {
			int reserve = 0;
			var ammo = ModItems.ammo(gun.gun.ammo, gun.ammo);
			for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
				ItemStack slot = player.getInventory().getItem(i);
				if (slot.getItem() == ammo) reserve += slot.getCount();
			}
			String count = player.hasInfiniteMaterials() ? "∞" : String.valueOf(reserve);
			lines.add(Component.translatable("hud.warfare.ammo", GunItem.ammo(stack), gun.magazine, count)
					.withStyle(GunItem.ammo(stack) == 0 ? ChatFormatting.RED : ChatFormatting.WHITE));
		}

		if (Detector.held()) lines.addAll(Detector.lines());

		drawPanel(graphics, font, lines);

		int screenWidth = graphics.guiWidth();
		if (gun != null && GunItem.reloadLeft(stack) > 0) {
			float progress = Math.max(0f, 1f - (float) GunItem.reloadLeft(stack) / gun.reload);
			int cx = screenWidth / 2;
			int cy = graphics.guiHeight() / 2 + 16;
			graphics.fill(cx - 31, cy - 1, cx + 31, cy + 4, 0xA0000000);
			graphics.fill(cx - 30, cy, cx - 30 + (int) (60 * progress), cy + 3, 0xFFE0C040);
		}
	}

	/** A small box in the lower right corner; long lines wrap so it never covers the hotbar. */
	private static void drawPanel(GuiGraphicsExtractor graphics, Font font, List<Component> lines) {
		float scale = 0.75f;
		int screenWidth = (int) (graphics.guiWidth() / scale);
		int screenHeight = (int) (graphics.guiHeight() / scale);
		int room = (int) ((graphics.guiWidth() / 2 - 91 - 6) / scale) - 9;
		List<FormattedCharSequence> rows = new ArrayList<>();
		for (Component line : lines) rows.addAll(font.split(line, Math.max(100, room)));
		int width = 0;
		for (FormattedCharSequence row : rows) width = Math.max(width, font.width(row));

		var pose = graphics.pose();
		pose.pushMatrix();
		pose.scale(scale, scale);
		int bottom = screenHeight - 3;
		int left = screenWidth - width - 9;
		int top = bottom - rows.size() * 10 - 5;
		graphics.fill(left, top, screenWidth - 2, bottom, 0x90000000);
		graphics.fill(left, top, left + 2, bottom, 0xFF6B7F3A);
		for (int i = 0; i < rows.size(); i++) {
			graphics.text(font, rows.get(i), left + 5, top + 4 + i * 10, 0xFFFFFFFF, true);
		}
		pose.popMatrix();
	}

	private static boolean isOurs(ItemStack stack) {
		return !stack.isEmpty() && BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals(Warfare.MOD_ID);
	}

	private static Component key(net.minecraft.client.KeyMapping mapping) {
		return mapping.getTranslatedKeyMessage();
	}

	private static List<Component> hints(Minecraft client, ItemStack stack) {
		List<Component> lines = new ArrayList<>();
		var options = client.options;
		String name = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
		if (stack.getItem() instanceof GunItem gun) {
			lines.add(Component.translatable(gun.spec.auto ? "hint.warfare.gun.auto" : "hint.warfare.gun.semi", key(options.keyAttack)));
			lines.add(Component.translatable("hint.warfare.gun.aim", key(options.keyUse)));
			lines.add(Component.translatable("hint.warfare.gun.reload", key(GunController.reloadKey)));
			Loadout loadout = Loadout.of(stack);
			lines.add(Component.translatable("hint.warfare.gun.ammo",
					ModItems.ammo(gun.spec.ammo, loadout.ammo).getDefaultInstance().getHoverName()));
			if (gun.spec.ammo != AmmoType.ROCKET && gun.spec.ammo != AmmoType.MM40) {
				lines.add(Component.translatable("hint.warfare.gun.kind", key(GunController.ammoKey)));
			}
			lines.add(Component.translatable("hint.warfare.gun.modify", key(GunController.modifyKey)));
		} else if (stack.getItem() instanceof TripwireItem) {
			lines.add(Component.translatable("hint.warfare.tripwire.1", key(options.keyUse)));
			lines.add(Component.translatable("hint.warfare.tripwire.2", key(options.keyShift)));
			Vec3 anchor = stack.get(ModComponents.ANCHOR);
			if (anchor != null && client.hitResult != null && client.hitResult.getType() == HitResult.Type.BLOCK) {
				double length = anchor.distanceTo(client.hitResult.getLocation());
				lines.add(Component.translatable("hint.warfare.tripwire.length", String.format("%.1f", length),
						TripwireItem.stringsFor(length))
						.withStyle(length > TripwireItem.MAX_LENGTH ? ChatFormatting.RED : ChatFormatting.GREEN));
			}
		} else if (stack.getItem() instanceof BlueprintItem) {
			lines.add(Component.translatable("hint.warfare.blueprint.1"));
			lines.add(Component.translatable("hint.warfare.blueprint.2"));
		} else if (name.endsWith("_spawn_egg")) {
			lines.add(Component.translatable("hint.warfare.spawn_egg", key(options.keyUse)));
		} else if (name.startsWith("ammo_")) {
			lines.add(Component.translatable("hint.warfare.ammo"));
			for (AmmoKind kind : AmmoKind.values()) {
				if (kind != AmmoKind.STANDARD && name.endsWith(kind.suffix)) {
					lines.add(Component.translatable("hint.warfare.ammo_kind." + kind.id).withStyle(ChatFormatting.AQUA));
				}
			}
		} else if (stack.getItem() instanceof AttachmentItem item) {
			lines.add(Component.translatable("hint.warfare.attachment", key(GunController.modifyKey)));
			lines.addAll(AttachmentItem.effects(item.attachment));
		} else if (stack.getItem() instanceof ManualItem) {
			lines.add(Component.translatable("hint.warfare.manual", key(options.keyUse)));
		} else if (stack.getItem() instanceof MaterialItem material) {
			lines.add(Component.translatable(material.source));
		} else if (stack.getItem() instanceof OreItem ore) {
			lines.add(Component.translatable(ore.source));
		} else if (ModItems.isComponent(stack.getItem())) {
			lines.add(Component.translatable("hint.warfare.component"));
		} else {
			// Grenades and equipment have their own two lines.
			Object[] keys = {key(options.keyUse), key(options.keyShift), key(GunController.nightVisionKey),
					key(GunController.maskKey)};
			for (int i = 1; i <= 2; i++) lines.add(Component.translatable("hint.warfare." + name + "." + i, keys));
		}
		return lines;
	}
}
