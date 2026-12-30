package dev.warfare.entity;

import net.minecraft.server.level.ServerLevel;

/** Something a sapper can take apart with the defusal kit (see combat/Defusal). */
public interface Defusable {
	String deviceId();

	int stages();

	float zone();

	int period();

	/** Takes it out of the world and gives its items back. */
	void disarm(ServerLevel level);

	/** The sapper made one mistake too many. */
	void explode(ServerLevel level);

	/** A single mistake, for devices that punish it at once. */
	default void penalty() {
	}
}
