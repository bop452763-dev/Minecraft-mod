package dev.warfare.entity;

/** The mines and the C4 charge: how big they are, where they stick and how hard they are to make safe. */
public enum DeviceKind {
	MINE_AP("mine_ap", 0.6f, 0.25f, false, 2, 0.24f, 44),
	MINE_FRAG("mine_frag", 0.45f, 0.75f, false, 3, 0.22f, 40),
	MINE_CONTACT("mine_contact", 0.6f, 0.4f, true, 3, 0.22f, 40),
	MINE_SIGNAL("mine_signal", 0.4f, 0.5f, false, 2, 0.26f, 44),
	MINE_GAS("mine_gas", 0.45f, 0.55f, false, 3, 0.22f, 40),
	C4("c4_charge", 0.7f, 0.3f, true, 5, 0.16f, 34);

	/** The id of both the item and the entity. */
	public final String id;
	public final float width;
	public final float height;
	/** Whether it sticks to walls and ceilings too; the others need a floor. */
	public final boolean anyFace;
	/** Defusal: how many steps, how wide the safe zone and how many ticks the marker takes there and back. */
	public final int stages;
	public final float zone;
	public final int period;

	DeviceKind(String id, float width, float height, boolean anyFace, int stages, float zone, int period) {
		this.id = id;
		this.width = width;
		this.height = height;
		this.anyFace = anyFace;
		this.stages = stages;
		this.zone = zone;
		this.period = period;
	}
}
