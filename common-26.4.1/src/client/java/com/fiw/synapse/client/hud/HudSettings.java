package com.fiw.synapse.client.hud;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Client settings of the HUD. The loader fills {@link #current} from its client config.
 *
 * @param replaceVanilla whether a worn ring swaps the vanilla bars, hotbar and crosshair for the visor
 * @param popups  whether notices pop up
 * @param panels  where the network and supply numbers show
 * @param compass whether the compass with waypoints and team marks shows
 * @param beacons when built-in world beacons show (AUTO hides them when FTB Chunks or JourneyMap is present)
 */
public record HudSettings(boolean replaceVanilla, boolean popups, Panels panels, boolean compass,
		BeaconsMode beacons) {
	public static final HudSettings DEFAULT = new HudSettings(true, true, Panels.CORNERS, true, BeaconsMode.AUTO);
	public static Supplier<HudSettings> current = () -> DEFAULT;
	/** Save one setting, for the keys that switch them. */
	public static Consumer<Boolean> saveReplaceVanilla = value -> {
	};
	public static Consumer<Panels> savePanels = value -> {
	};
	/** Whether the player holds the key that shows every part of the HUD. */
	public static BooleanSupplier showAll = () -> false;
	/** Whether the food pane also shows saturation and what the held food restores, as AppleSkin does on vanilla's bar. */
	public static boolean foodDetails;

	public enum Panels {
		/** Two leaning panes in the upper corners. */
		CORNERS,
		/** Two strips over the health and food panes. */
		BOTTOM;

		public Panels other() {
			return this == CORNERS ? BOTTOM : CORNERS;
		}
	}

	public enum BeaconsMode {
		AUTO,
		ALWAYS,
		OFF
	}
}
