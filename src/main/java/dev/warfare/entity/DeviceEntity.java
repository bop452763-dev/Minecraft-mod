package dev.warfare.entity;

import dev.warfare.combat.Blast;
import dev.warfare.combat.Defusal;
import dev.warfare.combat.Smoke;
import dev.warfare.registry.ModEntities;
import dev.warfare.registry.ModItems;
import dev.warfare.registry.ModSounds;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A mine or a C4 charge stuck to a surface. */
public class DeviceEntity extends Entity implements Defusable {
	/** Mines wake up this long after they are put down. */
	public static final int ARM_TICKS = 60;
	/** A bounding mine hangs in the air this long before it goes off. */
	private static final int JUMP_TICKS = 12;
	private static final EntityDataAccessor<Integer> FACE =
			SynchedEntityData.defineId(DeviceEntity.class, EntityDataSerializers.INT);
	/** Ticks left on a C4 timer, -1 while none runs. */
	private static final EntityDataAccessor<Integer> TIMER =
			SynchedEntityData.defineId(DeviceEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<String> OWNER_NAME =
			SynchedEntityData.defineId(DeviceEntity.class, EntityDataSerializers.STRING);
	/** Set by the client: shows the state of a charge. */
	public static Consumer<DeviceEntity> statusOpener = device -> {
	};

	private UUID owner;
	private int age;
	/** Ticks until it goes off once something has set it off, -1 before that. */
	private int fuse = -1;
	private boolean jumping;

	public DeviceEntity(EntityType<? extends DeviceEntity> type, Level level) {
		super(type, level);
	}

	/** Puts a device on the surface at this point; the face is the side of the block it sits on. */
	public static DeviceEntity create(Level level, DeviceKind kind, Vec3 surface, Direction face, Player owner) {
		DeviceEntity device = new DeviceEntity(ModEntities.DEVICES.get(kind), level);
		device.entityData.set(FACE, face.ordinal());
		device.setPos(surface.subtract(device.anchor()));
		if (owner != null) {
			device.owner = owner.getUUID();
			device.entityData.set(OWNER_NAME, owner.getName().getString());
		}
		return device;
	}

	public DeviceKind kind() {
		return ModEntities.kind(this.getType());
	}

	public Direction face() {
		return Direction.values()[Math.floorMod(this.entityData.get(FACE), 6)];
	}

	public String ownerName() {
		return this.entityData.get(OWNER_NAME);
	}

	public boolean ownedBy(Entity entity) {
		return this.owner != null && this.owner.equals(entity.getUUID());
	}

	public int timer() {
		return this.entityData.get(TIMER);
	}

	/** Starts, restarts or (with -1) stops the countdown of a charge. */
	public void setTimer(int ticks) {
		this.entityData.set(TIMER, ticks);
	}

	/** The way out of the surface it sits on. */
	public Vec3 normal() {
		return Vec3.atLowerCornerOf(this.face().getUnitVec3i());
	}

	/** From the entity position to the point of the surface under the device. */
	public Vec3 anchor() {
		DeviceKind kind = this.kind();
		return switch (this.face()) {
			case UP -> Vec3.ZERO;
			case DOWN -> new Vec3(0, kind.height, 0);
			// On a wall the box stands a little off it, so that it can be pointed at.
			default -> new Vec3(0, kind.height / 2, 0).subtract(this.normal().scale(0.1));
		};
	}

	public Vec3 surface() {
		return this.position().add(this.anchor());
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(FACE, Direction.UP.ordinal());
		builder.define(TIMER, -1);
		builder.define(OWNER_NAME, "");
	}

	@Override
	public void tick() {
		super.tick();
		if (!(this.level() instanceof ServerLevel level)) return;
		this.age++;
		if (this.fuse >= 0) {
			if (this.jumping) this.setPos(this.position().add(0, 1.1 / JUMP_TICKS, 0));
			if (this.fuse-- == 0) this.detonate(level);
			return;
		}
		// Without the block under it a device falls off and can be picked up.
		if (this.age % 10 == 0 && level.getBlockState(BlockPos.containing(this.surface().subtract(this.normal().scale(0.05))))
				.isAir()) {
			this.disarm(level);
			return;
		}
		if (this.kind() == DeviceKind.C4) {
			this.countdown(level);
			return;
		}
		if (this.age < ARM_TICKS) return;
		if (this.age == ARM_TICKS) this.sound(level, ModSounds.MINE_ARM, 0.6f, 1f);
		this.watch(level);
	}

	private void countdown(ServerLevel level) {
		int left = this.timer();
		if (left < 0) return;
		if (left == 0) {
			this.detonate(level);
			return;
		}
		this.setTimer(left - 1);
		int every = left > 200 ? 20 : left > 60 ? 10 : 4;
		if (left % every == 0) this.sound(level, ModSounds.C4_BEEP, 1f, left > 60 ? 1f : 1.25f);
	}

	/** Who a mine goes off for. */
	private void watch(ServerLevel level) {
		double reach = switch (this.kind()) {
			case MINE_FRAG -> 2.8;
			case MINE_SIGNAL -> 3.0;
			case MINE_GAS -> 2.2;
			default -> 0;
		};
		// Mines that sense movement miss anyone creeping; the others have to be touched.
		boolean senses = reach > 0;
		AABB near = senses ? this.getBoundingBox().inflate(reach, 1.5, reach) : this.getBoundingBox().inflate(0.15, 0.1, 0.15);
		for (Entity entity : level.getEntities(this, near,
				e -> e instanceof LivingEntity living && living.isAlive() && !living.isSpectator())) {
			if (Defusal.isDefusing(entity)) continue;
			// Allied soldiers know where their own side's mines lie.
			if (this.owner != null && entity instanceof SoldierEntity && ModEntities.role(entity.getType()).ally) continue;
			if (senses) {
				double dx = entity.getX() - this.getX();
				double dz = entity.getZ() - this.getZ();
				if (this.ownedBy(entity) || entity.isShiftKeyDown() || dx * dx + dz * dz > reach * reach) continue;
			} else if (this.ownedBy(entity) && entity.isShiftKeyDown()) {
				continue;
			}
			this.trigger(level);
			return;
		}
	}

	private void trigger(ServerLevel level) {
		this.sound(level, ModSounds.MINE_TRIGGER, 1.2f, 1f);
		switch (this.kind()) {
			case MINE_FRAG -> {
				this.jumping = true;
				this.fuse = JUMP_TICKS;
				level.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 0.1, this.getZ(), 8, 0.2, 0.02, 0.2, 0.02);
			}
			case MINE_CONTACT -> this.fuse = 1;
			case MINE_AP -> this.fuse = 3;
			default -> this.fuse = 6;
		}
	}

