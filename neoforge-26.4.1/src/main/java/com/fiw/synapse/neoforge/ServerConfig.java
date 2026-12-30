package com.fiw.synapse.neoforge;

import com.fiw.synapse.neoforge.ring.PylonRegistration;
import com.fiw.synapse.neoforge.ring.RingConfig;

import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/** The one server config file; each part adds its own section. */
final class ServerConfig {
	static void register(ModContainer container) {
		ModConfigSpec.Builder builder = new ConfigBuilder();
		StockConfig.define(builder);
		RuleBusConfig.define(builder);
		FarmingConfig.define(builder);
		SecurityConfig.define(builder);
		CraftingQueueConfig.define(builder);
		ScannerConfig.define(builder);
		ModConfigSpec[] spec = new ModConfigSpec[1];
		RingConfig.define(builder, () -> spec[0].isLoaded());
		PylonRegistration.define(builder, () -> spec[0].isLoaded());
		spec[0] = builder.build();
		container.registerConfig(ModConfig.Type.SYNCED, spec[0], "applied_synapse-server.toml");
	}

	private ServerConfig() {
	}
}
