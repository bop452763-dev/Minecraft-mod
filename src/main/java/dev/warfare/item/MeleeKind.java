package dev.warfare.item;

/** Damage and attacks per second are the totals a player ends up with. */
public enum MeleeKind {
	KNIFE("combat_knife", 6f, 2.8f, 0f, 400, true),
	MACHETE("machete", 8f, 1.6f, 0f, 500, true),
	SLEDGEHAMMER("sledgehammer", 14f, 0.7f, 2f, 700, false),
	IRON_BAT("iron_bat", 9f, 1.2f, 1.2f, 600, false),
	WOODEN_BAT("wooden_bat", 6f, 1.4f, 1f, 150, false);

	public final String id;
	public final float damage;
	public final float speed;
	public final float knockback;
	public final int durability;
	public final boolean sharp;

	MeleeKind(String id, float damage, float speed, float knockback, int durability, boolean sharp) {
		this.id = id;
		this.damage = damage;
		this.speed = speed;
		this.knockback = knockback;
		this.durability = durability;
		this.sharp = sharp;
	}
}
