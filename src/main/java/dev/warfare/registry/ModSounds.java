package dev.warfare.registry;

import dev.warfare.Warfare;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

public final class ModSounds {
	public static final SoundEvent PISTOL = register("shot_pistol");
	public static final SoundEvent HEAVY_PISTOL = register("shot_heavy_pistol");
	public static final SoundEvent SMG = register("shot_smg");
	public static final SoundEvent RIFLE = register("shot_rifle");
	public static final SoundEvent HEAVY_RIFLE = register("shot_heavy_rifle");
	public static final SoundEvent SHOTGUN = register("shot_shotgun");
	public static final SoundEvent SNIPER = register("shot_sniper");
	public static final SoundEvent ANTI_MATERIEL = register("shot_anti_materiel");
	public static final SoundEvent LAUNCHER = register("shot_launcher");
	public static final SoundEvent MAG_OUT = register("mag_out");
	public static final SoundEvent MAG_IN = register("mag_in");
	public static final SoundEvent BOLT = register("bolt");
	public static final SoundEvent SHELL = register("shell");
	public static final SoundEvent DRY = register("dry");
	public static final SoundEvent PIN = register("pin");
	public static final SoundEvent HISS = register("hiss");
	public static final SoundEvent NVG = register("nvg");
	public static final SoundEvent RICOCHET = register("ricochet");

	private static SoundEvent register(String name) {
		Identifier id = Warfare.id(name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	public static SoundEvent shot(String kind) {
		return switch (kind) {
			case "pistol" -> PISTOL;
			case "heavy_pistol" -> HEAVY_PISTOL;
			case "smg" -> SMG;
			case "heavy_rifle" -> HEAVY_RIFLE;
			case "shotgun" -> SHOTGUN;
			case "sniper" -> SNIPER;
			case "anti_materiel" -> ANTI_MATERIEL;
			case "launcher" -> LAUNCHER;
			default -> RIFLE;
		};
	}

	public static void init() {
	}
}
