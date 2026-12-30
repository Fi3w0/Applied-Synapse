package com.fiw.synapse.client.integration;

import java.util.List;

import com.fiw.synapse.client.WorldLines;
import com.fiw.synapse.client.hud.HudSettings;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * Built-in fallback when no map mod is installed: draws small glowing world-space beacons for
 * ring waypoints (teal), team marks (gold) and active base intrusion alerts (red). Uses AE2's
 * lines-behind-block render type so beacons remain visible through terrain.
 */
public final class WorldBeacons {
	private static final float BEAM_HEIGHT = 24.0F;
	private static final float INTRUSION_HEIGHT = 36.0F;
	private static final float DIAMOND = 0.45F;
	private static final float FRONT_WIDTH = 3.0F;
	private static final float BEHIND_WIDTH = 2.0F;
	private static final int BEHIND_ALPHA = 0x88;

	private WorldBeacons() {
	}

	/** Called during extraction on each world frame. */
	public static void extract(java.util.List<WorldLines.Pass> passes) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.gui.hud.isHidden() || minecraft.level == null || minecraft.player == null) {
			return;
		}
		HudSettings.BeaconsMode mode = HudSettings.current.get().beacons();
		if (mode == HudSettings.BeaconsMode.OFF
				|| (mode == HudSettings.BeaconsMode.AUTO && NetworkMapView.hasMapMod())) {
			return;
		}
		var here = minecraft.level.dimension();
		List<MapPoint> points = MapPoint.current();
		if (!anyIn(points, here)) {
			return;
		}
		passes.add((lines, pose, hidden) -> {
			for (MapPoint point : points) {
				if (!point.dimension().equals(here)) {
					continue;
				}
				beacon(lines, pose, point.pos(), point.intruder() ? INTRUSION_HEIGHT : BEAM_HEIGHT,
						WorldLines.withAlpha(point.rgb(), hidden ? BEHIND_ALPHA : 0xFF),
						(hidden ? BEHIND_WIDTH : FRONT_WIDTH) + (point.intruder() ? 1.0F : 0.0F));
			}
		});
	}

	private static boolean anyIn(List<MapPoint> points, ResourceKey<Level> dimension) {
		for (MapPoint point : points) {
			if (point.dimension().equals(dimension)) {
				return true;
			}
		}
		return false;
	}

	private static void beacon(VertexConsumer lines, PoseStack.Pose pose, BlockPos pos, float height,
			int color, float width) {
		float cx = pos.getX() + 0.5F;
		float baseY = pos.getY() + 0.1F;
		float cz = pos.getZ() + 0.5F;
		// Vertical pillar
		WorldLines.line(lines, pose, cx, baseY, cz, cx, baseY + height, cz, color, width);
		// Small diamond around the marked block
		float midY = baseY + 1.0F;
		WorldLines.line(lines, pose, cx - DIAMOND, midY, cz, cx, midY, cz - DIAMOND, color, width);
		WorldLines.line(lines, pose, cx, midY, cz - DIAMOND, cx + DIAMOND, midY, cz, color, width);
		WorldLines.line(lines, pose, cx + DIAMOND, midY, cz, cx, midY, cz + DIAMOND, color, width);
		WorldLines.line(lines, pose, cx, midY, cz + DIAMOND, cx - DIAMOND, midY, cz, color, width);
	}
}
