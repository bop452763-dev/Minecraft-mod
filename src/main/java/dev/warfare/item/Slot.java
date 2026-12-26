package dev.warfare.item;

/** The places on a gun where attachments go. A gun takes one attachment per slot. */
public enum Slot {
	MUZZLE("muzzle"), SIGHT("sight"), STOCK("stock"), LASER("laser"), GRIP("grip"), MAGAZINE("magazine");

	public final String id;

	Slot(String id) {
		this.id = id;
	}
}
