package dev.warfare.entity;

import dev.warfare.combat.Smoke;
import dev.warfare.item.AmmoKind;
import dev.warfare.item.Attachment;
import dev.warfare.registry.ModEntities;
import dev.warfare.registry.ModItems;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** A person in military uniform. The entity type decides the side and the weapon. */
public class SoldierEntity extends PathfinderMob {
	private static final float BLUEPRINT_CHANCE = 0.15f;
	private boolean equipped;

	public SoldierEntity(EntityType<? extends SoldierEntity> type, Level level) {
		super(type, level);
		this.xpReward = 8;
	}

	public SoldierRole role() {
		return ModEntities.role(this.getType());
	}

	public boolean isAlly() {
		return this.role().ally;
	}

	public static AttributeSupplier.Builder createAttributes(SoldierRole role) {
		return PathfinderMob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, role.health)
				.add(Attributes.MOVEMENT_SPEED, 0.3)
				.add(Attributes.FOLLOW_RANGE, role.distance >= 40 ? 64 : 40);
	}

	@Override
	protected void registerGoals() {
		boolean ally = this.isAlly();
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(2, new GunAttackGoal(this));
		this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7));
		this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8f));
		this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
		this.targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
		this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, SoldierEntity.class, 10, true, false,
				(target, level) -> target instanceof SoldierEntity other && other.isAlly() != ally && this.canSee(other)));
		if (ally) {
			this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Monster.class, 10, true, false,
					(target, level) -> !(target instanceof Creeper) && this.canSee(target)));
		} else {
			this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false,
					(target, level) -> this.canSee(target)));
		}
	}

	/** Smoke hides a target, and so does a ghillie cloak on someone who is sneaking. */
	public boolean canSee(LivingEntity target) {
		if (Smoke.blocks(this.level(), this.getEyePosition(), target.getEyePosition())) return false;
		if (target.isShiftKeyDown() && target.getItemBySlot(EquipmentSlot.CHEST).getItem() == ModItems.GHILLIE_CLOAK) {
			return this.distanceToSqr(target) < 8 * 8;
		}
		return true;
	}

	@Override
	public boolean canAttack(LivingEntity target) {
		if (target instanceof SoldierEntity other && other.isAlly() == this.isAlly()) return false;
		if (this.isAlly() && target instanceof Player) return false;
		return super.canAttack(target);
	}

	@Override
	public void tick() {
		super.tick();
		if (!this.equipped && !this.level().isClientSide()) this.equip();
	}

	private void equip() {
		this.equipped = true;
		SoldierRole role = this.role();
		this.give(EquipmentSlot.MAINHAND, ModItems.gun(role.gun));
		this.give(EquipmentSlot.HEAD, role == SoldierRole.ENEMY_GUNNER || role == SoldierRole.ALLY_GUNNER
				? ModItems.ASSAULT_HELMET : ModItems.COMBAT_HELMET);
		if (role.distance >= 40) {
			this.give(EquipmentSlot.CHEST, ModItems.GHILLIE_CLOAK);
		} else {
			this.give(EquipmentSlot.CHEST, ModItems.PLATE_CARRIER);
		}
		this.give(EquipmentSlot.FEET, ModItems.TACTICAL_BOOTS);
	}

	private void give(EquipmentSlot slot, Item item) {
		if (this.getItemBySlot(slot).isEmpty()) this.setItemSlot(slot, new ItemStack(item));
		this.setDropChance(slot, 0f);
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
		super.dropCustomDeathLoot(level, source, killedByPlayer);
		RandomSource random = this.getRandom();
		this.spawnAtLocation(level, new ItemStack(ModItems.ammo(this.role().gun.ammo), 3 + random.nextInt(10)));
		if (killedByPlayer && random.nextFloat() < BLUEPRINT_CHANCE) {
			this.spawnAtLocation(level, new ItemStack(ModItems.randomBlueprint(random)));
		}
		if (random.nextFloat() < 0.08f) this.spawnAtLocation(level, new ItemStack(ModItems.FRAG_GRENADE));
		// Something from the pockets to build with.
		if (random.nextFloat() < 0.4f) this.spawnAtLocation(level, ModItems.randomComponent(random, 1 + random.nextInt(2)));
		AmmoKind kind = AmmoKind.values()[1 + random.nextInt(AmmoKind.values().length - 1)];
		if (kind.fits(this.role().gun.ammo) && random.nextFloat() < 0.15f) {
			this.spawnAtLocation(level, new ItemStack(ModItems.ammo(this.role().gun.ammo, kind), 4 + random.nextInt(8)));
		}
		if (killedByPlayer && random.nextFloat() < 0.04f) {
			Attachment[] attachments = Attachment.values();
			this.spawnAtLocation(level, new ItemStack(ModItems.attachment(attachments[random.nextInt(attachments.length)])));
		}
	}

	@Override
	public boolean removeWhenFarAway(double distanceSquared) {
		return !this.isAlly();
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.PLAYER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.PLAYER_DEATH;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("equipped", this.equipped);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.equipped = input.getBooleanOr("equipped", false);
	}
}
