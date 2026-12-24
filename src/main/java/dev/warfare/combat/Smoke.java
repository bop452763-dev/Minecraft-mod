package dev.warfare.combat;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Active smoke screens. Soldiers cannot see through them. */
public final class Smoke {
	public static final double RADIUS = 4.5;

	private static final class Zone {
		Level level;
		Vec3 center;
		int left;
	}

	private static final List<Zone> ZONES = new ArrayList<>();

	public static void add(Level level, Vec3 center, int ticks) {
		Zone zone = new Zone();
		zone.level = level;
		zone.center = center;
		zone.left = ticks;
		ZONES.add(zone);
	}

	public static boolean blocks(Level level, Vec3 from, Vec3 to) {
		Vec3 line = to.subtract(from);
		double length = line.lengthSqr();
		for (Zone zone : ZONES) {
			if (zone.level != level) continue;
			double t = length < 1e-6 ? 0 : Math.clamp(zone.center.subtract(from).dot(line) / length, 0, 1);
			if (from.add(line.scale(t)).distanceToSqr(zone.center) < RADIUS * RADIUS) return true;
		}
		return false;
	}

	public static void tick() {
		ZONES.removeIf(zone -> --zone.left <= 0);
	}

	public static void clear() {
		ZONES.clear();
	}
}
