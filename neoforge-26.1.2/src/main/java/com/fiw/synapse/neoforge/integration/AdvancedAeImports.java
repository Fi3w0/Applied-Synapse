package com.fiw.synapse.neoforge.integration;

import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.bus.ImportRefusal;
import com.fiw.synapse.scanner.BusChecks;

import net.pedroksl.advanced_ae.api.AAESettings;
import net.pedroksl.advanced_ae.common.parts.AdvancedIOBusPart;
import net.pedroksl.advanced_ae.common.parts.ImportExportBusPart;

import appeng.api.config.YesNo;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.core.definitions.AEItems;
import appeng.parts.automation.IOBusPart;

/**
 * Advanced AE's Import Export Bus and Advanced IO Bus for the Network Scanner. Their filter is what they
 * export, so they import everything else. Their code turns that around for an Inverter Card, which 26.1.2's
 * buses do not take yet.
 */
final class AdvancedAeImports {
	@Nullable
	static Supplier<ImportRefusal.Spare> of(IOBusPart bus) {
		boolean regulates = bus instanceof AdvancedIOBusPart
				&& bus.getConfigManager().getSetting(AAESettings.REGULATE_STOCK) == YesNo.YES;
		if (!(bus instanceof AdvancedIOBusPart || bus instanceof ImportExportBusPart)) {
			return null;
		}
		return () -> {
			var listed = BusChecks.listed(bus);
			boolean inverted = bus.isUpgradedWith(AEItems.INVERTER_CARD);
			return (key, present) -> {
				if (listed.isEmpty() || listed.isListed(key) == inverted) {
					return present;
				}
				return regulates ? surplus(bus, key, present) : 0;
			};
		};
	}

	/** The Advanced IO Bus also takes back what is over the amount it keeps in stock. */
	private static long surplus(IOBusPart bus, AEKey key, long present) {
		for (int slot = 0; slot < bus.getConfig().size(); slot++) {
			GenericStack kept = bus.getConfig().getStack(slot);
			if (kept != null && kept.what().equals(key)) {
				return Math.max(0, present - kept.amount());
			}
		}
		return 0;
	}

	private AdvancedAeImports() {
	}
}
