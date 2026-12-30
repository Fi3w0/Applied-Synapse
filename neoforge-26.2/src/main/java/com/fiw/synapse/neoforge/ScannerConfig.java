package com.fiw.synapse.neoforge;

import com.fiw.synapse.core.scanner.ScannerSettings;
import com.fiw.synapse.scanner.ScannerContent;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Server config section for the Network Scanner. */
final class ScannerConfig {
	static void define(ModConfigSpec.Builder builder) {
		builder.push("network_scanner");
		ModConfigSpec.IntValue scanTicks = builder
				.comment("Ticks between scans while a linked scanner is held.")
				.defineInRange("scan_interval_ticks", ScannerSettings.DEFAULT_SCAN_TICKS, 5, 200);
		ModConfigSpec.IntValue range = builder
				.comment("Blocks from the player within which problems are outlined. The chat report lists the whole network.")
				.defineInRange("outline_range", ScannerSettings.DEFAULT_RANGE, 8, 256);
		ModConfigSpec.IntValue maxOutlines = builder
				.comment("Most outlines sent to a player per scan, nearest first.")
				.defineInRange("max_outlines", ScannerSettings.DEFAULT_MAX_OUTLINES, 16, 1024);
		ModConfigSpec.IntValue stuckSeconds = builder
				.comment("Seconds a crafting job, pattern provider or Rule bus must be stuck before it is reported.")
				.defineInRange("stuck_seconds", ScannerSettings.DEFAULT_STUCK_SECONDS, 1, 3600);
		ModConfigSpec.DoubleValue energyPerScan = builder
				.comment("AE taken from the scanner per scan.")
				.defineInRange("energy_per_scan", ScannerSettings.DEFAULT_ENERGY_PER_SCAN, 0.0, 10_000.0);
		ModConfigSpec.DoubleValue capacity = builder
				.comment("AE the scanner holds.")
				.defineInRange("energy_capacity", ScannerSettings.DEFAULT_CAPACITY, 1_000.0, 10_000_000.0);
		ModConfigSpec.IntValue memoryLimit = builder
				.comment("Most device positions remembered per network to show devices in unloaded chunks.")
				.defineInRange("memory_limit", ScannerSettings.DEFAULT_MEMORY_LIMIT, 0, 65_536);
		ModConfigSpec.BooleanValue ownerOnly = builder
				.comment("If true, a player can only scan a network on which they placed a device. Operators can always scan any network.")
				.define("owner_only", true);
		builder.pop();
		ScannerContent.settings = () -> {
			try {
				return new ScannerSettings(scanTicks.get(), range.get(), maxOutlines.get(), stuckSeconds.get(),
						energyPerScan.get(), capacity.get(), memoryLimit.get(), ownerOnly.get());
			} catch (IllegalStateException notLoaded) {
				// The item's energy bar and creative tab entry ask for the capacity before a world is open.
				return ScannerSettings.DEFAULTS;
			}
		};
	}

	private ScannerConfig() {
	}
}
