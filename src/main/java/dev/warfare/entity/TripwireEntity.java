package dev.warfare.entity;

import dev.warfare.combat.Blast;
import dev.warfare.combat.Defusal;
import dev.warfare.registry.ModEntities;
import dev.warfare.registry.ModItems;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** A grenade with a wire stretched from it. The entity sits at the grenade end. */
public class TripwireEntity extends Entity implements Defusable {
	private static final EntityDataAccessor<Vector3fc> END =
			SynchedEntityData.defineId(TripwireEntity.class, EntityDataSerializers.VECTOR3);

	private UUID owner;
	private int strings;
	private int time;

	public TripwireEntity(EntityType<? extends TripwireEntity> type, Level level) {
		super(type, level);
	}

	public static TripwireEntity create(Level level, Vec3 anchor, Vec3 end, Player owner, int strings) {
		TripwireEntity wire = new TripwireEntity(ModEntities.TRIPWIRE, level);
		wire.setPos(anchor);
		Vec3 offset = end.subtract(anchor);
		wire.entityData.set(END, new Vector3f((float) offset.x, (float) offset.y, (float) offset.z));
		wire.owner = owner.getUUID();
		wire.strings = strings;
		return wire;
	}

	/** The far end of the wire, relative to the entity position. */
	public Vector3fc end() {
		return this.entityData.get(END);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(END, new Vector3f());
	}

	@Override
	public void tick() {
		super.tick();
		if (!(this.level() instanceof ServerLevel level)) return;
		if (++this.time < 40) return;
		Vec3 a = this.position();
		Vec3 b = a.add(this.end().x(), this.end().y(), this.end().z());
		for (Entity entity : level.getEntities(this, new AABB(a, b).inflate(0.5),
				e -> e instanceof LivingEntity living && living.isAlive() && !living.isSpectator())) {
			if (Defusal.isDefusing(entity)) continue;
			// The one who set the trap can step over it carefully.
			if (entity.getUUID().equals(this.owner) && entity.isShiftKeyDown()) continue;
			AABB box = entity.getBoundingBox().inflate(0.05);
			if (box.contains(a) || box.clip(a, b).isPresent()) {
				level.playSound(null, a.x, a.y, a.z, SoundEvents.TRIPWIRE_CLICK_ON, SoundSource.BLOCKS, 2f, 1.5f);
				this.detonate(level);
				return;
			}
		}
	}

	private void detonate(ServerLevel level) {
		Entity attacker = this.owner == null ? null : level.getEntity(this.owner);
		this.discard();
		Blast.explode(level, this.position(), attacker, 34f, 6.0);
	}

	@Override
	public boolean isPickable() {
		return !this.isRemoved();
	}

	/** The one who set it takes it down sneaking; anyone else needs the defusal kit. */
	@Override
	public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
		if (player.getItemInHand(hand).getItem() == ModItems.DEFUSAL_KIT) {
			if (player instanceof ServerPlayer server) Defusal.start(server, this);
			return InteractionResult.SUCCESS;
		}
		if (!player.isShiftKeyDown()) return InteractionResult.PASS;
		if (this.level() instanceof ServerLevel level) {
			if (!player.getUUID().equals(this.owner)) return InteractionResult.PASS;
			this.disarm(level);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void disarm(ServerLevel level) {
		if (this.strings > 0) {
			this.spawnAtLocation(level, new ItemStack(ModItems.TRIPWIRE, 1));
			this.spawnAtLocation(level, new ItemStack(Items.STRING, this.strings));
		}
		level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.TRIPWIRE_DETACH, SoundSource.BLOCKS, 1f, 1f);
		this.discard();
	}

	@Override
	public void explode(ServerLevel level) {
		if (!this.isRemoved()) this.detonate(level);
	}

	@Override
	public String deviceId() {
		return "tripwire";
	}

	@Override
	public int stages() {
		return 2;
	}

	@Override
	public float zone() {
		return 0.24f;
	}

	@Override
	public int period() {
		return 42;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (!this.isRemoved()) this.detonate(level);
		return true;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		this.strings = input.getIntOr("strings", 0);
		this.time = input.getIntOr("time", 0);
		this.owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
		this.entityData.set(END, new Vector3f(input.getFloatOr("end_x", 0), input.getFloatOr("end_y", 0),
				input.getFloatOr("end_z", 0)));
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		output.putInt("strings", this.strings);
		output.putInt("time", this.time);
		if (this.owner != null) output.store("owner", UUIDUtil.CODEC, this.owner);
		output.putFloat("end_x", this.end().x());
		output.putFloat("end_y", this.end().y());
		output.putFloat("end_z", this.end().z());
	}
}
