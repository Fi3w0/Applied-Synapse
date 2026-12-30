package com.fiw.synapse.clienttest;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Matrix4f;

import com.mojang.math.Vector4f;

/** Where a pose puts points on the screen: the place of its corner and of its two sides. */
record FlatPose(float x, float y, float acrossX, float acrossY, float downX, float downY) {
	/** Container screens move their corner in the game's own pose, so both count. */
	static FlatPose of(Matrix4f pose) {
		Vector4f corner = point(pose, 0, 0);
		Vector4f across = point(pose, 1, 0);
		Vector4f down = point(pose, 0, 1);
		return new FlatPose(corner.x(), corner.y(), across.x() - corner.x(), across.y() - corner.y(),
				down.x() - corner.x(), down.y() - corner.y());
	}

	private static Vector4f point(Matrix4f pose, float x, float y) {
		Vector4f at = new Vector4f(x, y, 0, 1);
		at.transform(pose);
		at.transform(RenderSystem.getModelViewMatrix());
		return at;
	}

	Vector2f transformPosition(float px, float py) {
		return new Vector2f(x + px * acrossX + py * downX, y + px * acrossY + py * downY);
	}
}
