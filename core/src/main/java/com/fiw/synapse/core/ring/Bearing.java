package com.fiw.synapse.core.ring;

/** Directions for the HUD compass strip, in Minecraft's yaw convention (0 is south, 90 is west). */
public final class Bearing {
	private Bearing() {
	}

	/** The yaw a player would face to look from the origin along (dx, dz). */
	public static double yawTo(double dx, double dz) {
		return Math.toDegrees(Math.atan2(-dx, dz));
	}

	/** Degrees from the view direction to the target, -180 (inclusive) to 180 (exclusive); negative is left. */
	public static double relative(double viewYaw, double dx, double dz) {
		return wrap(yawTo(dx, dz) - viewYaw);
	}

	/** Any angle brought into -180 (inclusive) to 180 (exclusive). */
	public static double wrap(double degrees) {
		double wrapped = (degrees + 180) % 360;
		if (wrapped < 0) {
			wrapped += 360;
		}
		return wrapped - 180;
	}
}
