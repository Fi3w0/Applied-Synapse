package com.fiw.synapse.config;

import java.util.function.BooleanSupplier;

import net.minecraftforge.common.ForgeConfigSpec;

/** The one server config file; each part adds its own section. */
public final class ServerConfig {
	public static ForgeConfigSpec define() {
		ForgeConfigSpec.Builder builder = new ConfigBuilder();
		// Without a world there are no server settings, and the game builds tooltips in the main menu too.
		ForgeConfigSpec[] spec = new ForgeConfigSpec[1];
		BooleanSupplier loaded = () -> spec[0].isLoaded();
		StockConfig.define(builder, loaded);
		RuleBusConfig.define(builder, loaded);
		FarmingConfig.define(builder, loaded);
		SecurityConfig.define(builder, loaded);
		CraftingQueueConfig.define(builder, loaded);
		ScannerConfig.define(builder);
		RingConfig.define(builder, loaded);
		PylonConfig.define(builder, loaded);
		spec[0] = builder.build();
		return spec[0];
	}

	private ServerConfig() {
	}
}
