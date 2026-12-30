package com.fiw.synapse.forge;

import com.fiw.synapse.grid.WrenchDismantle;

import net.minecraft.world.InteractionResult;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

/** Hands right-clicks on blocks to {@link WrenchDismantle}, as AE2 does for its own blocks. */
final class WrenchEvents {
	static void register() {
		MinecraftForge.EVENT_BUS.addListener(WrenchEvents::rightClick);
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
