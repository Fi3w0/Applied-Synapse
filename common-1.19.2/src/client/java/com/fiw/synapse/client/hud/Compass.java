package com.fiw.synapse.client.hud;

import java.util.List;

import com.fiw.synapse.client.hud.draw.HudCanvas;
import com.fiw.synapse.client.hud.draw.HudMesh;
import com.fiw.synapse.client.hud.draw.HudPath;
import com.fiw.synapse.core.ring.Bearing;

import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** The thin compass at the top: directions, waypoints and team marks on a line that bends down a little. */
final class Compass {
	/** Degrees shown to each side of the view direction. */
	private static final double VIEW = 80;
	private static final float DROP = 4;
	private static final int HALF = 72;
	/** Room between the compass and the panes in the upper corners. */
	private static final int CLEAR = 112;
	/** From the top of the compass to its line. */
	private static final int LINE = 15;
	static final int HEIGHT = 22;
	/** The name of a mark under it. */
	static final int NAME_HEIGHT = 10;
	/** Marks this close to the middle show their name, in degrees; wider while the player asks for all. */
	private static final double NAMED = 6;
	private static final double NAMED_ALL = 25;

	record Marker(String name, BlockPos pos, int color) {
	}

	private Compass() {
	}

	/** Half its width; a small window leaves less room beside the panes. */
	static float half(int width) {
		return Mth.clamp(width / 2F - CLEAR, 44, HALF);
	}

	static void draw(HudCanvas canvas, int top, float yaw, Vec3 eye, List<Marker> markers, float light, boolean names) {
		float cx = canvas.width / 2F;
		float half = half(canvas.width);
		float line = top + LINE;
		canvas.fade(light, () -> {
			HudPath path = HudPath.curve(40, t -> cx + half * (2 * t - 1), t -> line + drop(2 * t - 1));
			canvas.mesh().stroke(path, 2.4F, t -> HudMesh.fade(HudPalette.BACK, 0.5F * ends(2 * t - 1)));
			canvas.mesh().stroke(path, 0.8F, t -> HudMesh.fade(HudPalette.HOLO, 0.95F * ends(2 * t - 1)));
			// Clockwise from north, in the player's language.
			String directions = I18n.get("hud.applied_synapse.compass");
			for (int degrees = 0; degrees < 360; degrees += 15) {
				float t = (float) (Bearing.wrap(degrees + 180 - yaw) / VIEW);
				if (Math.abs(t) >= 1) {
					continue;
				}
				float x = cx + half * t;
				float y = line + drop(t);
				if (degrees % 90 != 0) {
					float length = degrees % 45 == 0 ? 3.6F : 2;
					canvas.mesh().line(x, y - length, x, y, 0.8F, HudMesh.fade(HudPalette.HOLO, ends(t)));
				} else if (directions.length() == 4) {
					String letter = directions.substring(degrees / 90, degrees / 90 + 1);
					canvas.fade(ends(t), () -> canvas.center(letter, x, y - 9.5F, 1,
							letter.equals(directions.substring(0, 1)) ? HudPalette.PINK : HudPalette.ICE));
				}
			}
			for (Marker marker : markers) {
				marker(canvas, cx, half, line, (float) (relative(marker, yaw, eye) / VIEW), marker.color());
			}
			canvas.mesh().shape(HudMesh.fade(HudPalette.WHITE, 0.95F), cx - 2.2F, line + 4.4F, cx + 2.2F, line + 4.4F, cx,
					line + 1.6F);
		});
		if (names) {
			name(canvas, top + HEIGHT + 1, yaw, eye, markers);
		}
	}

	private static void marker(HudCanvas canvas, float cx, float half, float line, float t, int color) {
		// A mark behind the player waits, small, at the end of the line.
		boolean behind = Math.abs(t) > 0.94F;
		float at = com.fiw.synapse.Numbers.clamp(t, -0.94F, 0.94F);
		float x = cx + half * at;
		float y = line + drop(at);
		float size = behind ? 1.5F : 2.4F;
		diamond(canvas, x, y, size + 1, HudMesh.fade(HudPalette.BACK, 0.6F));
		diamond(canvas, x, y, size, color);
	}

	private static void diamond(HudCanvas canvas, float x, float y, float size, int color) {
		canvas.mesh().shape(color, x, y - size, x + size, y, x, y + size, x - size, y);
	}

	private static void name(HudCanvas canvas, int y, float yaw, Vec3 eye, List<Marker> markers) {
		Marker nearest = null;
		double nearestAngle = HudSettings.showAll.getAsBoolean() ? NAMED_ALL : NAMED;
		for (Marker marker : markers) {
			double angle = Math.abs(relative(marker, yaw, eye));
			if (angle < nearestAngle) {
				nearestAngle = angle;
				nearest = marker;
			}
		}
		if (nearest != null) {
			int distance = Mth.floor(Math.sqrt(nearest.pos().distToCenterSqr(eye)));
			Component label = Component.translatable("hud.applied_synapse.marker", nearest.name(), distance);
			float room = Math.min(150, canvas.width - 2 * CLEAR);
			float width = Math.min(room, canvas.width(label, 0.8F));
			canvas.fit(label, (canvas.width - width) / 2, y, room, 0.8F, nearest.color());
		}
	}

	private static double relative(Marker marker, float yaw, Vec3 eye) {
		return Bearing.relative(yaw, marker.pos().getX() + 0.5 - eye.x, marker.pos().getZ() + 0.5 - eye.z);
	}

	private static float drop(float t) {
		return DROP * t * t;
	}

	private static float ends(float t) {
		return com.fiw.synapse.Numbers.clamp((1 - Math.abs(t)) * 2.5F, 0, 1);
	}
}
