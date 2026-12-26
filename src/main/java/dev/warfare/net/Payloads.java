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
