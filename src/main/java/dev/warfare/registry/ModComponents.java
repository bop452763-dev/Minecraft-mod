package dev.warfare.registry;

import com.mojang.serialization.Codec;
import dev.warfare.Warfare;
import dev.warfare.item.Slot;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.phys.Vec3;

public final class ModComponents {
	public static final DataComponentType<Integer> AMMO = integer("ammo");
	public static final DataComponentType<Integer> RELOAD = integer("reload");
	public static final DataComponentType<Integer> CYCLE = integer("cycle");
	public static final DataComponentType<Boolean> NVG_ON = register("nvg_on",
			DataComponentType.<Boolean>builder().persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL).build());
	public static final DataComponentType<Vec3> ANCHOR = register("anchor",
			DataComponentType.<Vec3>builder().persistent(Vec3.CODEC).networkSynchronized(Vec3.STREAM_CODEC).build());

	/** Ids of the loaded ammo kind and of the attachments; absent means none. */
	public static final DataComponentType<String> AMMO_KIND = string("ammo_kind");
	private static final Map<Slot, DataComponentType<String>> ATTACHMENTS = new EnumMap<>(Slot.class);

	static {
		for (Slot slot : Slot.values()) ATTACHMENTS.put(slot, string("att_" + slot.id));
	}

	public static DataComponentType<String> attachment(Slot slot) {
		return ATTACHMENTS.get(slot);
	}

	private static DataComponentType<String> string(String name) {
		return register(name, DataComponentType.<String>builder().persistent(Codec.STRING)
				.networkSynchronized(ByteBufCodecs.STRING_UTF8).build());
	}

	private static DataComponentType<Integer> integer(String name) {
		return register(name, DataComponentType.<Integer>builder().persistent(Codec.INT)
				.networkSynchronized(ByteBufCodecs.VAR_INT).build());
	}

	private static <T> DataComponentType<T> register(String name, DataComponentType<T> type) {
		return Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Warfare.id(name), type);
	}

	public static void init() {
	}
}
