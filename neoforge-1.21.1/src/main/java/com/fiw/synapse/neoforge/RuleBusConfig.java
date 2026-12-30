package com.fiw.synapse.neoforge;

import java.util.function.BooleanSupplier;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.core.RuleBusSettings;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Server config section of the Rule buses and their cards. */
final class RuleBusConfig {
	static void define(ModConfigSpec.Builder builder, BooleanSupplier loaded) {
		RuleBusSettings defaults = RuleBusSettings.DEFAULT;
		builder.push("rule_buses");
		var multiplier = builder.comment("Items per operation of a Rule Import or Export Bus, as a multiple of",
				"AE2's (1, 8, 32, 64, 96 with 0 to 4 Speed Cards). ExtendedAE's default is 8.")
				.defineInRange("operations_multiplier", defaults.operationsMultiplier(), 1,
						RuleBusSettings.MAX_MULTIPLIER);
		var scan = builder.comment("Stored item and fluid types a Rule Export Bus checks in one operation.")
				.defineInRange("export_scan_limit", defaults.scanLimit(), 1, 1_000_000);
		var energy = builder.comment("Extra AE per item (or bucket) moved by a Rule bus, on top of AE2's cost.")
				.defineInRange("energy_per_item", defaults.energyPerItem(), 0.0, 1_000.0);
		var regulator = builder.comment("N of a Regulator Card that was never set.")
				.defineInRange("regulator_default", defaults.regulatorDefault(), 0, Integer.MAX_VALUE);
		builder.pop();
		BusContent.settings = () -> !loaded.getAsBoolean() ? defaults
				: new RuleBusSettings(multiplier.get(), scan.get(), energy.get(), regulator.get());
	}

	private RuleBusConfig() {
	}
}
