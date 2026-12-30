package com.fiw.synapse.core.scanner;

/**
 * Server settings of the Network Scanner (config section {@code network_scanner}).
 *
 * @param scanTicks       ticks between scans while the scanner is held
 * @param range           blocks from the player within which problems are outlined
 * @param maxOutlines     most outlines sent to the client per scan
 * @param stuckSeconds    how long a crafting job, pattern provider or Rule bus must be stuck
 * @param energyPerScan   AE taken from the scanner per scan
 * @param capacity        AE the scanner holds
 * @param memoryLimit     most device positions remembered per network for the unloaded check
 * @param ownerOnly       whether a player must own a device on a network to link to it
 *                        (operators always can)
 */
public record ScannerSettings(int scanTicks, int range, int maxOutlines, int stuckSeconds,
		double energyPerScan, double capacity, int memoryLimit, boolean ownerOnly) {
	public static final int DEFAULT_SCAN_TICKS = 20;
	public static final int DEFAULT_RANGE = 64;
	public static final int DEFAULT_MAX_OUTLINES = 256;
	public static final int DEFAULT_STUCK_SECONDS = 30;
	public static final double DEFAULT_ENERGY_PER_SCAN = 20;
	public static final double DEFAULT_CAPACITY = 100_000;
	public static final int DEFAULT_MEMORY_LIMIT = 4096;

	public static final ScannerSettings DEFAULTS = new ScannerSettings(DEFAULT_SCAN_TICKS, DEFAULT_RANGE,
			DEFAULT_MAX_OUTLINES, DEFAULT_STUCK_SECONDS, DEFAULT_ENERGY_PER_SCAN, DEFAULT_CAPACITY,
			DEFAULT_MEMORY_LIMIT, true);

	public long stuckTicks() {
		return stuckSeconds * 20L;
	}
}
