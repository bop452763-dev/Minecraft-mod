package dev.warfare.item;

import dev.warfare.registry.ModComponents;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.world.item.ItemStack;

/** The stats of one particular gun: its model with the attachments on it and the ammo loaded into it. */
public final class Loadout {
	/** What is seen when aiming: the gun itself or the inside of a scope. */
	public enum Overlay {
		NONE, SNIPER, ACOG
	}

	public final GunSpec gun;
	public final AmmoKind ammo;
	private final Map<Slot, Attachment> attachments;
	public float damage;
	public int pellets;
	public float recoil;
	public float hipSpread;
	public float aimSpread;
	public int range;
	public int magazine;
	public int reload;
	public float zoom;
	public float aimSpeed = 1f;
	/** 1 is an ordinary shot; suppressors and subsonic rounds lower it. */
	public float loudness = 1f;
	public boolean suppressed;
	public boolean flash = true;
	public Overlay overlay;

	private Loadout(GunSpec gun, AmmoKind ammo, Map<Slot, Attachment> attachments) {
		this.gun = gun;
		this.ammo = ammo;
		this.attachments = attachments;
		this.compute();
	}

	public static Loadout of(GunSpec gun) {
		return new Loadout(gun, AmmoKind.STANDARD, new EnumMap<>(Slot.class));
	}

	public static Loadout of(ItemStack stack) {
		GunSpec gun = ((GunItem) stack.getItem()).spec;
		Map<Slot, Attachment> attachments = new EnumMap<>(Slot.class);
		for (Slot slot : Slot.values()) {
			Attachment attachment = Attachment.byId(stack.getOrDefault(ModComponents.attachment(slot), ""));
			if (attachment != null && attachment.fits(gun)) attachments.put(slot, attachment);
		}
		AmmoKind ammo = AmmoKind.byId(stack.getOrDefault(ModComponents.AMMO_KIND, ""));
		return new Loadout(gun, ammo.fits(gun.ammo) ? ammo : AmmoKind.STANDARD, attachments);
	}

	public Attachment get(Slot slot) {
		return this.attachments.get(slot);
	}

	public boolean has(Attachment attachment) {
		return this.attachments.get(attachment.slot) == attachment;
	}

	private void compute() {
		GunSpec g = this.gun;
		this.damage = g.damage;
		this.pellets = g.pellets;
		this.recoil = g.recoil;
		this.hipSpread = g.hipSpread;
		this.aimSpread = g.aimSpread;
		float reach = g.range;
		float size = g.magazine;
		float time = g.reload;
		this.zoom = g.zoom;
		this.overlay = g.scoped ? Overlay.SNIPER : Overlay.NONE;
		for (Attachment a : this.attachments.values()) {
			// The bipod needs to be rested on something; see crouched().
			if (a != Attachment.BIPOD) {
				this.recoil *= a.recoil;
				this.hipSpread *= a.hip;
				this.aimSpread *= a.aim;
			}
			this.damage *= a.damage;
			reach *= a.range;
			this.loudness *= a.loudness;
			size *= a.magazine;
			time *= a.reload;
			this.aimSpeed *= a.aimSpeed;
			if (a.suppressor()) this.suppressed = true;
			if (a.hidesFlash()) this.flash = false;
			if (a.slot == Slot.SIGHT) {
				this.zoom = a.zoom;
				this.overlay = a == Attachment.SNIPER_SCOPE ? Overlay.SNIPER : a == Attachment.ACOG_SCOPE ? Overlay.ACOG
						: Overlay.NONE;
			}
		}
		switch (this.ammo) {
			case HOLLOW -> this.recoil *= 0.95f;
			case SUBSONIC -> {
				this.damage *= 0.85f;
				this.recoil *= 0.75f;
				this.loudness *= 0.5f;
				reach *= 0.7f;
			}
			case INCENDIARY -> this.damage *= 0.85f;
			case SLUG -> {
				this.damage *= this.pellets * 0.7f;
				this.pellets = 1;
				this.hipSpread *= 0.45f;
				this.aimSpread *= 0.2f;
				reach *= 2.2f;
			}
			case PIERCING -> {
				this.damage *= 0.9f;
				if (g.pellets > 1) reach *= 1.3f;
			}
			default -> {
			}
		}
		this.range = Math.round(reach);
		this.magazine = Math.round(size);
		this.reload = Math.max(4, Math.round(time));
	}
}
