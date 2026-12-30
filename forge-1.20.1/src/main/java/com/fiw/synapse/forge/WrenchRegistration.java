package com.fiw.synapse.forge;

import com.fiw.synapse.wrench.SynapseWrenchItem;
import com.fiw.synapse.wrench.WrenchContent;

import net.minecraft.world.item.Item;

/** Registry entry of the Synapse Wrench. */
final class WrenchRegistration {
	static void register() {
		WrenchContent.wrench = Registers.item("synapse_wrench", ForgeSynapseWrenchItem::new,
				SynapseWrenchItem.tool(new Item.Properties()));
	}

	private WrenchRegistration() {
	}
}
