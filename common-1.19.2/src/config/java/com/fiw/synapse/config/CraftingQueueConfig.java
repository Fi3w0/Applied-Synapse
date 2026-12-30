package com.fiw.synapse.config;

import java.util.function.BooleanSupplier;

import com.fiw.synapse.core.queue.CraftingQueueRules;
import com.fiw.synapse.crafting.queue.CraftingQueueContent;

import net.minecraftforge.common.ForgeConfigSpec;

/** Server config section for the ME Crafting Queue block. */
final class CraftingQueueConfig {
	static void define(ForgeConfigSpec.Builder builder, BooleanSupplier loaded) {
		builder.push("crafting_queue");
		ForgeConfigSpec.IntValue maxQueue = builder
				.comment("Maximum number of waiting crafting jobs held by one ME Crafting Queue.")
				.defineInRange("max_queue_size", CraftingQueueRules.DEFAULT_MAX_QUEUE, 1,
						CraftingQueueRules.LONGEST_QUEUE);
		ForgeConfigSpec.IntValue checkInterval = builder
				.comment("Ticks between CPU availability checks while jobs are waiting.")
				.defineInRange("check_interval_ticks", CraftingQueueRules.DEFAULT_CHECK_INTERVAL, 1, 200);
		ForgeConfigSpec.DoubleValue energyCost = builder
				.comment("AE energy drawn when the queue starts a waiting crafting job.")
				.defineInRange("dispatch_energy_cost", CraftingQueueRules.DEFAULT_DISPATCH_ENERGY, 0.0, 10_000.0);
		builder.pop();
		CraftingQueueContent.settings = () -> !loaded.getAsBoolean() ? CraftingQueueContent.Settings.DEFAULTS
				: new CraftingQueueContent.Settings(
				maxQueue.get(), checkInterval.get(), energyCost.get());
	}

	private CraftingQueueConfig() {
	}
}
