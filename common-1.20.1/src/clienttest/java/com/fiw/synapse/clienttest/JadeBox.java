package com.fiw.synapse.clienttest;

import com.fiw.synapse.gametest.Loader;
import com.fiw.synapse.client.hud.RingHud;

import snownee.jade.api.theme.IThemeHelper;
import snownee.jade.overlay.OverlayRenderer;

/** Next to Jade: its box shows and stays under the ring's compass. Loaded only then. */
final class JadeBox {
	static void checkIfLoaded(TestClient test) {
		if (Loader.loaded("jade")) {
			String place = test.client(JadeBox::problem);
			test.check(place.isEmpty(), place);
		}
	}

	private static String problem() {
		var rect = snownee.jade.overlay.WailaTickHandler.instance().tooltipRenderer.getRealRect();
		int edge = RingHud.lowerEdge(rect.getX(), rect.getX() + rect.getWidth());
		if (!OverlayRenderer.shown || edge == 0) {
			return "Jade shows " + OverlayRenderer.shown + ", the compass reaches " + edge;
		}
		return rect.getY() >= edge ? "" : "Jade's box at " + rect.getY() + " covers the HUD down to " + edge;
	}

	/** What the box says now, one line each, or nothing while it is hidden. */
	static String lines() {
		var box = snownee.jade.overlay.WailaTickHandler.instance().tooltipRenderer;
		return box == null ? "" : box.getTooltip().getMessage();
	}

	static void checkTheme(TestClient test) {
		test.check(test.client(() -> IThemeHelper.get().getThemes().stream()
				.anyMatch(theme -> theme.id.getPath().equals("applied_synapse"))), "no Applied Synapse theme");
	}

	private JadeBox() {
	}
}
