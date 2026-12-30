package dev.warfare.combat;

import dev.warfare.entity.Defusable;
import dev.warfare.net.Payloads;
import dev.warfare.registry.ModItems;
import dev.warfare.registry.ModSounds;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.entity.Entity;

/**
 * Making a device safe is a small game of timing: a marker runs along a bar and each step is done by stopping it in the
 * green zone. The server keeps the steps and the zones; the screen only shows them and reports where the marker was.
 */
public final class Defusal {
	/** One slip is forgiven, the second sets the device off. */
	public static final int ALLOWED_MISTAKES = 1;
	private static final double REACH = 5.0;

	private static final class Session {
		ServerPlayer player;
		Entity device;
		int stage;
		int mistakes;
		float center;
		long last;
	}

	private static final Map<UUID, Session> SESSIONS = new HashMap<>();

	public static boolean isDefusing(Entity entity) {
		return SESSIONS.containsKey(entity.getUUID());
	}

	public static void start(ServerPlayer player, Entity device) {
		if (!(device instanceof Defusable defusable) || device.isRemoved()) return;
		Session session = new Session();
		session.player = player;
		session.device = device;
		session.center = roll(player, defusable);
		SESSIONS.put(player.getUUID(), session);
		sound(player, ModSounds.DEFUSE_STEP, 0.8f);
		send(session, Payloads.DefuseState.OPEN);
	}

	/** The player stopped the marker at this place of the bar; a negative place gives up. */
	public static void input(ServerPlayer player, int entity, float position) {
		Session session = SESSIONS.get(player.getUUID());
		if (session == null || session.device.getId() != entity) return;
		if (position < 0) {
			SESSIONS.remove(player.getUUID());
			return;
		}
		if (!usable(session) || !(player.level() instanceof ServerLevel level)) {
			lose(session);
			return;
		}
		long now = level.getGameTime();
		if (now - session.last < 4) return;
		session.last = now;
		Defusable device = (Defusable) session.device;
		player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
		if (Math.abs(position - session.center) <= device.zone() / 2 + 0.005f) {
			session.stage++;
			if (session.stage >= device.stages()) {
				SESSIONS.remove(player.getUUID());
				send(session, Payloads.DefuseState.DONE);
				sound(player, ModSounds.DEFUSE_OK, 1f);
				player.sendOverlayMessage(Component.translatable("message.warfare.defuse.done"));
				device.disarm(level);
				return;
			}
			sound(player, ModSounds.DEFUSE_STEP, 1f + session.stage * 0.08f);
			session.center = roll(player, device);
			send(session, Payloads.DefuseState.GOOD);
		} else {
			session.mistakes++;
			sound(player, ModSounds.DEFUSE_FAIL, 1f);
			if (session.mistakes > ALLOWED_MISTAKES) {
				SESSIONS.remove(player.getUUID());
				send(session, Payloads.DefuseState.FAILED);
				device.explode(level);
				return;
			}
			device.penalty();
			session.center = roll(player, device);
			send(session, Payloads.DefuseState.MISS);
		}
	}

	/** Ends the work of anyone who walked away, put the kit down or whose device is gone. */
	public static void tick() {
		SESSIONS.values().removeIf(session -> {
			if (usable(session)) return false;
			if (!session.player.isRemoved()) send(session, Payloads.DefuseState.LOST);
			return true;
		});
	}

	public static void clear() {
		SESSIONS.clear();
	}

	private static void lose(Session session) {
		SESSIONS.remove(session.player.getUUID());
		send(session, Payloads.DefuseState.LOST);
	}

	private static boolean usable(Session session) {
		ServerPlayer player = session.player;
		return player.isAlive() && !player.isRemoved() && !session.device.isRemoved() && player.level() == session.device.level()
				&& player.getEyePosition().distanceTo(session.device.position()) <= REACH
				&& (player.getMainHandItem().getItem() == ModItems.DEFUSAL_KIT
						|| player.getOffhandItem().getItem() == ModItems.DEFUSAL_KIT);
	}

	private static float roll(ServerPlayer player, Defusable device) {
		float half = device.zone() / 2;
		return half + 0.08f + player.getRandom().nextFloat() * (1 - 2 * half - 0.16f);
	}

	private static void sound(ServerPlayer player, SoundEvent sound, float pitch) {
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, 1f, pitch);
	}

	private static void send(Session session, int status) {
		Defusable device = (Defusable) session.device;
		ServerPlayNetworking.send(session.player, new Payloads.DefuseState(session.device.getId(), device.deviceId(),
				session.stage, device.stages(), session.center, device.zone(), device.period(), session.mistakes, status));
	}
}
