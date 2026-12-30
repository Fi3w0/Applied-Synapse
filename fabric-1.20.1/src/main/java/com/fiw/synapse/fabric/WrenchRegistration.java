package com.fiw.synapse.fabric;

import com.fiw.synapse.wrench.SynapseWrenchItem;
import com.fiw.synapse.wrench.WrenchContent;
import com.fiw.synapse.grid.WrenchDismantle;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;

import net.minecraft.world.item.Item;

/** Registry entry of the Synapse Wrench, and its right-clicks on blocks, as AE2 has them for its own. */
final class WrenchRegistration {
	static void register() {
		WrenchContent.wrench = Registers.item("synapse_wrench", SynapseWrenchItem::new,
				SynapseWrenchItem.tool(new Item.Properties()));
		UseBlockCallback.EVENT.register(Guards.LAST, (player, level, hand, hit) -> WrenchDismantle.use(player,
				level, hand, hit.getBlockPos()));
	}

	private WrenchRegistration() {
	}
}
