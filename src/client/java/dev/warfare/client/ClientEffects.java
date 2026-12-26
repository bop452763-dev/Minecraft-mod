package dev.warfare.client;

import dev.warfare.item.AmmoKind;
import dev.warfare.item.Attachment;
import dev.warfare.item.GunItem;
import dev.warfare.item.GunSpec;
import dev.warfare.item.Loadout;
import dev.warfare.item.Slot;
import dev.warfare.net.Payloads;
import dev.warfare.registry.ModParticles;
import dev.warfare.registry.ModSounds;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Muzzle flash, tracers, bullet holes, chips of the material that was hit. */
public final class ClientEffects {
	public static void muzzle(Payloads.Muzzle payload) {
		Minecraft client = Minecraft.getInstance();
		ClientLevel level = client.level;
		if (level == null) return;
		Vec3 pos = payload.pos();
		// The own shot was already heard when the trigger was pulled.
		if (client.player == null || payload.shooter() != client.player.getId()) {
			GunSpec[] guns = GunSpec.values();
			GunAudio.shot(payload.shooter(), guns[Math.floorMod(payload.gun(), guns.length)], pos, false, payload.flags());
		}
		// The own flash follows the gun model in first person.
		if (client.player != null && payload.shooter() == client.player.getId() && client.options.getCameraType().isFirstPerson()) {
			Vec3 look = client.player.getViewVector(1f);
			boolean aiming = GunController.aim(1f) > 0.6f;
			pos = dev.warfare.combat.Ballistics.muzzle(client.player.getEyePosition(), look, aiming).add(look.scale(0.25));
		}
		if ((payload.flags() & Payloads.Muzzle.NO_FLASH) == 0) {
			level.addParticle(ModParticles.MUZZLE_FLASH, pos.x, pos.y, pos.z, 0, 0, 0);
		}
		level.addParticle(ModParticles.GUN_SMOKE, pos.x, pos.y, pos.z, 0, 0, 0);
	}

	/** The crack and whizz of somebody else's bullet passing close. */
	private static void flyby(Vec3 from, Vec3 to, double length) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || length < 6) return;
		Vec3 eye = client.player.getEyePosition();
		if (from.distanceTo(eye) < 4 || to.distanceTo(eye) < 0.8) return;
		Vec3 path = to.subtract(from);
		double along = Mth.clamp(eye.subtract(from).dot(path) / (length * length), 0, 1);
		Vec3 closest = from.add(path.scale(along));
		if (closest.distanceTo(eye) < 3) {
			GunAudio.at(closest, ModSounds.FLYBY, SoundSource.HOSTILE, 1f, 0.85f + client.level.getRandom().nextFloat() * 0.3f);
		}
	}

	public static void impact(Payloads.Impact payload) {
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null) return;
		RandomSource random = level.getRandom();
		Vec3 from = payload.from();
		Vec3 to = payload.to();
		Vec3 path = to.subtract(from);
		double length = path.length();
		boolean tracer = payload.ammo() == AmmoKind.TRACER.ordinal();
		if (length > 3) {
			Vec3 step = path.scale(1 / length);
			Vec3 start = from.add(step.scale(1.5));
			level.addParticle(tracer ? ModParticles.TRACER_RED : ModParticles.TRACER, start.x, start.y, start.z, step.x, step.y, step.z);
		}
		// A round slower than sound passes quietly.
		if (payload.ammo() != AmmoKind.SUBSONIC.ordinal()) flyby(from, to, length);
		Vec3 normal = payload.normal();
		if (normal.lengthSqr() < 0.01) return;

		if (payload.ammo() == AmmoKind.INCENDIARY.ordinal()) {
			for (int i = 0; i < 8; i++) {
				level.addParticle(ParticleTypes.FLAME, to.x, to.y, to.z, normal.x * 0.05 + random.nextGaussian() * 0.04,
						random.nextGaussian() * 0.04 + 0.02, normal.z * 0.05 + random.nextGaussian() * 0.04);
			}
		}
		// Blood is sent by the server, which knows what was hit.
		if (payload.flesh()) return;
		BlockState state = level.getBlockState(payload.block());
		if (state.isAir()) return;
		Vec3 out = to.add(normal.scale(0.06));
		// The hole lies on the surface; the velocity arguments carry the face direction.
		level.addParticle(ModParticles.BULLET_HOLE, to.x + normal.x * 0.006, to.y + normal.y * 0.006,
				to.z + normal.z * 0.006, normal.x, normal.y, normal.z);
		BlockParticleOption chips = new BlockParticleOption(ParticleTypes.BLOCK, state);
		for (int i = 0; i < 14; i++) {
			level.addParticle(chips, out.x, out.y, out.z, normal.x * 2.2 + random.nextGaussian() * 0.8,
					normal.y * 2.2 + random.nextGaussian() * 0.8 + 0.5, normal.z * 2.2 + random.nextGaussian() * 0.8);
		}
		SoundType sound = state.getSoundType();
		if (sound == SoundType.METAL || sound == SoundType.STONE || sound == SoundType.DEEPSLATE) {
			for (int i = 0; i < 4; i++) {
				level.addParticle(ParticleTypes.CRIT, out.x, out.y, out.z, normal.x * 0.4 + random.nextGaussian() * 0.25,
						normal.y * 0.4 + random.nextGaussian() * 0.25, normal.z * 0.4 + random.nextGaussian() * 0.25);
			}
		}
		level.addParticle(ModParticles.GUN_SMOKE, out.x, out.y, out.z, normal.x * 0.02, 0, normal.z * 0.02);
	}

	/** Puts the dot of every nearby laser sight where its owner is looking. */
	public static void lasers(Minecraft client) {
		ClientLevel level = client.level;
		if (level == null || client.player == null || client.isPaused()) return;
		for (Player player : level.players()) {
			if (player.isSpectator() || player.distanceToSqr(client.player) > 64 * 64
					|| !(player.getMainHandItem().getItem() instanceof GunItem)) continue;
			Attachment laser = Loadout.of(player.getMainHandItem()).get(Slot.LASER);
			if (laser == null) continue;
			Vec3 eye = player.getEyePosition();
			Vec3 end = eye.add(player.getViewVector(1f).scale(48));
			HitResult block = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
			Vec3 point = block.getType() == HitResult.Type.MISS ? end : block.getLocation();
			boolean onBody = false;
			for (Entity other : level.getEntities(player, new AABB(eye, point).inflate(1),
					e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator())) {
				Optional<Vec3> hit = other.getBoundingBox().clip(eye, point);
				if (hit.isPresent()) {
					point = hit.get();
					onBody = true;
				}
			}
			// Nothing to shine on within reach.
			if (!onBody && block.getType() == HitResult.Type.MISS) continue;
			// Pulled a little towards the eye, so it is not half buried in the surface.
			Vec3 back = eye.subtract(point);
			double distance = back.length();
			if (distance < 0.5) continue;
			Vec3 at = point.add(back.scale(0.03 / distance));
			level.addParticle(laser == Attachment.GREEN_LASER ? ModParticles.LASER_GREEN
					: laser == Attachment.BLUE_LASER ? ModParticles.LASER_BLUE : ModParticles.LASER_RED,
					at.x, at.y, at.z, 0.018 + distance * 0.0022, 0, 0);
		}
	}
}
