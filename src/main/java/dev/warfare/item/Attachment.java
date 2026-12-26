package dev.warfare.item;

import static dev.warfare.item.GunClass.LAUNCHER;
import static dev.warfare.item.GunClass.LMG;
import static dev.warfare.item.GunClass.PISTOL;
import static dev.warfare.item.GunClass.RIFLE;
import static dev.warfare.item.GunClass.SHOTGUN;
import static dev.warfare.item.GunClass.SMG;
import static dev.warfare.item.GunClass.SNIPER;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;

/**
 * Every attachment. The numbers multiply the stats of the gun: recoil, spread from the hip and aimed, damage,
 * range, loudness, magazine size, reload time and how fast the gun comes up to the eye.
 */
public enum Attachment {
	//                                    recoil hip   aim   damage range loud  mag   reload aimSpeed zoom
	PISTOL_SUPPRESSOR(Slot.MUZZLE, "muzzles", 0.9f, 1f, 1f, 0.95f, 1f, 0.25f, 1f, 1f, 0.95f, 0f, PISTOL, SMG),
	RIFLE_SUPPRESSOR(Slot.MUZZLE, "muzzles", 0.88f, 1f, 0.95f, 0.95f, 1f, 0.3f, 1f, 1f, 0.9f, 0f, RIFLE, LMG),
	HEAVY_SUPPRESSOR(Slot.MUZZLE, "muzzles", 0.8f, 1f, 0.9f, 0.95f, 1f, 0.35f, 1f, 1f, 0.8f, 0f, SNIPER),
	SHOTGUN_SUPPRESSOR(Slot.MUZZLE, "muzzles", 0.85f, 1.05f, 1f, 0.9f, 0.9f, 0.3f, 1f, 1f, 0.85f, 0f, SHOTGUN),
	COMPENSATOR(Slot.MUZZLE, "muzzles", 0.75f, 0.95f, 1f, 1f, 1f, 1.1f, 1f, 1f, 1f, 0f, PISTOL, SMG),
	MUZZLE_BRAKE(Slot.MUZZLE, "muzzles", 0.68f, 1f, 1f, 1f, 1f, 1.25f, 1f, 1f, 1f, 0f, RIFLE, LMG, SNIPER, SHOTGUN),
	FLASH_HIDER(Slot.MUZZLE, "muzzles", 0.9f, 0.95f, 1f, 1f, 1f, 1f, 1f, 1f, 1f, 0f, SMG, RIFLE, LMG),
	BARREL_EXTENSION(Slot.MUZZLE, "muzzles", 1f, 1.05f, 0.75f, 1.08f, 1.3f, 1f, 1f, 1f, 0.9f, 0f, RIFLE, LMG, SNIPER),
	CHOKE(Slot.MUZZLE, "muzzles", 1f, 0.6f, 0.6f, 1f, 1.3f, 1f, 1f, 1f, 1f, 0f, SHOTGUN),

	RED_DOT(Slot.SIGHT, "sights", 1f, 1f, 0.85f, 1f, 1f, 1f, 1f, 1f, 1.1f, 0.75f, PISTOL, SMG, RIFLE, LMG, SHOTGUN, LAUNCHER),
	REFLEX_SIGHT(Slot.SIGHT, "sights", 1f, 0.95f, 0.9f, 1f, 1f, 1f, 1f, 1f, 1.25f, 0.85f, PISTOL, SMG, SHOTGUN, RIFLE),
	HOLO_SIGHT(Slot.SIGHT, "sights", 1f, 1f, 0.8f, 1f, 1f, 1f, 1f, 1f, 1.05f, 0.65f, SMG, RIFLE, LMG, SHOTGUN, LAUNCHER),
	ACOG_SCOPE(Slot.SIGHT, "sights", 1f, 1.05f, 0.65f, 1f, 1.1f, 1f, 1f, 1f, 0.8f, 0.35f, SMG, RIFLE, LMG, SNIPER),
	SNIPER_SCOPE(Slot.SIGHT, "sights", 1f, 1.1f, 0.5f, 1f, 1.2f, 1f, 1f, 1f, 0.6f, 0.14f, RIFLE, SNIPER),

	LIGHT_STOCK(Slot.STOCK, "stocks", 0.85f, 0.95f, 0.95f, 1f, 1f, 1f, 1f, 1f, 1.3f, 0f, SMG, RIFLE, SHOTGUN, LMG),
	HEAVY_STOCK(Slot.STOCK, "stocks", 0.62f, 1f, 0.85f, 1f, 1f, 1f, 1f, 1f, 0.75f, 0f, RIFLE, SHOTGUN, LMG),
	SNIPER_STOCK(Slot.STOCK, "stocks", 0.78f, 1f, 0.5f, 1f, 1f, 1f, 1f, 1f, 0.85f, 0f, SNIPER, RIFLE),
	PISTOL_STOCK(Slot.STOCK, "stocks", 0.68f, 0.85f, 0.8f, 1f, 1f, 1f, 1f, 1f, 0.85f, 0f, PISTOL),

