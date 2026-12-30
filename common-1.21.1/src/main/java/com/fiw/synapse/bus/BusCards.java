package com.fiw.synapse.bus;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.card.CardContent;
import com.fiw.synapse.card.RegulatorCardItem;
import com.fiw.synapse.filter.FilterContent;
import com.fiw.synapse.filter.KeyRuleFilter;

import net.minecraft.world.item.ItemStack;

import appeng.api.upgrades.IUpgradeInventory;

/**
 * What the cards in a Rule bus say (the Rule Filter and the Regulator Card), read again only after the cards change. A bus without a
 * Rule Filter moves nothing: an empty filter would let an export bus empty the network.
 */
final class BusCards {
	private boolean dirty = true;
	private KeyRuleFilter filter;
	private long regulator = -1;

	void changed() {
		dirty = true;
	}

	/** True when a Rule Filter card is physically installed, independent of admin toggles. */
	boolean hasInstalledFilter(IUpgradeInventory upgrades) {
		refresh(upgrades);
		return filter != null;
	}

	/** The filter of the installed Rule Filter, or null when there is none or it is switched off. */
	KeyRuleFilter filter(IUpgradeInventory upgrades) {
		refresh(upgrades);
		return FeatureToggleManager.isItemEnabled(FilterContent.item.get()) ? filter : null;
	}

	/** N of the installed Regulator Card, or -1 when there is none or it is switched off. */
	long regulator(IUpgradeInventory upgrades) {
		refresh(upgrades);
		return FeatureToggleManager.isItemEnabled(CardContent.regulator.get()) ? regulator : -1;
	}

	private void refresh(IUpgradeInventory upgrades) {
		if (!dirty) {
			return;
		}
		dirty = false;
		filter = null;
		regulator = -1;
		for (ItemStack card : upgrades) {
			if (card.is(CardContent.regulator.get())) {
				regulator = RegulatorCardItem.limit(card);
			}
			KeyRuleFilter found = KeyRuleFilter.of(card);
			if (found != null) {
				filter = found;
			}
		}
	}
}
