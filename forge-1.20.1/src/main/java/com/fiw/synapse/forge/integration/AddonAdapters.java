package com.fiw.synapse.forge.integration;

import com.fiw.synapse.integration.WirelessLibTerminals;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.fiw.synapse.Adapters;
import com.fiw.synapse.crafting.cpu.CraftingCpus;
import com.fiw.synapse.scanner.ScannerContent;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.terminal.TerminalContent;

import net.minecraftforge.fml.ModList;
import net.minecraftforge.forgespi.language.IModInfo;

/** Turns on the adapters for other AE2 add-ons. Each is one class, loaded only next to its mod. */
public final class AddonAdapters {
	public static void register() {
		if (ModList.get().isLoaded("advanced_ae")) {
			CraftingCpus.add(new AdvancedAeCpus());
			ScannerContent.OTHER_PROVIDERS.add(Adapters.orElse(AdvancedAeProviders::of, device -> null));
			ScannerContent.OTHER_IMPORTS.add(Adapters.orElse(AdvancedAeImports::of, bus -> null));
		}
		if (ModList.get().isLoaded("expatternprovider")) {
			TerminalContent.OTHER_EMITTERS.add(Adapters.orElse(ExtendedAeEmitters::of, part -> null));
			SecurityContent.REMOTE_LINKS.add(Adapters.orElse(ExtendedAeLinks::of, device -> List.of()));
			SecurityContent.placedPart = Adapters.orElse(ExtendedAePacks::placedPart, stack -> stack)::apply;
		}
		if (ModList.get().isLoaded("ae2wtlib")) {
			WirelessLibTerminals.register();
		}
		SecurityContent.ae2Addons = modsBuiltOnAe2();
	}

	private static Set<String> modsBuiltOnAe2() {
		return ModList.get().getMods().stream()
				.filter(mod -> mod.getDependencies().stream().anyMatch(needed -> needed.getModId().equals("ae2")
						&& needed.isMandatory()))
				.map(IModInfo::getModId).collect(Collectors.toUnmodifiableSet());
	}

	private AddonAdapters() {
	}
}