	/** A blast nearby: goes off a moment later. */
	public void chain() {
		if (this.fuse < 0) this.fuse = 4;
	}

	private void detonate(ServerLevel level) {
		if (this.isRemoved()) return;
		Entity attacker = this.owner == null ? null : level.getEntity(this.owner);
		Vec3 surface = this.surface();
		Vec3 normal = this.normal();
		this.discard();
		switch (this.kind()) {
			case MINE_AP -> Blast.explode(level, surface.add(0, 0.2, 0), attacker, 36f, 3.5);
			case MINE_FRAG -> Blast.explode(level, this.position().add(0, 0.3, 0), attacker, 26f, 7.5);
			case MINE_CONTACT -> Blast.explode(level, surface.add(normal.scale(0.4)), attacker, 30f, 4.5);
			case MINE_SIGNAL -> this.flare(level, surface);
			case MINE_GAS -> {
				this.sound(level, ModSounds.HISS, 2f, 0.8f);
				Smoke.addGas(level, surface.add(0, 1.2, 0), 600, 7.0);
			}
			case C4 -> {
				Vec3 center = surface.add(normal.scale(0.5));
				Blast.explode(level, center, attacker, 60f, 8.0);
				// A heavier charge: a ring of fireballs, flying sparks and a column of black smoke.
				for (int i = 0; i < 6; i++) {
					double angle = i * Math.PI / 3;
					level.sendParticles(ParticleTypes.EXPLOSION, center.x + Math.cos(angle) * 2.2, center.y + 0.6,
							center.z + Math.sin(angle) * 2.2, 2, 0.4, 0.4, 0.4, 0);
				}
				level.sendParticles(ParticleTypes.FLAME, center.x, center.y + 0.4, center.z, 90, 0.6, 0.5, 0.6, 0.35);
				level.sendParticles(ParticleTypes.LARGE_SMOKE, center.x, center.y + 1.0, center.z, 120, 1.6, 1.2, 1.6, 0.06);
				level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, center.x, center.y + 0.5, center.z, 40, 0.8, 0.4, 0.8, 0.05);
				Smoke.addBlast(level, center.add(0, 3.5, 0));
			}
		}
	}

	private void flare(ServerLevel level, Vec3 pos) {
		this.sound(level, ModSounds.FLARE, 4f, 1f);
		level.sendParticles(ParticleTypes.FIREWORK, pos.x, pos.y + 1.5, pos.z, 80, 0.15, 1.4, 0.15, 0.08);
		level.sendParticles(ParticleTypes.FLAME, pos.x, pos.y + 0.4, pos.z, 30, 0.1, 0.5, 0.1, 0.06);
		for (Entity entity : level.getEntities((Entity) null, new AABB(pos, pos).inflate(6),
				e -> e instanceof LivingEntity living && living.isAlive() && !this.ownedBy(e))) {
			((LivingEntity) entity).addEffect(new MobEffectInstance(MobEffects.GLOWING, 200));
		}
		if (this.owner != null && level.getPlayerByUUID(this.owner) instanceof ServerPlayer player) {
			player.sendOverlayMessage(Component.translatable("message.warfare.mine.signal",
					(int) Math.sqrt(player.position().distanceToSqr(pos))));
		}
	}

	private void sound(ServerLevel level, SoundEvent sound, float volume, float pitch) {
		level.playSound(null, this.getX(), this.getY(), this.getZ(), sound, SoundSource.BLOCKS, volume, pitch);
	}

	private ItemStack stack() {
		return new ItemStack(ModItems.device(this.kind()));
	}

	@Override
	public String deviceId() {
		return this.kind().id;
	}

	@Override
	public int stages() {
		return this.kind().stages;
	}

	@Override
	public float zone() {
		return this.kind().zone;
	}

	@Override
	public int period() {
		return this.kind().period;
	}

	@Override
	public void disarm(ServerLevel level) {
		this.spawnAtLocation(level, this.stack());
		this.discard();
	}

	@Override
	public void explode(ServerLevel level) {
		this.detonate(level);
	}

	/** A slip while working on a running charge costs five seconds. */
	@Override
	public void penalty() {
		int left = this.timer();
		if (left > 0) this.setTimer(Math.max(1, left - 100));
	}

	@Override
	public boolean isPickable() {
		return !this.isRemoved();
	}

	@Override
	public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
		ItemStack held = player.getItemInHand(hand);
		if (held.getItem() == ModItems.DEFUSAL_KIT) {
			if (player instanceof ServerPlayer server) Defusal.start(server, this);
			return InteractionResult.SUCCESS;
		}
		// Whoever put it there can simply take it back, sneaking.
		if (player.isShiftKeyDown() && player.getName().getString().equals(this.ownerName()) && this.fuse < 0 && this.timer() < 0) {
			if (this.level() instanceof ServerLevel level && this.ownedBy(player)) this.disarm(level);
			return InteractionResult.SUCCESS;
		}
		if (this.kind() != DeviceKind.C4 || held.getItem() == ModItems.DETONATOR) return InteractionResult.PASS;
		if (this.level().isClientSide()) statusOpener.accept(this);
		return InteractionResult.SUCCESS;
	}

	/** Mines go off when hit; C4 only from another explosion. */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (this.isRemoved()) return false;
		if (this.kind() != DeviceKind.C4 || source.is(DamageTypeTags.IS_EXPLOSION)) this.chain();
		return true;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		this.entityData.set(FACE, input.getIntOr("face", Direction.UP.ordinal()));
		this.entityData.set(TIMER, input.getIntOr("timer", -1));
		this.entityData.set(OWNER_NAME, input.getStringOr("owner_name", ""));
		this.age = input.getIntOr("age", 0);
		this.owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		output.putInt("face", this.face().ordinal());
		output.putInt("timer", this.timer());
		output.putString("owner_name", this.ownerName());
		output.putInt("age", this.age);
		if (this.owner != null) output.store("owner", UUIDUtil.CODEC, this.owner);
	}
}
