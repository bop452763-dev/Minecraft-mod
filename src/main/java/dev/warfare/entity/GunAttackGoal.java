package dev.warfare.entity;

import dev.warfare.combat.Ballistics;
import dev.warfare.item.GunSpec;
import dev.warfare.item.Loadout;
import dev.warfare.registry.ModSounds;
import java.util.EnumSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/** Move into range, keep the line of sight, fire in bursts and reload. */
public class GunAttackGoal extends Goal {
	private final SoldierEntity soldier;
	private int ammo = -1;
	private int cooldown;
	private int reload;
	private int burstLeft;
	private int seen;
	private int strafeTime;
	private float strafe;

	public GunAttackGoal(SoldierEntity soldier) {
		this.soldier = soldier;
		this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		LivingEntity target = this.soldier.getTarget();
		return target != null && target.isAlive();
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	@Override
	public void start() {
		this.soldier.setAggressive(true);
		this.seen = 0;
	}

	@Override
	public void stop() {
		this.soldier.setAggressive(false);
		this.soldier.getNavigation().stop();
	}

	@Override
	public void tick() {
		LivingEntity target = this.soldier.getTarget();
		if (target == null || !(this.soldier.level() instanceof ServerLevel level)) return;
		SoldierRole role = this.soldier.role();
		GunSpec gun = role.gun;
		if (this.ammo < 0) this.ammo = gun.magazine;

		boolean visible = this.soldier.getSensing().hasLineOfSight(target) && this.soldier.canSee(target);
		this.seen = visible ? this.seen + 1 : 0;
		double distance = this.soldier.distanceTo(target);
		this.soldier.getLookControl().setLookAt(target, 30f, 30f);
		if (!visible || distance > role.distance) {
			this.soldier.getNavigation().moveTo(target, 1.0);
		} else {
			this.soldier.getNavigation().stop();
			if (--this.strafeTime <= 0) {
				this.strafeTime = 20 + this.soldier.getRandom().nextInt(30);
				this.strafe = this.soldier.getRandom().nextBoolean() ? 0.4f : -0.4f;
			}
			if (role.distance < 40) this.soldier.getMoveControl().strafe(distance < role.distance * 0.4 ? -0.5f : 0f, this.strafe);
			this.soldier.setYRot(this.soldier.getYHeadRot());
		}

		if (this.reload > 0) {
			if (--this.reload == 0) {
				this.ammo = gun.magazine;
				this.play(level, ModSounds.mech(gun, "mag_in"));
			}
			return;
		}
		if (this.cooldown > 0) {
			this.cooldown--;
			return;
		}
		// A short reaction time before the first shot.
		if (this.seen < 15 || distance > gun.range) return;

		if (this.burstLeft <= 0) this.burstLeft = role.burst;
		Vec3 aim = target.position().add(0, target.getBbHeight() * 0.65, 0).subtract(this.soldier.getEyePosition());
		float spread = gun.aimSpread + (role.distance >= 40 ? 1.0f : 2.2f);
		Ballistics.fire(level, this.soldier, Loadout.of(gun), aim.normalize(), spread, 0.45f, false);
		this.ammo--;
		this.burstLeft--;
		this.cooldown = this.burstLeft > 0 ? Math.max(1, Math.round(gun.delay))
				: Math.max(role.pause, Math.round(gun.delay)) + this.soldier.getRandom().nextInt(10);
		if (this.ammo <= 0) {
			this.reload = gun.perShell ? gun.reload * gun.magazine : gun.reload;
			this.burstLeft = 0;
			this.play(level, ModSounds.mech(gun, "mag_out"));
		}
	}

	private void play(ServerLevel level, net.minecraft.sounds.SoundEvent sound) {
		level.playSound(null, this.soldier.getX(), this.soldier.getY(), this.soldier.getZ(), sound, SoundSource.HOSTILE, 1f, 1f);
	}
}
