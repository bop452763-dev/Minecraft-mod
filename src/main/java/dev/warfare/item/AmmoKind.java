package dev.warfare.item;

/** What a round is made for. The suffix is appended to the id of the calibre. */
public enum AmmoKind {
	STANDARD("", ""), HOLLOW("hollow", "_hp"), PIERCING("piercing", "_ap"), INCENDIARY("incendiary", "_inc"),
	TRACER("tracer", "_tr"), SUBSONIC("subsonic", "_sub"), SLUG("slug", "_slug");

	/** Stored on the gun; empty for ordinary rounds. */
	public final String id;
	public final String suffix;

	AmmoKind(String id, String suffix) {
		this.id = id;
		this.suffix = suffix;
	}

	public boolean fits(AmmoType type) {
		if (this == STANDARD) return true;
		return switch (type) {
			case ROCKET, MM40 -> false;
			case GAUGE12 -> this == SLUG || this == INCENDIARY || this == PIERCING;
			case MM9, MM556, MM762, NATO762 -> this != SLUG;
			case AE50, LAPUA338, BMG50 -> this != SLUG && this != SUBSONIC;
		};
	}

	public static AmmoKind byId(String id) {
		for (AmmoKind kind : values()) {
			if (kind.id.equals(id)) return kind;
		}
		return STANDARD;
	}
}
