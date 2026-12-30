package dev.warfare.combat;

/** How a cloud of poison gas grows and thins out; shared by the harm it does and the way it is drawn. */
public final class GasProfile {
	public static final int TICKS = 700;
	public static final double RADIUS = 8.5;
	/** The gas takes this long to creep out to its full size. */
	public static final int SPREAD_TICKS = 200;
	/** Height of the cloud compared with its width, the same as for smoke. */
	public static final double HEIGHT_RATIO = SmokeProfile.HEIGHT_RATIO;

	private GasProfile() {
	}

	/** Thickness from 0 to 1: it appears quickly and thins out over the last quarter. */
	public static double density(double age, int duration) {
		if (duration <= 0 || age < 0 || age >= duration) return 0;
		return SmokeProfile.smooth(age / 30.0) * SmokeProfile.smooth((duration - age) / (duration * 0.25));
	}

	public static double radius(double age, int duration, double maximum) {
		if (duration <= 0 || age < 0 || age >= duration) return 0;
		double spread = 0.25 + 0.75 * SmokeProfile.smooth(age / SPREAD_TICKS);
		return maximum * spread * SmokeProfile.smooth(age / 20.0) * SmokeProfile.smooth((duration - age) / (duration * 0.15));
	}
}
