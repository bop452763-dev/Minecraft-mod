package dev.warfare.client;

import dev.warfare.item.GunItem;
import dev.warfare.item.GunSpec;
import dev.warfare.item.Loadout;
import dev.warfare.registry.ModComponents;
import dev.warfare.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/**
 * The first person animation. Clocks advance once a tick, and every frame the hands, magazine and bolt are
 * worked out from those clocks plus the fraction of the tick, so they move smoothly at any frame rate.
 * All offsets are in model pixels (see tools/gen_guns.py): +Y is up, +Z is towards the player.
 */
public final class GunAnim {
	/** Where every moving piece is in one frame. */
	public static final class Frame {
		public final float[] mag = new float[3];
		public final float[] bolt = new float[3];
		public final float[] pump = new float[3];
		public final float[] rhand = new float[3];
		public final float[] lhand = new float[3];
		public final float[] shell = new float[3];
		public float magTilt;
		public boolean magVisible = true;
		public boolean shellVisible;
		/** 0 to 1: how far the gun is turned for reloading. */
		public float reload;
		/** Small jolts of the whole gun, in degrees of pitch and roll and blocks of height. */
		public float pitch;
		public float roll;
		public float lift;
		public float kick;
		public float sprint;
		/** 0 to 1: how far the gun is turned aside to work on its attachments. */
		public float inspect;
		public float time;
	}

	private static GunSpec gun;
	private static int slot = -1;
	private static int ticks;

	/** Client ticks into the current reload (or the current shell), -1 when not reloading. */
	private static int reload = -1;
	private static int reloadLeft;
	private static boolean dry;
	private static int cycle = -1;
	private static int cycleLeft;
	private static float reloadPose;
	private static float reloadPoseOld;
	private static float sprint;
	private static float sprintOld;
	private static float inspect;
	private static float inspectOld;
	/** Length of the current reload in ticks; magazines and attachments change it. */
	private static int length = 1;
	private static final float[] SHOTS = new float[8];
	private static int nextShot;

	public static void tick(Minecraft client) {
		LocalPlayer player = client.player;
		if (client.isPaused()) return;
		ticks++;
		reloadPoseOld = reloadPose;
		sprintOld = sprint;
		inspectOld = inspect;
		inspect = Mth.clamp(inspect + (client.gui.screen() instanceof GunModScreen ? 0.12f : -0.16f), 0f, 1f);
		GunSpec held = GunController.heldGun();
		int selected = player == null ? -1 : player.getInventory().getSelectedSlot();
		if (held != gun || held != null && selected != slot) {
			gun = held;
			slot = selected;
			reload = cycle = -1;
			reloadPose = reloadPoseOld = 0;
			for (int i = 0; i < SHOTS.length; i++) SHOTS[i] = -1000;
			if (held != null) GunAudio.own(ModSounds.DRAW, 0.7f, 0.95f + player.getRandom().nextFloat() * 0.1f);
		}
		if (gun == null || player == null) return;
		ItemStack stack = player.getMainHandItem();

		int left = GunItem.reloadLeft(stack);
		length = Loadout.of(stack).reload;
		int before = reload;
		if (left > 0) {
			int server = length - left;
			if (reload < 0 || left > reloadLeft) {
				// A new reload, or the next shell.
				reload = server;
				before = server - 1;
				dry = GunItem.ammo(stack) == 0;
			} else {
				reload++;
				if (Math.abs(reload - server) > 3) reload = server;
			}
			reloadLeft = left;
		} else if (reload >= 0) {
			// The last ticks play out even though the server is already done.
			reload = reload >= length - 4 && reload < length ? reload + 1 : -1;
		}
		if (reload >= 0) reloadSounds(before, reload);

		int cycling = stack.getOrDefault(ModComponents.CYCLE, 0);
		int cycleBefore = cycle;
		if (cycling > 0) {
			if (cycle < 0 || cycling > cycleLeft) {
				cycle = gun.cycle - cycling;
				cycleBefore = cycle - 1;
			} else {
				cycle++;
				if (Math.abs(cycle - (gun.cycle - cycling)) > 3) cycle = gun.cycle - cycling;
			}
			cycleLeft = cycling;
			cycleSounds(cycleBefore, cycle);
		} else {
			cycle = -1;
		}

		boolean reloading = left > 0 && (gun.perShell || reload < length * 0.88f);
		reloadPose = Mth.clamp(reloadPose + (reloading ? 0.2f : -0.2f), 0f, 1f);
		sprint = Mth.clamp(sprint + (player.isSprinting() && left <= 0 ? 0.2f : -0.25f), 0f, 1f);
	}

