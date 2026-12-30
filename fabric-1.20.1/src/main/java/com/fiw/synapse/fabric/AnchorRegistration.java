package com.fiw.synapse.fabric;

import net.minecraft.world.item.Item;
import com.fiw.synapse.anchor.AnchorCheckerItem;
import com.fiw.synapse.anchor.AnchorContent;

/** Registry entries of the Anchor Checker. */
final class AnchorRegistration {
	static void register() {
		AnchorContent.anchorChecker = Registers.item("anchor_checker", AnchorCheckerItem::new,
				new Item.Properties().stacksTo(1));
	}

	private AnchorRegistration() {
	}
}
