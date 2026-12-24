package dev.warfare.item;

public enum AmmoType {
	MM9("ammo_9mm", 64), AE50("ammo_50ae", 64), MM556("ammo_556", 64), MM762("ammo_762x39", 64),
	NATO762("ammo_762x51", 64), GAUGE12("ammo_12g", 64), LAPUA338("ammo_338", 32), BMG50("ammo_50bmg", 32),
	ROCKET("ammo_rocket", 8), MM40("ammo_40mm", 16);

	public final String id;
	public final int stack;

	AmmoType(String id, int stack) {
		this.id = id;
		this.stack = stack;
	}
}
