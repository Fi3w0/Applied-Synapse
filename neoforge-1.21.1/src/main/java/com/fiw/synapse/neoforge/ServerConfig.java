package com.fiw.synapse.neoforge;

import java.util.function.BooleanSupplier;

import com.fiw.synapse.neoforge.ring.PylonRegistration;
import com.fiw.synapse.neoforge.ring.RingConfig;

import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/** The one server config file; each part adds its own section. */
final class ServerConfig {
	static void register(ModContainer container) {
		ModConfigSpec.Builder builder = new ConfigBuilder();
		// Without a world there are no server settings, but tooltips may still be asked for.
		ModConfigSpec[] spec = new ModConfigSpec[1];
		BooleanSupplier loaded = () -> spec[0].isLoaded();
		StockConfig.define(builder, loaded);
		RuleBusConfig.define(builder, loaded);
		FarmingConfig.define(builder, loaded);
		SecurityConfig.define(builder, loaded);
		CraftingQueueConfig.define(builder, loaded);
		ScannerConfig.define(builder);
		RingConfig.define(builder, loaded);
		PylonRegistration.define(builder, loaded);
		spec[0] = builder.build();
		container.registerConfig(ModConfig.Type.SERVER, spec[0]);
	}

	private ServerConfig() {
	}
}
