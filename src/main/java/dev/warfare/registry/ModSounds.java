package dev.warfare.registry;

import dev.warfare.Warfare;
import dev.warfare.item.GunSpec;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** Every sound event of the mod; tools/gen_assets.py writes the matching sounds.json. */
public final class ModSounds {
	private static final Map<String, SoundEvent> ALL = new HashMap<>();

	public static final SoundEvent PIN = register("pin");
	public static final SoundEvent MINE_ARM = register("mine_arm");
	public static final SoundEvent MINE_TRIGGER = register("mine_trigger");
	public static final SoundEvent DETECTOR = register("detector");
	public static final SoundEvent C4_BEEP = register("c4_beep");
	public static final SoundEvent DEFUSE_STEP = register("defuse_step");
	public static final SoundEvent DEFUSE_OK = register("defuse_ok");
	public static final SoundEvent DEFUSE_FAIL = register("defuse_fail");
	public static final SoundEvent MASK_ON = register("mask_on");
	public static final SoundEvent FLARE = register("flare");
	public static final SoundEvent HISS = register("hiss");
	public static final SoundEvent NVG = register("nvg");
	public static final SoundEvent RICOCHET = register("ricochet");
	public static final SoundEvent CASING = register("casing");
	public static final SoundEvent HULL = register("hull");
	public static final SoundEvent FLYBY = register("flyby");
	public static final SoundEvent DRAW = register("draw");
	public static final SoundEvent EXPLOSION = register("explosion");
	public static final SoundEvent EXPLOSION_FAR = register("explosion_far");
	public static final SoundEvent TAIL_OUT_LIGHT = register("tail.out_light");
	public static final SoundEvent TAIL_OUT_HEAVY = register("tail.out_heavy");
	public static final SoundEvent TAIL_IN_LIGHT = register("tail.in_light");
	public static final SoundEvent TAIL_IN_HEAVY = register("tail.in_heavy");

	static {
		for (GunSpec gun : GunSpec.values()) {
			register("gun." + gun.id + ".shot");
			register("gun." + gun.id + ".far");
			register("gun." + gun.id + ".suppressed");
			for (String action : new String[] {"mag_out", "mag_in", "bolt_back", "bolt_fwd", "dry"}) {
				if (!ALL.containsKey("mech." + gun.family + "." + action)) register("mech." + gun.family + "." + action);
			}
			if (gun.perShell) register("mech." + gun.family + ".shell");
		}
	}

	private static SoundEvent register(String name) {
		Identifier id = Warfare.id(name);
		SoundEvent sound = Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
		ALL.put(name, sound);
		return sound;
	}

	/** The report of a gun, close by or from a distance. */
	public static SoundEvent shot(GunSpec gun, boolean far) {
		return ALL.get("gun." + gun.id + (far ? ".far" : ".shot"));
	}

	public static SoundEvent suppressed(GunSpec gun) {
		return ALL.get("gun." + gun.id + ".suppressed");
	}

	/** A part of the gun moving: mag_out, mag_in, bolt_back, bolt_fwd, dry or shell. */
	public static SoundEvent mech(GunSpec gun, String action) {
		return ALL.get("mech." + gun.family + "." + action);
	}

	public static void init() {
	}
}
