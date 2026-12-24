package dev.warfare.entity;

import dev.warfare.item.GunSpec;

public enum SoldierRole {
	ALLY_RIFLEMAN("ally_rifleman", true, GunSpec.M4A1, 24, 3, 30, 26),
	ALLY_ASSAULT("ally_assault", true, GunSpec.MP5, 24, 5, 20, 16),
	ALLY_GUNNER("ally_gunner", true, GunSpec.M249, 32, 9, 40, 28),
	ALLY_SNIPER("ally_sniper", true, GunSpec.AWP, 20, 1, 60, 48),
	ENEMY_RIFLEMAN("enemy_rifleman", false, GunSpec.AK74, 24, 3, 30, 26),
	ENEMY_ASSAULT("enemy_assault", false, GunSpec.M870, 26, 1, 30, 9),
	ENEMY_GUNNER("enemy_gunner", false, GunSpec.M249, 32, 8, 45, 28),
	ENEMY_SNIPER("enemy_sniper", false, GunSpec.SVD, 20, 1, 55, 48);

	public final String id;
	public final boolean ally;
	public final GunSpec gun;
	public final int health;
	/** Shots per burst. */
	public final int burst;
	/** Ticks between bursts. */
	public final int pause;
	/** Distance the soldier likes to fight from. */
	public final int distance;

	SoldierRole(String id, boolean ally, GunSpec gun, int health, int burst, int pause, int distance) {
		this.id = id;
		this.ally = ally;
		this.gun = gun;
		this.health = health;
		this.burst = burst;
		this.pause = pause;
		this.distance = distance;
	}
}
