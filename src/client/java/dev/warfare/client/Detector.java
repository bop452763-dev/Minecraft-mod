package dev.warfare.client;

import dev.warfare.entity.DeviceEntity;
import dev.warfare.entity.TripwireEntity;
import dev.warfare.registry.ModItems;
import dev.warfare.registry.ModSounds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** The mine detector: it beeps faster the closer a device is, says where, and outlines the near ones. */
public final class Detector {
	public static final double RANGE = 16;
	/** Within this distance devices are outlined as well. */
	public static final double SIGHT = 10;
	private static final String[] DIRECTIONS = {"ahead", "ahead_right", "right", "back_right", "back", "back_left",
			"left", "ahead_left"};

	private static Entity nearest;
	private static int found;
	private static int wait;

	public static boolean held() {
		LocalPlayer player = Minecraft.getInstance().player;
		return player != null && (player.getMainHandItem().getItem() == ModItems.MINE_DETECTOR
				|| player.getOffhandItem().getItem() == ModItems.MINE_DETECTOR);
	}

	/** Whether the holder of a detector can see this device outlined. */
	public static boolean reveals(Entity entity) {
		LocalPlayer player = Minecraft.getInstance().player;
		return held() && player.distanceToSqr(entity.position()) <= SIGHT * SIGHT;
	}

	/** How many devices the last sweep found. */
	public static int found() {
		return found;
	}

	public static void tick(Minecraft client) {
		LocalPlayer player = client.player;
		nearest = null;
		found = 0;
		if (player == null || client.level == null || !held()) {
			wait = 0;
			return;
		}
		double best = RANGE * RANGE;
		for (Entity entity : client.level.getEntities((Entity) null, player.getBoundingBox().inflate(RANGE),
				e -> e instanceof DeviceEntity || e instanceof TripwireEntity)) {
			double distance = player.distanceToSqr(entity.position());
			if (distance > RANGE * RANGE) continue;
			found++;
			if (distance <= best) {
				best = distance;
				nearest = entity;
			}
		}
		if (nearest != null && --wait <= 0) {
			double distance = Math.sqrt(best);
			GunAudio.own(ModSounds.DETECTOR, 0.8f, (float) (1.5 - 0.6 * distance / RANGE));
			wait = Mth.clamp((int) (distance * 2.2), 3, 30);
		}
	}

	/** The reading, for the panel in the corner. */
	public static List<Component> lines() {
		List<Component> lines = new ArrayList<>();
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null || nearest == null) {
			lines.add(Component.translatable("hud.warfare.detector.clear").withStyle(ChatFormatting.GREEN));
			return lines;
		}
		Vec3 to = nearest.position().subtract(player.position());
		double yaw = Math.toDegrees(Math.atan2(to.z, to.x)) - 90;
		int sector = Math.floorMod((int) Math.round(Mth.wrapDegrees(yaw - player.getYRot()) / 45.0), 8);
		double distance = Math.sqrt(player.distanceToSqr(nearest.position()));
		ChatFormatting colour = distance < 4 ? ChatFormatting.RED : ChatFormatting.YELLOW;
		lines.add(Component.translatable("hud.warfare.detector.found", found).withStyle(colour));
		lines.add(Component.translatable("hud.warfare.detector.nearest", String.format("%.1f", distance),
				Component.translatable("hud.warfare.direction." + DIRECTIONS[sector])).withStyle(colour));
		int bars = Mth.clamp((int) Math.ceil((RANGE - distance) / RANGE * 12), 1, 12);
		lines.add(Component.literal("|".repeat(bars)).withStyle(colour)
				.append(Component.literal("|".repeat(12 - bars)).withStyle(ChatFormatting.DARK_GRAY)));
		return lines;
	}
}
