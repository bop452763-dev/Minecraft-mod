package dev.warfare.item;

public enum GunClass {
	PISTOL, SMG, RIFLE, LMG, SHOTGUN, SNIPER, LAUNCHER;

	public static GunClass of(GunSpec gun) {
		return switch (gun) {
			case GLOCK17, DEAGLE -> PISTOL;
			case UZI, MP5, P90 -> SMG;
			case AK74, M4A1, AUG, SCAR -> RIFLE;
			case M249 -> LMG;
			case M870, AA12 -> SHOTGUN;
			case SVD, AWP, M82 -> SNIPER;
			case RPG7, M32 -> LAUNCHER;
		};
	}
}
