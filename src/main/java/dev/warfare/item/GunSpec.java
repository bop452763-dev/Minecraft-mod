package dev.warfare.item;

/**
 * Stats of every gun. Delays are in ticks (20 ticks = 1 second), angles in degrees.
 * zoom is the FOV multiplier while aiming; scoped guns show a sniper scope.
 */
public enum GunSpec {
	//     id        ammo             mag  dmg  pellets delay auto   reload shell  hip   aim    recoil range zoom   scope  cycle family heavy
	GLOCK17("glock17", AmmoType.MM9, 17, 5f, 1, 3f, false, 30, false, 2.5f, 0.8f, 1.6f, 48, 0.85f, false, 0, "pistol", false),
	DEAGLE("deagle", AmmoType.AE50, 7, 11f, 1, 8f, false, 36, false, 3f, 1f, 4.5f, 56, 0.85f, false, 0, "deagle", true),
	UZI("uzi", AmmoType.MM9, 32, 3.5f, 1, 1.5f, true, 40, false, 4.5f, 2.2f, 0.9f, 40, 0.85f, false, 0, "uzi", false),
	MP5("mp5", AmmoType.MM9, 30, 4.5f, 1, 1.6f, true, 44, false, 3f, 1f, 0.8f, 56, 0.75f, false, 0, "smg", false),
	P90("p90", AmmoType.MM9, 50, 4f, 1, 1.4f, true, 52, false, 3.2f, 1.2f, 0.7f, 56, 0.75f, false, 0, "smg", false),
	AK74("ak74", AmmoType.MM762, 30, 7.5f, 1, 2f, true, 50, false, 3.5f, 0.9f, 1.7f, 90, 0.65f, false, 0, "ak", true),
	M4A1("m4a1", AmmoType.MM556, 30, 6.5f, 1, 1.7f, true, 46, false, 2.8f, 0.6f, 1.1f, 96, 0.6f, false, 0, "ar", true),
	AUG("aug", AmmoType.MM556, 30, 6.5f, 1, 1.8f, true, 50, false, 2.6f, 0.4f, 1f, 110, 0.4f, false, 0, "ar", true),
	SCAR("scar", AmmoType.NATO762, 20, 9f, 1, 2.2f, true, 52, false, 3.2f, 0.6f, 2f, 110, 0.55f, false, 0, "ar", true),
	M249("m249", AmmoType.MM556, 100, 6f, 1, 1.6f, true, 110, false, 5f, 2f, 1.2f, 96, 0.75f, false, 0, "lmg", true),
	M870("m870", AmmoType.GAUGE12, 6, 3.5f, 8, 18f, false, 12, true, 5f, 4f, 6f, 32, 0.85f, false, 12, "pump", true),
	AA12("aa12", AmmoType.GAUGE12, 20, 3f, 8, 5f, true, 60, false, 6f, 4.5f, 3f, 30, 0.85f, false, 0, "autoshotgun", true),
	SVD("svd", AmmoType.NATO762, 10, 16f, 1, 10f, false, 56, false, 6f, 0.15f, 4f, 160, 0.3f, true, 0, "ak", true),
	AWP("awp", AmmoType.LAPUA338, 5, 30f, 1, 30f, false, 64, false, 8f, 0.05f, 6f, 200, 0.18f, true, 22, "bolt", true),
	M82("m82", AmmoType.BMG50, 10, 38f, 1, 20f, false, 80, false, 9f, 0.1f, 9f, 220, 0.2f, true, 0, "heavy", true),
	RPG7("rpg7", AmmoType.ROCKET, 1, 0f, 1, 20f, false, 60, false, 3f, 0.8f, 6f, 160, 0.7f, false, 0, "rocket", true),
	M32("m32", AmmoType.MM40, 6, 0f, 1, 12f, false, 14, true, 4f, 2f, 3f, 80, 0.75f, false, 0, "launcher", false);

	public final String id;
	public final AmmoType ammo;
	public final int magazine;
	public final float damage;
	public final int pellets;
	public final float delay;
	public final boolean auto;
	public final int reload;
	public final boolean perShell;
	public final float hipSpread;
	public final float aimSpread;
	public final float recoil;
	public final int range;
	public final float zoom;
	public final boolean scoped;
	public final int cycle;
	/** Which set of magazine and bolt sounds the gun uses. */
	public final String family;
	/** Loud guns echo longer. */
	public final boolean heavy;

	GunSpec(String id, AmmoType ammo, int magazine, float damage, int pellets, float delay, boolean auto, int reload,
			boolean perShell, float hipSpread, float aimSpread, float recoil, int range, float zoom, boolean scoped,
			int cycle, String family, boolean heavy) {
		this.id = id;
		this.ammo = ammo;
		this.magazine = magazine;
		this.damage = damage;
		this.pellets = pellets;
		this.delay = delay;
		this.auto = auto;
		this.reload = reload;
		this.perShell = perShell;
		this.hipSpread = hipSpread;
		this.aimSpread = aimSpread;
		this.recoil = recoil;
		this.range = range;
		this.zoom = zoom;
		this.scoped = scoped;
		this.cycle = cycle;
		this.family = family;
		this.heavy = heavy;
	}
}
