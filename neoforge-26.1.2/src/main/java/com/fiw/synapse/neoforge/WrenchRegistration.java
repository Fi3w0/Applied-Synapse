package com.fiw.synapse.neoforge;

import com.fiw.synapse.wrench.SynapseWrenchItem;
import com.fiw.synapse.wrench.WrenchContent;

/** Registry entry of the Synapse Wrench. */
final class WrenchRegistration {
	static void register() {
		WrenchContent.wrench = Registers.ITEMS.registerItem("synapse_wrench", NeoForgeWrenchItem::new, SynapseWrenchItem::tool);
	}

	private WrenchRegistration() {
	}
}
