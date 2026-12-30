package com.fiw.synapse.core.emitter;

/** Which kind of level emitter a row in the Emitter Terminal represents. */
public enum EmitterKind {
	STORAGE("storage", false),
	ENERGY("energy", false),
	ANALOG("analog", true),
	/** Another mod's emitter that is on from the upper bound and off again below the lower one. */
	THRESHOLD("threshold", true);

	private final String id;
	private final boolean hasUpperBound;

	EmitterKind(String id, boolean hasUpperBound) {
		this.id = id;
		this.hasUpperBound = hasUpperBound;
	}

	public String id() {
		return id;
	}

	public boolean hasUpperBound() {
		return hasUpperBound;
	}
}
