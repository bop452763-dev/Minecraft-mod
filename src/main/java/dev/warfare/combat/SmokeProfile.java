package dev.warfare.combat;

/** Shared visual/AI envelope. No world or renderer dependency; all times are game ticks. */
public final class SmokeProfile {
	public static final int SCREEN_TICKS = 1200;
	public static final int BLAST_TICKS = 240;
	public static final double SCREEN_RADIUS = 7.5;
	public static final double BLAST_RADIUS = 5.5;
	public static final double HEIGHT_RATIO = 0.65;
	public static final int EMIT_INTERVAL = 8;
	public static final int PUFFS_PER_EMISSION = 3;
	public static final int PUFF_TICKS = 128;
	public static final int CLIENT_PARTICLE_BUDGET = 768;
	public static final int CLIENT_TRAIL_BUDGET = 256;
	public static final double VIEW_DISTANCE = 64;

	private SmokeProfile() {
	}

	public static double smooth(double t) {
		t = Math.clamp(t, 0, 1);
		return t * t * (3 - 2 * t);
	}

	public static double envelope(double age, int duration) {
		if (duration <= 0 || age < 0 || age >= duration) return 0;
		return smooth(age / Math.min(60.0, duration * 0.2))
				* smooth((duration - age) / (duration * 0.35));
	}

	public static double radius(double age, int duration, double maximum) {
		return maximum * envelope(age, duration);
	}

	/** Segment/ellipsoid intersection, including either endpoint being inside the cloud. */
	public static boolean intersects(double ax, double ay, double az, double bx, double by, double bz,
			double cx, double cy, double cz, double radius) {
		if (radius <= 0) return false;
		ay = (ay - cy) / HEIGHT_RATIO;
		by = (by - cy) / HEIGHT_RATIO;
		ax -= cx;
		bx -= cx;
		az -= cz;
		bz -= cz;
		double dx = bx - ax, dy = by - ay, dz = bz - az;
		double length = dx * dx + dy * dy + dz * dz;
		double t = length < 1e-12 ? 0 : Math.clamp(-(ax * dx + ay * dy + az * dz) / length, 0, 1);
		double x = ax + dx * t, y = ay + dy * t, z = az + dz * t;
		return x * x + y * y + z * z < radius * radius;
	}
}
