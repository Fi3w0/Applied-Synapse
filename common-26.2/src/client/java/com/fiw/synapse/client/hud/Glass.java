package com.fiw.synapse.client.hud;

import com.fiw.synapse.client.hud.draw.HudCanvas;
import com.fiw.synapse.client.hud.draw.HudMesh;
import com.fiw.synapse.client.hud.draw.HudPath;

/** The leaning panes of the hologram: tinted glass with scan lines and two bright corners. */
final class Glass {
	private Glass() {
	}

	/** A pane of the network numbers; {@code content} draws from its upper left corner. */
	static void pane(HudCanvas canvas, float x, float y, float width, float height, float slope, float shown,
			Runnable content) {
		canvas.fade(shown, () -> canvas.lean(x, y, slope, () -> {
			canvas.mesh().gradient(0, 0, width, height, HudMesh.fade(HudPalette.BACK, 0.36F),
					HudMesh.fade(HudPalette.BACK, 0.36F));
			canvas.mesh().gradient(0, 0, width, height, HudMesh.fade(HudPalette.HOLO, 0.28F),
					HudMesh.fade(HudPalette.HOLO, 0.07F));
			scan(canvas, width, height, 0.09F);
			float corner = Math.min(7, height / 2.4F);
			corners(canvas, width, height, corner, corner);
			content.run();
		}));
	}

	/** The clearer glass behind health and food, without what stands on it. */
	static void vital(HudCanvas canvas, float width, float height) {
		canvas.mesh().gradient(0, 0, width, height, HudMesh.fade(HudPalette.HOLO, 0.26F),
				HudMesh.fade(HudPalette.HOLO, 0.05F));
		scan(canvas, width, height, 0.1F);
		corners(canvas, width, height, 10, 8);
	}

	private static void scan(HudCanvas canvas, float width, float height, float light) {
		for (int y = 2; y < height - 0.5F; y += 3) {
			canvas.rect(0, y, width, 0.7F, HudMesh.fade(HudPalette.HOLO, light));
		}
	}

	private static void corners(HudCanvas canvas, float width, float height, float across, float down) {
		int color = HudMesh.fade(HudPalette.WHITE, 0.82F);
		canvas.mesh().stroke(HudPath.line(0, down, 0, 0, across, 0), 1, color);
		canvas.mesh().stroke(HudPath.line(width - across, height, width, height, width, height - down), 1, color);
	}

	/** What is left of a closed pane: one leaning line, filled up to {@code share}. */
	static void line(HudCanvas canvas, float x, float y, float width, float slope, float share, int color,
			float shown) {
		canvas.fade(shown, () -> canvas.lean(x, y, slope, () -> {
			canvas.rect(0, -0.8F, width, 3.2F, HudMesh.fade(HudPalette.BACK, 0.4F));
			canvas.rect(0, 0, width, 1.6F, HudMesh.fade(HudPalette.HOLO, 0.2F));
			canvas.rect(0, 0, width * share, 1.6F, HudMesh.fade(color, 0.9F));
		}));
	}
}