	public static void shot() {
		SHOTS[nextShot] = ticks;
		nextShot = (nextShot + 1) % SHOTS.length;
	}

	private static boolean passed(int before, int after, float fraction, int length) {
		int at = Math.round(fraction * length);
		return before < at && after >= at;
	}

	private static void play(String action) {
		GunAudio.own(ModSounds.mech(gun, action), 0.9f, 0.96f + Minecraft.getInstance().player.getRandom().nextFloat() * 0.08f);
	}

	private static void reloadSounds(int before, int after) {
		if (gun.perShell) {
			if (passed(before, after, 0.52f, length)) play("shell");
			return;
		}
		if (gun == GunSpec.RPG7) {
			if (passed(before, after, 0.5f, length)) play("mag_in");
			if (passed(before, after, 0.8f, length)) play("bolt_back");
			return;
		}
		if (passed(before, after, 0.14f, length)) play("mag_out");
		if (passed(before, after, 0.56f, length)) play("mag_in");
		if (!dry) return;
		if (GunModelData.of(gun).pistol() && gun != GunSpec.UZI) {
			if (passed(before, after, 0.8f, length)) play("bolt_fwd");
		} else {
			if (passed(before, after, 0.77f, length)) play("bolt_back");
			if (passed(before, after, 0.85f, length)) play("bolt_fwd");
		}
	}

	private static void cycleSounds(int before, int after) {
		boolean pump = gun == GunSpec.M870;
		if (passed(before, after, pump ? 0.18f : 0.26f, gun.cycle)) play("bolt_back");
		if (passed(before, after, pump ? 0.5f : 0.54f, gun.cycle)) play("bolt_fwd");
		if (passed(before, after, 0.42f, gun.cycle)) GunAudio.casing(gun, 7, null);
	}

	// ------------------------------------------------------------------ one frame

	private static float smooth(float u) {
		u = Mth.clamp(u, 0f, 1f);
		return u * u * (3 - 2 * u);
	}

	/** How far p has come through the window a to b, eased at both ends. */
	private static float window(float p, float a, float b) {
		return smooth((p - a) / (b - a));
	}

	private static float linear(float p, float a, float b) {
		return Mth.clamp((p - a) / (b - a), 0f, 1f);
	}

	/** A single soft bump from 0 up to 1 and back between a and b. */
	private static float bump(float p, float a, float b) {
		return p <= a || p >= b ? 0 : Mth.sin((float) Math.PI * (p - a) / (b - a));
	}

	private static void set(float[] out, float x, float y, float z) {
		out[0] = x;
		out[1] = y;
		out[2] = z;
	}

	private static void mix(float[] out, float[] a, float[] b, float t) {
		for (int i = 0; i < 3; i++) out[i] = Mth.lerp(t, a[i], b[i]);
	}

	private static float[] minus(float[] a, float[] b, float x, float y, float z) {
		return new float[] {a[0] - b[0] + x, a[1] - b[1] + y, a[2] - b[2] + z};
	}

	private static float[] plus(float[] a, float x, float y, float z) {
		return new float[] {a[0] + x, a[1] + y, a[2] + z};
	}

