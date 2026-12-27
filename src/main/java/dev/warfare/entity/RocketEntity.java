package dev.warfare.entity;

import dev.warfare.combat.Smoke;
import dev.warfare.combat.SmokeProfile;
import dev.warfare.registry.ModParticles;
import dev.warfare.registry.ModEntities;
import dev.warfare.registry.ModItems;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** RPG rocket or 40 mm grenade: explodes on impact. */
public class RocketEntity extends Entity implements ItemSupplier {
	private Entity owner;
	private int time;

	public RocketEntity(EntityType<? extends RocketEntity> type, Level level) {
		super(type, level);
	}

	public static RocketEntity create(Level level, Entity owner, Vec3 pos, Vec3 velocity, boolean rocket) {
		RocketEntity entity = new RocketEntity(rocket ? ModEntities.ROCKET : ModEntities.SHELL_40MM, level);
		entity.setPos(pos);
		entity.setDeltaMovement(velocity);
		entity.owner = owner;
		return entity;
	}

	private boolean rocket() {
		return this.getType() == ModEntities.ROCKET;
	}

	@Override
	public ItemStack getItem() {
		return new ItemStack(this.rocket() ? ModItems.AMMO_ROCKET : ModItems.AMMO_40MM);
	}

	@Override
	public void tick() {
		super.tick();
		this.time++;
		Vec3 velocity = this.getDeltaMovement().add(0, this.rocket() ? -0.008 : -0.05, 0);
		Vec3 from = this.position();
		Vec3 to = from.add(velocity);
		if (this.level() instanceof ServerLevel level) {
			HitResult block = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
			Vec3 end = block.getType() == HitResult.Type.MISS ? to : block.getLocation();
			boolean hit = block.getType() != HitResult.Type.MISS;
			for (Entity entity : level.getEntities(this, new AABB(from, end).inflate(0.5),
					e -> e instanceof LivingEntity && e.isAlive() && (e != this.owner || this.time > 5))) {
				var point = entity.getBoundingBox().inflate(0.2).clip(from, end);
				if (point.isPresent()) {
					end = point.get();
					hit = true;
					break;
				}
			}
			if (hit) {
				level.explode(this.owner == null ? this : this.owner, end.x, end.y, end.z, this.rocket() ? 4f : 2.8f,
						this.rocket() ? Level.ExplosionInteraction.TNT : Level.ExplosionInteraction.NONE);
				Smoke.add(level, end.add(0, 1.7, 0), SmokeProfile.BLAST_TICKS, SmokeProfile.BLAST_RADIUS);
				this.discard();
				return;
			}
			if (this.time % 2 == 0)
				level.sendParticles(ModParticles.GUN_SMOKE, from.x, from.y, from.z, 1, 0.05, 0.05, 0.05, 0.01);
			if (this.rocket()) level.sendParticles(ParticleTypes.FLAME, from.x, from.y, from.z, 3, 0.03, 0.03, 0.03, 0.01);
			if (this.time > 120) this.discard();
		}
		this.setDeltaMovement(velocity);
		this.setPos(to);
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
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		output.putInt("time", this.time);
	}
}
