package com.fiw.synapse.neoforge;

import java.util.function.BooleanSupplier;

import com.fiw.synapse.core.security.SecuritySettings;
import com.fiw.synapse.security.SecurityContent;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Server config section of the Security Station, the access log and the Community Terminal. */
final class SecurityConfig {
	static void define(ModConfigSpec.Builder builder, BooleanSupplier loaded) {
		SecuritySettings defaults = SecuritySettings.DEFAULT;
		builder.push("security");
		var stationLog = builder.comment("Access log lines a Security Station keeps for its screen.")
				.defineInRange("station_log_lines", defaults.stationLog(), 1, SecuritySettings.MAX_LOG);
		var terminalLog = builder.comment("Log lines a Community Terminal keeps for its screen.")
				.defineInRange("terminal_log_lines", defaults.terminalLog(), 1, SecuritySettings.MAX_LOG);
		var merge = builder.comment("A take or insert that repeats the newest log line within this many",
				"seconds adds to that line instead of starting a new one.")
				.defineInRange("merge_seconds", defaults.mergeSeconds(), 0, 3600);
		var file = builder.comment("Also write every log line to a daily file in <world>/applied_synapse/access_log/.")
				.define("log_file", defaults.logFile());
		var intrusionRange = builder.comment("Blocks from a guarded network device that trigger a base intrusion",
				"alert on trusted players' ME HUD. Set 0 to disable.")
				.defineInRange("intrusion_alert_range", defaults.intrusionRange(), 0,
						SecuritySettings.MAX_INTRUSION_RANGE);
		builder.pop();
		SecurityContent.settings = () -> !loaded.getAsBoolean() ? defaults
				: new SecuritySettings(stationLog.get(), terminalLog.get(), merge.get(),
				file.get(), intrusionRange.get());
	}

	private SecurityConfig() {
	}
}
