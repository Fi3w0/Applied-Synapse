package com.fiw.synapse.client;

import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.phys.Vec3;

import appeng.client.render.AERenderTypes;

/** Lines drawn in the world: bright where they can be seen, dimmer behind blocks (AE2's own render type). */
public final class WorldLines {
	/** Keeps the lines off the faces of the blocks. */
	private static final float GROW = 0.004F;

	/** Draws the same lines for one pass, in world coordinates. */
	@FunctionalInterface
	public interface Pass {
		void draw(VertexConsumer lines, PoseStack.Pose pose, boolean hidden);
	}

	/** Submit both passes with the camera position captured during extraction. */
	public static void draw(PoseStack stack, SubmitNodeCollector collector, Vec3 camera, Pass pass) {
		stack.pushPose();
		stack.translate(-camera.x, -camera.y, -camera.z);
		collector.submitCustomGeometry(stack, AERenderTypes.LINES_BEHIND_BLOCK,
				(pose, lines) -> pass.draw(lines, pose, true));
		collector.submitCustomGeometry(stack, RenderTypes.lines(),
				(pose, lines) -> pass.draw(lines, pose, false));
		stack.popPose();
	}

	/** {@code rgb} with another opacity, from 0 to 255. */
	public static int withAlpha(int rgb, int alpha) {
		return alpha << 24 | rgb & 0xFFFFFF;
	}

	/** Both corners are blocks inside the box; crossed adds a cross on the top and bottom. */
	public static void box(VertexConsumer lines, PoseStack.Pose pose, int minX, int minY, int minZ, int maxX,
			int maxY, int maxZ, boolean crossed, int color, float width) {
		float x1 = minX - GROW;
		float y1 = minY - GROW;
		float z1 = minZ - GROW;
		float x2 = maxX + 1 + GROW;
		float y2 = maxY + 1 + GROW;
		float z2 = maxZ + 1 + GROW;
		for (float y : new float[] { y1, y2 }) {
			line(lines, pose, x1, y, z1, x2, y, z1, color, width);
			line(lines, pose, x2, y, z1, x2, y, z2, color, width);
			line(lines, pose, x2, y, z2, x1, y, z2, color, width);
			line(lines, pose, x1, y, z2, x1, y, z1, color, width);
			if (crossed) {
				line(lines, pose, x1, y, z1, x2, y, z2, color, width);
				line(lines, pose, x2, y, z1, x1, y, z2, color, width);
			}
		}
		line(lines, pose, x1, y1, z1, x1, y2, z1, color, width);
		line(lines, pose, x2, y1, z1, x2, y2, z1, color, width);
		line(lines, pose, x2, y1, z2, x2, y2, z2, color, width);
		line(lines, pose, x1, y1, z2, x1, y2, z2, color, width);
	}

	public static void line(VertexConsumer lines, PoseStack.Pose pose, float x1, float y1, float z1, float x2,
			float y2, float z2, int color, float width) {
		Vector3f normal = new Vector3f(x2 - x1, y2 - y1, z2 - z1).normalize();
		lines.addVertex(pose, x1, y1, z1).setColor(color).setNormal(pose, normal).setLineWidth(width);
		lines.addVertex(pose, x2, y2, z2).setColor(color).setNormal(pose, normal).setLineWidth(width);
	}

	private WorldLines() {
	}
}