	public static Frame frame(GunSpec spec, ItemStack stack, float partial) {
		Frame f = new Frame();
		GunModelData.Gun model = GunModelData.of(spec);
		f.time = ticks + partial;
		boolean live = spec == gun;
		int ammo = GunItem.ammo(stack);
		float p = live && reload >= 0 ? Mth.clamp((reload + partial) / length, 0f, 1f) : -1;
		float q = live && cycle >= 0 ? Mth.clamp((cycle + partial) / spec.cycle, 0f, 1f) : -1;
		f.reload = live ? smooth(Mth.lerp(partial, reloadPoseOld, reloadPose)) : 0;
		f.sprint = live ? smooth(Mth.lerp(partial, sprintOld, sprint)) : 0;
		f.inspect = live ? smooth(Mth.lerp(partial, inspectOld, inspect)) : 0;

		float sum = 0;
		float since = 1000;
		if (live) {
			for (float shot : SHOTS) {
				float x = f.time - shot;
				if (x < 0 || x > 20) continue;
				since = Math.min(since, x);
				float u = x / 1.2f;
				sum += u * (float) Math.exp(1 - u);
			}
		}
		// Rises within a tick and falls back softly; bursts add up but never run away.
		f.kick = 1.6f * (1 - (float) Math.exp(-sum * (0.45f + spec.recoil * 0.1f) / 1.6f));

		// The bolt or slide snapping back with each shot.
		boolean pistol = model.pistol() && spec != GunSpec.UZI;
		float move = model.cycleMove();
		if (spec.cycle == 0) {
			float blow = since < 0.35f ? since / 0.35f : Math.max(0, 1 - (since - 0.35f) / 0.9f);
			// An empty pistol keeps its slide back.
			if (pistol && ammo == 0 && p < 0) blow = since < 0.35f ? since / 0.35f : 1;
			f.bolt[2] = move * blow;
		}

		if (p >= 0) {
			if (spec.perShell) shells(f, model, p);
			else if (spec == GunSpec.RPG7) rocket(f, p);
			else magazine(f, spec, model, p, pistol);
		} else if (spec == GunSpec.RPG7 && ammo == 0) {
			f.magVisible = false;
		}

		if (q >= 0) {
			if (spec == GunSpec.M870) {
				float back = move * (window(q, 0.16f, 0.4f) - window(q, 0.48f, 0.74f));
				f.pump[2] += back;
				f.lhand[2] += back;
				f.pitch += 2.5f * bump(q, 0.14f, 0.8f);
			} else {
				// The right hand leaves the grip to work the bolt.
				float reach = window(q, 0.05f, 0.24f) - window(q, 0.74f, 0.95f);
				float back = move * (window(q, 0.26f, 0.44f) - window(q, 0.52f, 0.7f));
				float[] to = minus(model.bolt(), model.grip(), 0.6f, -0.4f, 0);
				set(f.rhand, to[0] * reach, to[1] * reach, to[2] * reach + back);
				f.bolt[2] = back;
				f.roll += 7f * reach;
			}
		}
		return f;
	}

