package com.fiw.synapse.neoforge.clienttest;

import com.fiw.synapse.client.hud.RingHud;

import net.neoforged.fml.ModList;

import snownee.jade.JadeClient;
import snownee.jade.api.theme.IThemeHelper;
import snownee.jade.overlay.OverlayRenderer;

/** Next to Jade: its box shows and stays under the ring's compass. Loaded only then. */
final class JadeBox {
	static void checkIfLoaded(TestClient test) {
		if (ModList.get().isLoaded("jade")) {
			String place = test.client(JadeBox::problem);
			test.check(place.isEmpty(), place);
		}
	}

	private static String problem() {
		var rect = OverlayRenderer.animation.rect;
		int edge = RingHud.lowerEdge(rect.getX(), rect.getRight());
		if (!OverlayRenderer.shown || edge == 0) {
			return "Jade shows " + OverlayRenderer.shown + ", the compass reaches " + edge;
		}
		return rect.getY() >= edge ? "" : "Jade's box at " + rect.getY() + " covers the HUD down to " + edge;
	}

	/** What the box says now, one line each, or nothing while it is hidden. */
	static String lines() {
		var box = JadeClient.tickHandler().rootElement;
		return box == null ? "" : box.getTooltip().getNarration();
	}

	static void checkTheme(TestClient test) {
		test.check(test.client(() -> IThemeHelper.get().getThemes().stream()
				.anyMatch(theme -> theme.mainId().getPath().equals("applied_synapse"))), "no Applied Synapse theme");
	}

	private JadeBox() {
	}
}
