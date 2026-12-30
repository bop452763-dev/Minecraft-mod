package dev.warfare.entity;

import dev.warfare.combat.Blast;
import dev.warfare.combat.Combat;
import dev.warfare.combat.GasProfile;
import dev.warfare.combat.Smoke;
import dev.warfare.combat.SmokeProfile;
import dev.warfare.registry.ModEntities;
import dev.warfare.registry.ModItems;
import dev.warfare.registry.ModSounds;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** Thrown frag grenade, smoke or gas grenade, or molotov cocktail. */
public class GrenadeEntity extends Entity implements ItemSupplier {
	public enum Kind {
		FRAG, SMOKE, MOLOTOV, GAS
	}

	private static final int SMOKE_TICKS = SmokeProfile.SCREEN_TICKS;
	private UUID owner;
	private int time;

	public GrenadeEntity(EntityType<? extends GrenadeEntity> type, Level level) {
		super(type, level);
	}

	public static GrenadeEntity create(Level level, Kind kind, Entity owner, Vec3 pos, Vec3 velocity) {
		EntityType<GrenadeEntity> type = switch (kind) {
			case FRAG -> ModEntities.FRAG;
			case SMOKE -> ModEntities.SMOKE;
			case MOLOTOV -> ModEntities.MOLOTOV;
			case GAS -> ModEntities.GAS;
		};
		GrenadeEntity grenade = new GrenadeEntity(type, level);
		grenade.setPos(pos);
		grenade.setDeltaMovement(velocity);
		grenade.owner = owner == null ? null : owner.getUUID();
		return grenade;
	}

	public Kind kind() {
		if (this.getType() == ModEntities.SMOKE) return Kind.SMOKE;
		if (this.getType() == ModEntities.GAS) return Kind.GAS;
		return this.getType() == ModEntities.MOLOTOV ? Kind.MOLOTOV : Kind.FRAG;
	}

	@Override
	public ItemStack getItem() {
		return new ItemStack(switch (this.kind()) {
			case FRAG -> ModItems.FRAG_GRENADE;
			case SMOKE -> ModItems.SMOKE_GRENADE;
			case MOLOTOV -> ModItems.MOLOTOV;
			case GAS -> ModItems.GAS_GRENADE;
		});
	}

	@Override
	public void tick() {
		super.tick();
		this.time++;
		Vec3 velocity = this.getDeltaMovement().add(0, -0.045, 0).scale(0.99);
		Vec3 before = this.position();
		this.setDeltaMovement(velocity);
		this.move(MoverType.SELF, velocity);
		Vec3 moved = this.position().subtract(before);
		boolean hit = this.horizontalCollision || this.verticalCollision;
		if (hit) {
			// Bounce: the blocked axes turn around and lose most of their speed.
			double x = Math.abs(moved.x - velocity.x) > 1e-4 ? -velocity.x * 0.35 : velocity.x * 0.7;
			double y = Math.abs(moved.y - velocity.y) > 1e-4 ? -velocity.y * 0.35 : velocity.y;
			double z = Math.abs(moved.z - velocity.z) > 1e-4 ? -velocity.z * 0.35 : velocity.z * 0.7;
			this.setDeltaMovement(Math.abs(x) < 0.02 ? 0 : x, Math.abs(y) < 0.08 ? 0 : y, Math.abs(z) < 0.02 ? 0 : z);
		}
		if (!(this.level() instanceof ServerLevel level)) return;

		switch (this.kind()) {
			case FRAG -> {
				if (this.time >= 70) {
					Entity attacker = this.owner == null ? null : level.getEntity(this.owner);
					Blast.explode(level, this.position(), attacker, 30f, 7.0);
					this.discard();
				}
			}
			case SMOKE -> this.smoke(level);
			case GAS -> {
				if (this.time < 30) return;
				Smoke.addGas(level, this.position().add(0, 1.2, 0), GasProfile.TICKS, GasProfile.RADIUS);
				level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.HISS, SoundSource.BLOCKS, 2f, 0.8f);
				this.discard();
			}
			case MOLOTOV -> {
				boolean touched = !level.getEntities(this, this.getBoundingBox().inflate(0.2),
						e -> e instanceof LivingEntity && !e.getUUID().equals(this.owner)).isEmpty();
				if (hit || touched || this.isInWater() || this.time > 200) {
					if (!this.isInWater()) this.burst(level);
					this.discard();
				} else {
					level.sendParticles(ParticleTypes.FLAME, this.getX(), this.getY() + 0.3, this.getZ(), 1, 0, 0, 0, 0.01);
				}
			}
		}
	}

	private void smoke(ServerLevel level) {
		if (this.time < 30) return;
		if (this.time == 30) {
			Smoke.add(level, this.position().add(0, 1.7, 0), SMOKE_TICKS);
			level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.HISS, SoundSource.BLOCKS, 2f, 1f);
		}
		// The cloud owns emission; the item cannot drift away from the sight-blocking zone.
		this.discard();
	}

	private void burst(ServerLevel level) {
		level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 2f, 0.9f);
		level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 2f, 0.8f);
		level.sendParticles(ParticleTypes.FLAME, this.getX(), this.getY() + 0.3, this.getZ(), 80, 1.4, 0.4, 1.4, 0.05);
		level.sendParticles(ParticleTypes.LAVA, this.getX(), this.getY() + 0.3, this.getZ(), 15, 1.0, 0.2, 1.0, 0.1);
		BlockPos center = this.blockPosition();
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-3, -2, -3), center.offset(3, 2, 3))) {
			double dx = pos.getX() - center.getX();
			double dz = pos.getZ() - center.getZ();
			if (dx * dx + dz * dz > 8 || level.getRandom().nextFloat() < 0.2f) continue;
			if (level.getBlockState(pos).isAir() && BaseFireBlock.canBePlacedAt(level, pos, this.getDirection())) {
				level.setBlockAndUpdate(pos, BaseFireBlock.getState(level, pos));
			}
		}
		Entity attacker = this.owner == null ? null : level.getEntity(this.owner);
		for (Entity entity : level.getEntities(this, this.getBoundingBox().inflate(3, 2, 3), e -> e instanceof LivingEntity)) {
			entity.igniteForSeconds(8);
			entity.hurtServer(level, Combat.source(level, Combat.SHRAPNEL, attacker), 4f);
		}
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		this.time = input.getIntOr("time", 0);
		this.owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		output.putInt("time", this.time);
		if (this.owner != null) output.store("owner", UUIDUtil.CODEC, this.owner);
	}
}
