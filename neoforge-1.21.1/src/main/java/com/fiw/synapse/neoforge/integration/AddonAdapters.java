package com.fiw.synapse.neoforge.integration;

import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.crafting.cpu.CraftingCpus;
import com.fiw.synapse.scanner.ScannerContent;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.terminal.TerminalContent;

import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.IModInfo;

/** Turns on the adapters for other AE2 add-ons. Each is one class, loaded only next to its mod. */
public final class AddonAdapters {
	public static void register() {
		if (ModList.get().isLoaded("advanced_ae")) {
			CraftingCpus.add(new AdvancedAeCpus());
			ScannerContent.OTHER_PROVIDERS.add(orElse(AdvancedAeProviders::of, device -> null));
			ScannerContent.OTHER_IMPORTS.add(orElse(AdvancedAeImports::of, bus -> null));
		}
		if (ModList.get().isLoaded("extendedae")) {
			TerminalContent.OTHER_EMITTERS.add(orElse(ExtendedAeEmitters::of, part -> null));
			SecurityContent.REMOTE_LINKS.add(orElse(ExtendedAeLinks::of, device -> List.of()));
			SecurityContent.placedPart = orElse(ExtendedAePacks::placedPart, stack -> stack)::apply;
		}
		SecurityContent.ae2Addons = modsBuiltOnAe2();
	}

	/**
	 * The adapter's answer. A build of the add-on that moved what the adapter reads gives the other
	 * answer from then on, with one log line, instead of crashing the game.
	 */
	public static <A, R> Function<A, R> orElse(Function<A, R> adapter, Function<A, R> without) {
		AtomicBoolean broken = new AtomicBoolean();
		return asked -> {
			if (!broken.get()) {
				try {
					return adapter.apply(asked);
				} catch (LinkageError e) {
					if (!broken.getAndSet(true)) {
						AppliedSynapse.LOGGER.warn("An add-on changed, going on without its adapter: {}", e.toString());
					}
				}
			}
			return without.apply(asked);
		};
	}

	private static Set<String> modsBuiltOnAe2() {
		return ModList.get().getMods().stream()
				.filter(mod -> mod.getDependencies().stream().anyMatch(needed -> needed.getModId().equals("ae2")
						&& needed.getType() == IModInfo.DependencyType.REQUIRED))
				.map(IModInfo::getModId).collect(Collectors.toUnmodifiableSet());
	}

	private AddonAdapters() {
	}
}
