package com.fiw.synapse.client.hud;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.waypoints.PartialTickSupplier;
import net.minecraft.world.waypoints.TrackedWaypoint;

/** Vanilla's locator bar (other players and tracked waypoints) along the experience line over the hotbar. */
final class LocatorDots {
	private static final Identifier UP = Identifier.withDefaultNamespace("hud/locator_bar_arrow_up");
	private static final Identifier DOWN = Identifier.withDefaultNamespace("hud/locator_bar_arrow_down");
	/** Degrees to each side that vanilla's bar covers, and the pixels it covers them with. */
	private static final double VIEW = 60;
	private static final double HALF_WIDTH = 86.5;

	private LocatorDots() {
	}

	static void draw(GuiGraphicsExtractor graphics, Minecraft minecraft, DeltaTracker delta) {
		Entity camera = minecraft.getCameraEntity();
		var waypoints = minecraft.player.connection.getWaypointManager();
		if (camera == null || !waypoints.hasWaypoints()) {
			return;
		}
		var level = camera.level();
		PartialTickSupplier partial = entity -> delta
				.getGameTimeDeltaPartialTick(!level.tickRateManager().isEntityFrozen(entity));
		waypoints.forEachWaypoint(camera, waypoint -> {
			if (waypoint.id().left().map(id -> id.equals(camera.getUUID())).orElse(false)) {
				return;
			}
			double angle = waypoint.yawAngleToCamera(level, minecraft.gameRenderer.mainCamera(), partial);
			if (angle <= -VIEW || angle > VIEW) {
				return;
			}
			var icon = waypoint.icon();
			var sprite = minecraft.gui.hud.getWaypointStyles().get(icon.style)
					.sprite(Mth.sqrt((float) waypoint.distanceSquared(camera)));
			int color = icon.color.orElseGet(() -> waypoint.id().map(
					id -> ARGB.setBrightness(ARGB.color(255, id.hashCode()), 0.9F),
					name -> ARGB.setBrightness(ARGB.color(255, name.hashCode()), 0.9F)));
			int dx = Mth.floor(angle / VIEW * HALF_WIDTH);
			int x = graphics.guiWidth() / 2 + dx;
			// Over the item in hand while the hotbar is closed.
			int y = Math.round(HoloHotbar.edgeY(graphics.guiHeight(), dx) - 8 * (1 - HudMotion.value("bar")));
			graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x - 4, y - 4, 9, 9, color);
			var pitch = waypoint.pitchDirectionToCamera(level, minecraft.gameRenderer, partial);
			if (pitch != TrackedWaypoint.PitchDirection.NONE) {
				boolean down = pitch == TrackedWaypoint.PitchDirection.DOWN;
				graphics.blitSprite(RenderPipelines.GUI_TEXTURED, down ? DOWN : UP, x - 3, down ? y + 4 : y - 8, 7, 5);
			}
		});
	}
}
