package com.fiw.synapse.fabric.integration;

import com.fiw.synapse.integration.WirelessLibTerminals;
import java.util.List;
import java.util.stream.Collectors;

import com.fiw.synapse.Adapters;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.terminal.TerminalContent;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.metadata.ModDependency;

/** What our mod knows about other AE2 add-ons on Fabric. */
public final class AddonAdapters {
	public static void register() {
		if (FabricLoader.getInstance().isModLoaded("extendedae")) {
			TerminalContent.OTHER_EMITTERS.add(Adapters.orElse(ExtendedAeEmitters::of, part -> null));
			SecurityContent.REMOTE_LINKS.add(Adapters.orElse(ExtendedAeLinks::of, device -> List.of()));
		}
		if (FabricLoader.getInstance().isModLoaded("ae2wtlib")) {
			WirelessLibTerminals.register();
		}
		SecurityContent.ae2Addons = FabricLoader.getInstance().getAllMods().stream()
				.filter(mod -> mod.getMetadata().getDependencies().stream()
						.anyMatch(needed -> needed.getKind() == ModDependency.Kind.DEPENDS && needed.getModId().equals("ae2")))
				.map(mod -> mod.getMetadata().getId()).collect(Collectors.toUnmodifiableSet());
	}

	private AddonAdapters() {
	}
}
