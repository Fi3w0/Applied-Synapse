package com.fiw.synapse.client;

import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.renderer.RenderStateShard;
import org.lwjgl.opengl.GL11;
import java.util.OptionalDouble;
import com.mojang.math.Vector3f;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;


/** Lines drawn in the world: bright where they can be seen, dimmer behind blocks (AE2's own render type). */
public final class WorldLines {
	/** Keeps the lines off the faces of the blocks. */
	private static final float GROW = 0.004F;
	/** Our own: Oculus only collects what goes into the game's, and draws it once the camera has turned away. */
	private static final MultiBufferSource.BufferSource BUFFERS = MultiBufferSource.immediate(new BufferBuilder(4096));

	/** Only a subclass sees the states a render type is made of. */
	private static final class Types extends RenderStateShard {
		static final RenderType BEHIND_BLOCKS = RenderType.create("applied_synapse_lines_behind_blocks",
				DefaultVertexFormat.POSITION_COLOR_NORMAL, VertexFormat.Mode.LINES, 256, false, false,
				RenderType.CompositeState.builder()
						.setShaderState(RENDERTYPE_LINES_SHADER)
						.setLineState(new LineStateShard(OptionalDouble.empty()))
						.setLayeringState(VIEW_OFFSET_Z_LAYERING)
						.setTransparencyState(TRANSLUCENT_TRANSPARENCY)
						.setOutputState(ITEM_ENTITY_TARGET)
						.setWriteMaskState(COLOR_WRITE)
						.setCullState(NO_CULL)
						.setDepthTestState(new DepthTestStateShard(">", GL11.GL_GREATER))
						.createCompositeState(false));

		private Types() {
			super("", () -> {
			}, () -> {
			});
		}
	}

	/** Draws the same lines for one pass, in world coordinates. */
	@FunctionalInterface
	public interface Pass {
		void draw(VertexConsumer lines, PoseStack.Pose pose, boolean hidden);
	}

	/** Runs {@code pass} for the hidden and then for the visible lines. Call it after the level is drawn. */
	public static void draw(PoseStack poseStack, Pass pass) {
		Minecraft minecraft = Minecraft.getInstance();
		Vec3 camera = minecraft.gameRenderer.getMainCamera().getPosition();
		poseStack.pushPose();
		poseStack.translate(-camera.x, -camera.y, -camera.z);
		pass(Types.BEHIND_BLOCKS, poseStack.last(), pass, true);
		pass(RenderType.lines(), poseStack.last(), pass, false);
		poseStack.popPose();
	}

	private static void pass(RenderType type, PoseStack.Pose pose, Pass pass,
			boolean hidden) {
		pass.draw(BUFFERS.getBuffer(type), pose, hidden);
		BUFFERS.endBatch(type);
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
		Vector3f normal = new Vector3f(x2 - x1, y2 - y1, z2 - z1);
		normal.normalize();
		lines.vertex(pose.pose(), x1, y1, z1).color(color).normal(pose.normal(), normal.x(), normal.y(), normal.z()).endVertex();
		lines.vertex(pose.pose(), x2, y2, z2).color(color).normal(pose.normal(), normal.x(), normal.y(), normal.z()).endVertex();
	}

	private WorldLines() {
	}
}
