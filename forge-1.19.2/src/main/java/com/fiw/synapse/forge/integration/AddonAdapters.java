package com.fiw.synapse.forge.integration;

import com.fiw.synapse.integration.WirelessLibTerminals;
import java.util.Set;
import java.util.stream.Collectors;

import com.fiw.synapse.security.SecurityContent;

import net.minecraftforge.fml.ModList;
import net.minecraftforge.forgespi.language.IModInfo;

/** What our mod knows about other AE2 add-ons. The two with adapters have no Minecraft 1.19.2 version on Forge. */
public final class AddonAdapters {
	public static void register() {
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