	RED_LASER(Slot.LASER, "lasers", 1f, 0.65f, 1f, 1f, 1f, 1f, 1f, 1f, 1f, 0f, PISTOL, SMG, RIFLE, LMG, SHOTGUN, SNIPER),
	GREEN_LASER(Slot.LASER, "lasers", 1f, 0.52f, 1f, 1f, 1f, 1f, 1f, 1f, 1f, 0f, PISTOL, SMG, RIFLE, LMG, SHOTGUN, SNIPER),
	BLUE_LASER(Slot.LASER, "lasers", 1f, 0.7f, 1f, 1f, 1f, 1f, 1f, 1f, 1.3f, 0f, PISTOL, SMG, RIFLE, LMG, SHOTGUN, SNIPER),

	VERTICAL_GRIP(Slot.GRIP, "tactical", 0.78f, 1f, 1f, 1f, 1f, 1f, 1f, 1f, 0.95f, 0f, SMG, RIFLE, LMG, SHOTGUN),
	ANGLED_GRIP(Slot.GRIP, "tactical", 0.9f, 0.9f, 1f, 1f, 1f, 1f, 1f, 1f, 1.4f, 0f, SMG, RIFLE, SHOTGUN),
	/** Only works while crouching. */
	BIPOD(Slot.GRIP, "tactical", 0.4f, 0.55f, 0.55f, 1f, 1f, 1f, 1f, 1f, 0.8f, 0f, RIFLE, LMG, SNIPER),

	EXTENDED_MAGAZINE(Slot.MAGAZINE, "tactical", 1f, 1f, 1f, 1f, 1f, 1f, 1.5f, 1.1f, 0.95f, 0f, PISTOL, SMG, RIFLE, SNIPER, SHOTGUN),
	DRUM_MAGAZINE(Slot.MAGAZINE, "tactical", 0.95f, 1.1f, 1f, 1f, 1f, 1f, 2.5f, 1.4f, 0.8f, 0f, SMG, RIFLE, SHOTGUN),
	QUICK_MAGAZINE(Slot.MAGAZINE, "tactical", 1f, 1f, 1f, 1f, 1f, 1f, 1f, 0.68f, 1f, 0f, PISTOL, SMG, RIFLE, LMG, SNIPER);

	public final String id;
	public final Slot slot;
	/** Which blueprint teaches it. */
	public final String blueprint;
	public final float recoil;
	public final float hip;
	public final float aim;
	public final float damage;
	public final float range;
	public final float loudness;
	public final float magazine;
	public final float reload;
	public final float aimSpeed;
	/** FOV multiplier while aiming through it, 0 to keep that of the gun. */
	public final float zoom;
	private final Set<GunClass> classes;

	Attachment(Slot slot, String blueprint, float recoil, float hip, float aim, float damage, float range, float loudness,
			float magazine, float reload, float aimSpeed, float zoom, GunClass... classes) {
		this.id = this.name().toLowerCase(java.util.Locale.ROOT);
		this.slot = slot;
		this.blueprint = blueprint;
		this.recoil = recoil;
		this.hip = hip;
		this.aim = aim;
		this.damage = damage;
		this.range = range;
		this.loudness = loudness;
		this.magazine = magazine;
		this.reload = reload;
		this.aimSpeed = aimSpeed;
		this.zoom = zoom;
		this.classes = EnumSet.copyOf(Arrays.asList(classes));
	}

	public boolean suppressor() {
		return this.loudness < 0.5f;
	}

	public boolean hidesFlash() {
		return this.suppressor() || this == FLASH_HIDER;
	}

	public boolean fits(GunSpec gun) {
		if (!this.classes.contains(GunClass.of(gun))) return false;
		// The rocket launcher has nowhere to put anything but its sight.
		if (GunClass.of(gun) == LAUNCHER && gun == GunSpec.RPG7) return false;
		// Its magazine lies along the top; a drum or a longer one does not fit there.
		if (this.slot == Slot.MAGAZINE && gun == GunSpec.P90) return this == QUICK_MAGAZINE;
		if (this == DRUM_MAGAZINE && GunClass.of(gun) == SHOTGUN) return gun == GunSpec.AA12;
		if (this == QUICK_MAGAZINE && GunClass.of(gun) == SHOTGUN) return false;
		return true;
	}

	public static Attachment byId(String id) {
		for (Attachment attachment : values()) {
			if (attachment.id.equals(id)) return attachment;
		}
		return null;
	}
}
