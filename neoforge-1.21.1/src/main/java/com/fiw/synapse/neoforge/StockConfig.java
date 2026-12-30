package com.fiw.synapse.neoforge;

import java.util.function.BooleanSupplier;

import com.fiw.synapse.core.StockSettings;
import com.fiw.synapse.stock.StockContent;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Server config section of the ME Stock Keeper. */
final class StockConfig {
	static void define(ModConfigSpec.Builder builder, BooleanSupplier loaded) {
		StockSettings defaults = StockSettings.DEFAULT;
		builder.push("stock_keeper");
		var interval = builder.comment("Ticks between two passes over the rules.")
				.defineInRange("interval_ticks", defaults.intervalTicks(), 1, 72_000);
		var margin = builder.comment("Loose items kept above the target and never compressed.")
				.defineInRange("margin", defaults.margin(), 0, 1_000_000);
		var energy = builder.comment("AE spent for each item a craft uses.")
				.defineInRange("energy_per_item", defaults.energyPerItem(), 0.0, 10_000.0);
		var craft = builder.comment("Ticks one craft of the built-in crafter takes with no Speed Card.")
				.defineInRange("ticks_per_craft", defaults.craftTicks(), 1, 72_000);
		builder.pop();
		StockContent.settings = () -> !loaded.getAsBoolean() ? defaults
				: new StockSettings(interval.get(), margin.get(), energy.get(),
				craft.get());
	}

	private StockConfig() {
	}
}
