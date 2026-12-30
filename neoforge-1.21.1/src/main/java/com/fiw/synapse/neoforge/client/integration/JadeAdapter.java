package com.fiw.synapse.neoforge.client.integration;

import com.fiw.synapse.client.hud.RingHud;

import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

/**
 * Keeps Jade's box clear of the ring's HUD, the only class that touches Jade. Both like the upper
 * edge of the screen; Jade finds this class by its annotation. What Jade shows about our blocks
 * goes through AE2's tooltip API instead.
 */
@WailaPlugin
public final class JadeAdapter implements IWailaPlugin {
	@Override
	public void registerClient(IWailaClientRegistration registration) {
		registration.addBeforeRenderCallback((box, animation, graphics, accessor) -> {
			var rect = animation.rect;
			int edge = RingHud.lowerEdge(rect.getX(), rect.getX() + rect.getWidth());
			// Only this frame's place: Jade works out the next one from its own settings again.
			if (rect.getY() < edge) {
				rect.setY(edge);
			}
			return false;
		});
	}
}
