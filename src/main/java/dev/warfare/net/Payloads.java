package dev.warfare.net;

import dev.warfare.Warfare;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

public final class Payloads {
	private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> channel(String name) {
		return new CustomPacketPayload.Type<>(Warfare.id(name));
	}

	/** Client to server: pull the trigger once. */
	public record Fire(boolean aiming) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<Fire> TYPE = channel("fire");
		public static final StreamCodec<RegistryFriendlyByteBuf, Fire> CODEC = StreamCodec.of(
				(buf, p) -> buf.writeBoolean(p.aiming), buf -> new Fire(buf.readBoolean()));

		@Override
		public CustomPacketPayload.Type<Fire> type() {
			return TYPE;
		}
	}

	/** Client to server: a key press without data (reload or night vision). */
	public record Action(int action) implements CustomPacketPayload {
		public static final int RELOAD = 0;
		public static final int NIGHT_VISION = 1;
		public static final int AMMO_KIND = 2;
		public static final int GAS_MASK = 3;
		public static final CustomPacketPayload.Type<Action> TYPE = channel("action");
		public static final StreamCodec<RegistryFriendlyByteBuf, Action> CODEC = StreamCodec.of(
				(buf, p) -> buf.writeVarInt(p.action), buf -> new Action(buf.readVarInt()));

		@Override
		public CustomPacketPayload.Type<Action> type() {
			return TYPE;
		}
	}

	/** Client to server: put the next attachment of a slot on the gun in hand. */
	public record Attach(int slot) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<Attach> TYPE = channel("attach");
		public static final StreamCodec<RegistryFriendlyByteBuf, Attach> CODEC = StreamCodec.of(
				(buf, p) -> buf.writeVarInt(p.slot), buf -> new Attach(buf.readVarInt()));

		@Override
		public CustomPacketPayload.Type<Attach> type() {
			return TYPE;
		}
	}

	/** Client to server: the marker of the defusal game was stopped here; negative gives up. */
	public record DefuseInput(int entity, float position) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<DefuseInput> TYPE = channel("defuse_input");
		public static final StreamCodec<RegistryFriendlyByteBuf, DefuseInput> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeVarInt(p.entity);
			buf.writeFloat(p.position);
		}, buf -> new DefuseInput(buf.readVarInt(), buf.readFloat()));

		@Override
		public CustomPacketPayload.Type<DefuseInput> type() {
			return TYPE;
		}
	}

	/** Server to client: how far the defusal has got and where the safe zone of the next step lies. */
	public record DefuseState(int entity, String device, int stage, int stages, float center, float zone, int period,
			int mistakes, int status) implements CustomPacketPayload {
		public static final int OPEN = 0;
		public static final int GOOD = 1;
		public static final int MISS = 2;
		public static final int DONE = 3;
		public static final int FAILED = 4;
		public static final int LOST = 5;
		public static final CustomPacketPayload.Type<DefuseState> TYPE = channel("defuse_state");
		public static final StreamCodec<RegistryFriendlyByteBuf, DefuseState> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeVarInt(p.entity);
			buf.writeUtf(p.device);
			buf.writeVarInt(p.stage);
			buf.writeVarInt(p.stages);
			buf.writeFloat(p.center);
			buf.writeFloat(p.zone);
			buf.writeVarInt(p.period);
			buf.writeVarInt(p.mistakes);
			buf.writeVarInt(p.status);
		}, buf -> new DefuseState(buf.readVarInt(), buf.readUtf(), buf.readVarInt(), buf.readVarInt(), buf.readFloat(),
				buf.readFloat(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt()));

		@Override
		public CustomPacketPayload.Type<DefuseState> type() {
			return TYPE;
		}
	}

	/** Client to server, from the screen of a charge: a timer in seconds, 0 to stop it, -1 to take the charge back. */
	public record ChargeCommand(int entity, int command) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<ChargeCommand> TYPE = channel("charge_command");
		public static final StreamCodec<RegistryFriendlyByteBuf, ChargeCommand> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeVarInt(p.entity);
			buf.writeInt(p.command);
		}, buf -> new ChargeCommand(buf.readVarInt(), buf.readInt()));

		@Override
		public CustomPacketPayload.Type<ChargeCommand> type() {
			return TYPE;
		}
	}

	/** Server to client: a muzzle flash of some shooter. */
	public record Muzzle(int shooter, int gun, Vec3 pos, int flags) implements CustomPacketPayload {
		public static final int SUPPRESSED = 1;
		public static final int NO_FLASH = 2;
		public static final int SUBSONIC = 4;
		public static final CustomPacketPayload.Type<Muzzle> TYPE = channel("muzzle");
		public static final StreamCodec<RegistryFriendlyByteBuf, Muzzle> CODEC = StreamCodec.of(
				(buf, p) -> {
					buf.writeVarInt(p.shooter);
					buf.writeVarInt(p.gun);
					Vec3.STREAM_CODEC.encode(buf, p.pos);
					buf.writeVarInt(p.flags);
				}, buf -> new Muzzle(buf.readVarInt(), buf.readVarInt(), Vec3.STREAM_CODEC.decode(buf), buf.readVarInt()));

		@Override
		public CustomPacketPayload.Type<Muzzle> type() {
			return TYPE;
		}
	}

	/** Server to client: where a bullet ended. A zero normal means it hit nothing. */
	public record Impact(Vec3 from, Vec3 to, Vec3 normal, BlockPos block, boolean flesh, int ammo)
			implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<Impact> TYPE = channel("impact");
		public static final StreamCodec<RegistryFriendlyByteBuf, Impact> CODEC = StreamCodec.of(
				(buf, p) -> {
					Vec3.STREAM_CODEC.encode(buf, p.from);
					Vec3.STREAM_CODEC.encode(buf, p.to);
					Vec3.STREAM_CODEC.encode(buf, p.normal);
					buf.writeBlockPos(p.block);
					buf.writeBoolean(p.flesh);
					buf.writeVarInt(p.ammo);
				}, buf -> new Impact(Vec3.STREAM_CODEC.decode(buf), Vec3.STREAM_CODEC.decode(buf),
						Vec3.STREAM_CODEC.decode(buf), buf.readBlockPos(), buf.readBoolean(), buf.readVarInt()));

		@Override
		public CustomPacketPayload.Type<Impact> type() {
			return TYPE;
		}
	}
}
