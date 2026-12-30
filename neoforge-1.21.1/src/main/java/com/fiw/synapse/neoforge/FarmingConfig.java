package com.fiw.synapse.neoforge;

import java.util.function.BooleanSupplier;

import com.fiw.synapse.core.HarvestSettings;
import com.fiw.synapse.farming.FarmingContent;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Server config section of the Harvesting Plane. */
final class FarmingConfig {
	static void define(ModConfigSpec.Builder builder, BooleanSupplier loaded) {
		HarvestSettings defaults = HarvestSettings.DEFAULT;
		builder.push("harvesting_plane");
		var ticks = builder.comment("Ticks between two blocks with no Speed Card.")
				.defineInRange("ticks_per_block", defaults.ticksPerOperation(), 1, 1200);
		var energy = builder.comment("AE spent for one block with no cards. Each card adds this much again.")
				.defineInRange("energy_per_block", defaults.energyPerBlock(), 0.0, 10_000.0);
		var radius = builder.comment("Blocks each Range Card adds to the area's radius.")
				.defineInRange("radius_per_range_card", defaults.radiusPerRangeCard(), 0, 4);
		var logs = builder.comment("A connected log structure bigger than this is not felled.")
				.defineInRange("max_tree_logs", defaults.maxTreeLogs(), 1, 2048);
		var leaves = builder.comment("Natural leaves that must touch the logs. 0 also fells log buildings.")
				.defineInRange("min_tree_leaves", defaults.minTreeLeaves(), 0, 64);
		var breakLeaves = builder.comment("The Tree Feller also takes the leaves.")
				.define("break_leaves", defaults.breakLeaves());
		var drops = builder.comment("Blocks around the area in which the Tree Feller picks up saplings, apples and sticks. 0 leaves them.")
				.defineInRange("drop_radius", defaults.dropRadius(), 0, 8);
		builder.pop();
		FarmingContent.settings = () -> !loaded.getAsBoolean() ? defaults
				: new HarvestSettings(ticks.get(), energy.get(), radius.get(), logs.get(),
				leaves.get(), breakLeaves.get(), drops.get());
	}

	private FarmingConfig() {
	}
}
