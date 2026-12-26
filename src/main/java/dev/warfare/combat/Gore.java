package dev.warfare.combat;

import dev.warfare.item.MeleeItem;
import dev.warfare.registry.ModParticles;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Blood from bullets and blades, and the wounds a machete leaves. */
public final class Gore {
	private static final class Wound {
		ServerLevel level;
		LivingEntity victim;
		LivingEntity attacker;
		int left;
		int wait;
	}

	private static final Map<UUID, Wound> WOUNDS = new HashMap<>();
	/** Things with nothing to bleed. */
	private static final String[] DRY = {"skeleton", "stray", "bogged", "parched", "golem", "blaze", "armor_stand", "shulker",
			"breeze", "slime", "magma", "allay", "vex", "ghast", "wither", "creaking"};

	public static void init() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (blocked || taken <= 0 || !(entity.level() instanceof ServerLevel level)) return;
			if (!(source.getEntity() instanceof LivingEntity attacker) || source.getDirectEntity() != attacker) return;
			// A bullet reports its shooter as the direct cause as well; those are handled where they hit.
			if (source.is(Combat.BULLET) || source.is(Combat.BULLET_AP) || !sharp(attacker.getMainHandItem())) return;
			Vec3 from = attacker.getViewVector(1f);
			spray(level, entity, entity.position().add(0, entity.getBbHeight() * 0.65, 0), from, 12);
		});
	}

	private static boolean sharp(ItemStack stack) {
		if (stack.getItem() instanceof MeleeItem melee) return melee.kind.sharp;
		return stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES);
	}

	public static boolean bleeds(LivingEntity entity) {
		String name = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath();
		for (String dry : DRY) {
			if (name.contains(dry)) return false;
		}
		return true;
	}

	/** Drops leaving the wound, mostly onwards in the direction of the blow. */
	public static void spray(ServerLevel level, LivingEntity victim, Vec3 at, Vec3 direction, int amount) {
		if (!bleeds(victim)) return;
		RandomSource random = level.getRandom();
		for (int i = 0; i < amount; i++) {
			// With a count of zero the three offsets are the velocity of the single particle.
			double forward = i % 3 == 0 ? -0.08 : 0.16;
			level.sendParticles(ModParticles.BLOOD, at.x, at.y, at.z, 0,
					direction.x * forward + random.nextGaussian() * 0.06,
					direction.y * forward + random.nextGaussian() * 0.06 + 0.05,
					direction.z * forward + random.nextGaussian() * 0.06, 1.0);
		}
	}

	/** A few seconds of bleeding after a deep cut. */
	public static void bleed(ServerLevel level, LivingEntity victim, LivingEntity attacker) {
		if (!bleeds(victim)) return;
		Wound wound = WOUNDS.computeIfAbsent(victim.getUUID(), id -> new Wound());
		wound.level = level;
		wound.victim = victim;
		wound.attacker = attacker;
		wound.left = 4;
		wound.wait = 20;
	}

	public static void tick() {
		WOUNDS.values().removeIf(wound -> {
			if (!wound.victim.isAlive()) return true;
			if (--wound.wait > 0) return false;
			wound.wait = 20;
			wound.victim.hurtServer(wound.level, wound.level.damageSources().generic(), 1f);
			spray(wound.level, wound.victim, wound.victim.position().add(0, wound.victim.getBbHeight() * 0.6, 0), Vec3.ZERO, 4);
			return --wound.left <= 0;
		});
	}

	public static void clear() {
		WOUNDS.clear();
	}
}
