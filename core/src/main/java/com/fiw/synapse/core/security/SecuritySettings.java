package com.fiw.synapse.core.security;

/**
 * Server settings of the security parts.
 *
 * @param stationLog     log lines a Security Station keeps for its screen
 * @param terminalLog    log lines a Community Terminal keeps for its screen
 * @param mergeSeconds   a take or insert repeating the newest line within this time adds to it
 * @param logFile        whether every line also goes to a daily file on the server
 * @param intrusionRange blocks from any guarded network device that trigger an intrusion alert (0 disables)
 */
public record SecuritySettings(int stationLog, int terminalLog, int mergeSeconds, boolean logFile,
		int intrusionRange) {
	public static final int MAX_LOG = 5000;
	public static final int MAX_INTRUSION_RANGE = 128;
	public static final SecuritySettings DEFAULT = new SecuritySettings(500, 100, 5, true, 24);

	public SecuritySettings(int stationLog, int terminalLog, int mergeSeconds, boolean logFile) {
		this(stationLog, terminalLog, mergeSeconds, logFile, DEFAULT.intrusionRange());
	}

	public SecuritySettings {
		stationLog = Math.max(1, Math.min(MAX_LOG, stationLog));
		terminalLog = Math.max(1, Math.min(MAX_LOG, terminalLog));
		mergeSeconds = Math.max(0, Math.min(3600, mergeSeconds));
		intrusionRange = Math.max(0, Math.min(MAX_INTRUSION_RANGE, intrusionRange));
	}

	public long mergeMillis() {
		return mergeSeconds * 1000L;
	}
}
