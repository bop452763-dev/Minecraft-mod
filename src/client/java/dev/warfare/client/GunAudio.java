package dev.warfare.client;

import dev.warfare.item.GunSpec;
import dev.warfare.net.Payloads;
import dev.warfare.registry.ModSounds;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Gunfire as heard: close shots crack, distant ones boom and arrive late, rooms and open ground answer
 * differently, and brass lands a moment after the shot.
 */
public final class GunAudio {
	private record Later(int at, Runnable sound) {
	}

	private static final List<Later> QUEUE = new ArrayList<>();
	/** When each shooter last got an echo: automatic fire shares one instead of stacking dozens. */
	private static final Map<Integer, Integer> LAST_TAIL = new HashMap<>();
	private static int now;

	public static void tick() {
		now++;
		for (int i = 0; i < QUEUE.size(); i++) {
			if (QUEUE.get(i).at <= now) QUEUE.remove(i--).sound.run();
		}
		if (now % 1200 == 0) LAST_TAIL.clear();
	}

	public static void clear() {
		QUEUE.clear();
		LAST_TAIL.clear();
	}

	/** A shot fired at pos; own means the local player pulled the trigger. Flags are those of the muzzle payload. */
	public static void shot(int shooter, GunSpec gun, Vec3 pos, boolean own, int flags) {
		Minecraft client = Minecraft.getInstance();
		LocalPlayer player = client.player;
		ClientLevel level = client.level;
		if (player == null || level == null) return;
		RandomSource random = level.getRandom();
		float pitch = 0.97f + random.nextFloat() * 0.06f;
		double distance = own ? 0 : player.getEyePosition().distanceTo(pos);
		// Sound needs about a tick for every 17 blocks.
		int delay = (int) (distance / 17);
		SoundSource source = own ? SoundSource.PLAYERS : SoundSource.HOSTILE;

		boolean suppressed = (flags & Payloads.Muzzle.SUPPRESSED) != 0;
		boolean launcher = gun == GunSpec.RPG7 || gun == GunSpec.M32;
		if (suppressed) {
			// A muffled cough and the clatter of the action: no boom far away and no echo.
			if (own) own(ModSounds.suppressed(gun), 0.8f, pitch);
			else later(delay, () -> at(pos, ModSounds.suppressed(gun), source, 0.9f, pitch));
		} else if (own) {
			own(ModSounds.shot(gun, false), 1f, pitch);
		} else {
			later(delay, () -> {
				if (distance < 56) at(pos, ModSounds.shot(gun, false), source, 1f, pitch);
				// The boom of the far recording fades in as the crack dies away.
				if (distance > 22) at(pos, ModSounds.shot(gun, true), source, (float) Mth.clamp((distance - 22) / 30, 0.15, 1), pitch);
			});
		}

		if (!suppressed && (flags & Payloads.Muzzle.SUBSONIC) == 0 && distance < 80 && now - LAST_TAIL.getOrDefault(shooter, -100) >= 5) {
			LAST_TAIL.put(shooter, now);
			boolean indoor = covered(level, player, own ? player.getEyePosition() : pos);
			SoundEvent tail = indoor ? gun.heavy ? ModSounds.TAIL_IN_HEAVY : ModSounds.TAIL_IN_LIGHT
					: gun.heavy ? ModSounds.TAIL_OUT_HEAVY : ModSounds.TAIL_OUT_LIGHT;
			float volume = indoor ? 0.75f : 0.55f;
			later(delay + 1, () -> {
				if (own) own(tail, volume, pitch);
				else at(pos, tail, source, volume, pitch);
			});
		}

		// Pump and bolt guns throw their case when they are cycled; launchers have none.
		if (!launcher && gun.cycle == 0 && distance < 12) {
			casing(gun, 8 + random.nextInt(4), own ? null : pos);
		}
	}

	/** A spent case hitting the ground after a few ticks; pos null is the local player's feet. */
	public static void casing(GunSpec gun, int delay, Vec3 pos) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || client.level == null) return;
		Vec3 ground = (pos == null ? client.player.position() : pos.subtract(0, 1.4, 0));
		SoundEvent sound = gun == GunSpec.M870 || gun == GunSpec.AA12 ? ModSounds.HULL : ModSounds.CASING;
		float pitch = 0.9f + client.level.getRandom().nextFloat() * 0.2f;
		later(delay, () -> at(ground, sound, SoundSource.PLAYERS, 0.6f, pitch));
	}

	/** A sound that stays with the local player. */
	public static void own(SoundEvent sound, float volume, float pitch) {
		Minecraft client = Minecraft.getInstance();
		if (client.player != null && client.level != null) {
			client.level.playLocalSound(client.player, sound, SoundSource.PLAYERS, volume, pitch);
		}
	}

	public static void at(Vec3 pos, SoundEvent sound, SoundSource source, float volume, float pitch) {
		ClientLevel level = Minecraft.getInstance().level;
		if (level != null) level.playLocalSound(pos.x, pos.y, pos.z, sound, source, volume, pitch, false);
	}

	private static void later(int ticks, Runnable sound) {
		if (ticks <= 0) sound.run();
		else QUEUE.add(new Later(now + ticks, sound));
	}

	/** A ceiling overhead and walls around mean the shot rings like in a room. */
	private static boolean covered(ClientLevel level, LocalPlayer viewer, Vec3 pos) {
		if (!hits(level, viewer, pos, pos.add(0, 12, 0))) return false;
		int walls = 0;
		for (Vec3 side : new Vec3[] {new Vec3(10, 0, 0), new Vec3(-10, 0, 0), new Vec3(0, 0, 10), new Vec3(0, 0, -10)}) {
			if (hits(level, viewer, pos, pos.add(side))) walls++;
		}
		return walls >= 2;
	}

	private static boolean hits(ClientLevel level, LocalPlayer viewer, Vec3 from, Vec3 to) {
		return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, viewer))
				.getType() != HitResult.Type.MISS;
	}
}
