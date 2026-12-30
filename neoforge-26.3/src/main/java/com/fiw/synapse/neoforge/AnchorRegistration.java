package com.fiw.synapse.neoforge;

import com.fiw.synapse.anchor.AnchorCheckerItem;
import com.fiw.synapse.anchor.AnchorContent;

/** Registry entries of the Anchor Checker. */
final class AnchorRegistration {
	static void register() {
		AnchorContent.anchorChecker = Registers.ITEMS.registerItem("anchor_checker", AnchorCheckerItem::new,
				properties -> properties.stacksTo(1));
	}

	private AnchorRegistration() {
	}
}