	/** Detachable magazines: out, a new one in, and the bolt if the gun ran dry. */
	private static void magazine(Frame f, GunSpec spec, GunModelData.Gun model, float p, boolean pistol) {
		boolean top = spec == GunSpec.P90;
		float dir = top ? 1 : -1;
		float travel = model.pistol() ? 9 : 11;
		float out;
		if (p < 0.14f) out = 0;
		else if (p < 0.30f) out = travel * (float) Math.pow(linear(p, 0.14f, 0.30f), 2);
		else if (p < 0.44f) out = travel + 4 * bump(p, 0.30f, 0.44f);
		else if (p < 0.555f) out = travel - (travel - 1.6f) * (1 - (float) Math.pow(1 - linear(p, 0.44f, 0.555f), 2));
		else out = 1.6f * (1 - (float) Math.pow(linear(p, 0.555f, 0.59f), 2));
		// A pistol's magazine slides along its grip, which leans back (rake in tools/gun_detail.py).
		float lean = pistol ? 22.5f * Mth.DEG_TO_RAD : 0f;
		float down = dir * out * Mth.cos(lean);
		float rear = out * Mth.sin(lean);
		f.mag[1] = down;
		f.mag[2] = rear;
		f.magTilt = -14f * (p < 0.44f ? window(p, 0.14f, 0.30f) : 1 - window(p, 0.44f, 0.56f));
		f.magVisible = p <= 0.31f || p >= 0.44f;

		f.pitch += 2f * bump(p, 0.13f, 0.28f) + 3.5f * bump(p, 0.555f, 0.68f);
		f.lift += 0.025f * bump(p, 0.555f, 0.68f);

		float[] rest = new float[3];
		// A magazine on top is taken by its front end, so the arm does not cross the whole gun.
		float[] atMag = minus(model.mag(), model.support(), 0, top ? 1.5f : model.pistol() ? -1.2f : -1.8f, top ? -6 : 0);
		// The top of the slide or the charging handle.
		float[] atBolt = minus(model.bolt(), model.support(), 0, -0.3f, 0);
		atBolt[0] = Math.min(model.bolt()[0], 8) - 0.8f - model.support()[0];
		boolean rightWorksBolt = dry && spec.cycle > 0;

		if (p < 0.13f) {
			mix(f.lhand, rest, atMag, window(p, 0.01f, 0.13f));
		} else if (p < 0.60f) {
			set(f.lhand, atMag[0], atMag[1] + down, atMag[2] + rear);
		} else if (p < 0.68f) {
			// A tap from the palm to seat the magazine.
			set(f.lhand, atMag[0], atMag[1] + dir * 2.4f * bump(p, 0.60f, 0.68f), atMag[2]);
		} else if (!dry || rightWorksBolt) {
			mix(f.lhand, atMag, rest, window(p, 0.68f, 0.92f));
		} else if (p < 0.76f) {
			mix(f.lhand, atMag, atBolt, window(p, 0.68f, 0.76f));
		} else {
			float pull = pistol ? 1.2f * window(p, 0.76f, 0.80f) : model.cycleMove() * window(p, 0.765f, 0.82f);
			mix(f.lhand, plus(atBolt, 0, 0, pull), rest, window(p, pistol ? 0.82f : 0.86f, 0.99f));
		}

		if (!dry) return;
		if (pistol) {
			f.bolt[2] = model.cycleMove() * (1 - linear(p, 0.80f, 0.825f));
			f.pitch -= 3f * bump(p, 0.80f, 0.9f);
		} else {
			f.bolt[2] = model.cycleMove() * (window(p, 0.765f, 0.82f) - linear(p, 0.845f, 0.865f));
			f.pitch -= 3f * bump(p, 0.85f, 0.94f);
		}
		if (rightWorksBolt) {
			float reach = window(p, 0.64f, 0.75f) - window(p, 0.89f, 0.99f);
			float[] to = minus(model.bolt(), model.grip(), 0.6f, -0.4f, 0);
			set(f.rhand, to[0] * reach, to[1] * reach, to[2] * reach + f.bolt[2]);
			f.roll += 7f * reach;
		}
	}

	/** One round per reload step: fetched from below, pushed in, and the hand goes for the next. */
	private static void shells(Frame f, GunModelData.Gun model, float p) {
		float[] start = {-1.5f, -9, -4};
		float in = window(p, 0.05f, 0.55f);
		set(f.shell, start[0] * (1 - in), start[1] * (1 - in), start[2] * (1 - in) + 1.5f * window(p, 0.5f, 0.6f));
		f.shellVisible = f.reload > 0.5f && p < 0.58f;

		float[] atPort = minus(model.port(), model.support(), 0, -1.6f, 0);
		float away = window(p, 0.66f, 1f);
		float back = 1 - in;
		float[] hand = plus(atPort, start[0] * Math.max(back, away), start[1] * Math.max(back, away),
				start[2] * Math.max(back, away) + 1.5f * (window(p, 0.5f, 0.6f) - window(p, 0.66f, 0.8f)));
		hand[1] += 1.2f * bump(p, 0.54f, 0.68f);
		mix(f.lhand, new float[3], hand, f.reload);
		f.pitch += 2f * bump(p, 0.52f, 0.7f) * f.reload;
	}

	/** A new rocket is pushed in from the front. */
	private static void rocket(Frame f, float p) {
		float[] start = {0, -9, -6};
		float[] lined = {0, 0, -5};
		if (p < 0.45f) mix(f.mag, start, lined, window(p, 0.18f, 0.45f));
		else mix(f.mag, lined, new float[3], window(p, 0.45f, 0.62f));
		f.magVisible = p > 0.18f;
		GunModelData.Gun model = GunModelData.of(GunSpec.RPG7);
		// Held by the back of the warhead, the closest part to the shooter.
		float[] atRocket = minus(model.mag(), model.support(), 0, -1.5f, 4);
		float[] hand = plus(atRocket, f.mag[0], f.mag[1], f.mag[2]);
		if (p < 0.18f) mix(f.lhand, new float[3], plus(atRocket, start[0], start[1], start[2]), window(p, 0.02f, 0.18f));
		else mix(f.lhand, hand, new float[3], window(p, 0.68f, 0.95f));
		f.pitch += 4f * bump(p, 0.58f, 0.74f);
	}
}
