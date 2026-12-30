package com.fiw.synapse.neoforge.clienttest;

/** One named client check. Runs on the test thread, in the throwaway world. */
interface ClientScenario {
	/** The name used with {@code scripts/clienttest <name>}; also prefixes screenshots. */
	String name();

	/** Whether {@code scripts/clienttest} without a name runs it. */
	default boolean inAll() {
		return true;
	}

	/** Whether it runs in a fresh world made for it; else it starts at the title screen. */
	default boolean ownWorld() {
		return true;
	}

	/** Fails by throwing. */
	void run(TestClient test) throws Exception;
}
