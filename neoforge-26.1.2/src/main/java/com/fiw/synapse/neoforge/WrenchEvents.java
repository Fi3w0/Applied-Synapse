package com.fiw.synapse.neoforge;

import com.fiw.synapse.grid.WrenchDismantle;

import net.minecraft.world.InteractionResult;

import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Hands right-clicks on blocks to {@link WrenchDismantle}, as AE2 does for its own blocks. */
final class WrenchEvents {
	static void register() {
		NeoForge.EVENT_BUS.addListener(WrenchEvents::rightClick);
	}

	private static void rightClick(PlayerInteractEvent.RightClickBlock event) {
		InteractionResult result = WrenchDismantle.use(event.getEntity(), event.getLevel(), event.getHand(),
				event.getPos());
		if (result != InteractionResult.PASS) {
			event.setCanceled(true);
			event.setCancellationResult(result);
		}
	}

	private WrenchEvents() {
	}
}
