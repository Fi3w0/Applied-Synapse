package com.fiw.synapse.client.holo;

import java.util.Arrays;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.pipeline.variant.DebugPrimitiveRenderPipelineVariant;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;

/** Local origin at the lens, +Z towards the user. Reused for one terminal only. */
final class HoloDraw implements SubmitNodeCollector.CustomGeometryRenderer {
	static final float TAU = HoloGeometry.TAU;
	static final int LIGHT = 0xF000F0;
	// Unsorted debug-quads layer: preserves draw order for layered flat elements (like the lockdown keyhole)
	// while sharing vanilla's POSITION_COLOR pipeline so Iris shaders render it cleanly.
	private static final RenderType HOLO_QUADS = RenderType.create("synapse_holo",
			RenderSetup.builder(stage -> RenderPipelines.debugPrimitive(
					new RenderPipelines.DebugPrimitiveParameters(DebugPrimitiveRenderPipelineVariant.QUADS, stage)))
					.createRenderSetup());

	private final CoreProjection projection;
	final HoloMotion motion;
	private final Quaternionf rotation = new Quaternionf();
	private final Vector3f normalScratch = new Vector3f();
	private ItemBatch[] batches = { new ItemBatch(), new ItemBatch() };

	final float[] pulse;
	final float[] itemX;
	final float[] itemY;
	final float[] itemZ;
	final float[] itemScale;
	float time, open, flash;
	boolean far, flatEdges, locked;
	int bright, tint, dim;

	private VertexConsumer vertices;
	private float m00, m01, m02, m10, m11, m12, m20, m21, m22, m30, m31, m32;
	private float nx, ny, nz;

	HoloDraw(CoreProjection projection, HoloMotion motion) {
		this.projection = projection;
		this.motion = motion;
		int slots = motion.models.length;
		pulse = new float[slots];
		itemX = new float[slots];
		itemY = new float[slots];
		itemZ = new float[slots];
		itemScale = new float[slots];
	}

	void submit(HoloRenderState state, PoseStack pose, SubmitNodeCollector nodes, float yaw) {
		bright = locked ? 0xffff6659 : 0xff70ffeb;
		tint = locked ? 0x80ff303b : 0x8034dace;
		dim = locked ? 0x30ff3544 : 0x303ae9e2;
		pose.pushPose();
		pose.translate(.5, .375, .5);
		pose.rotate(rotation.rotationY(yaw * TAU / 360));
		if (open < 1f) {
			float width = .24f + .76f * open;
			pose.scale(width, open, width);
		}
		nodes.submitCustomGeometry(pose, HOLO_QUADS, this);
		projection.contents(this, state, pose, nodes);
		pose.popPose();
	}

	@Override
	public void render(PoseStack.Pose pose, VertexConsumer consumer) {
		Matrix4f m = pose.pose();
		m00 = m.m00();
		m01 = m.m01();
		m02 = m.m02();
		m10 = m.m10();
		m11 = m.m11();
		m12 = m.m12();
		m20 = m.m20();
		m21 = m.m21();
		m22 = m.m22();
		m30 = m.m30();
		m31 = m.m31();
		m32 = m.m32();
		pose.transformNormal(0, 0, 1, normalScratch);
		nx = normalScratch.x;
		ny = normalScratch.y;
		nz = normalScratch.z;
		vertices = consumer;

		HoloGeometry.Lod lod = far ? HoloGeometry.FAR : HoloGeometry.NEAR;
		emitRays(lod.rays(), alpha(bright, 64 + (int) (flash * 6)), alpha(tint, 0));
		emitQuads(lod.bright(), bright);
		emitQuads(lod.tint(), tint);
		if (!far) {
			particles();
		}
		float y = .35f + .6f * (time % 72 / 72);
		rect(-.36f, y, .36f, y + .007f, .16f, dim);
		if (locked) {
			emitQuads(HoloGeometry.LOCK_BRIGHT, bright);
			emitQuads(HoloGeometry.LOCK_DARK, 0xff471328);
		} else {
			projection.crystal(this);
		}
		vertices = null;
	}

	private void particles() {
		float base = time * .017f;
		float[] offsets = HoloGeometry.PARTICLE_OFFSET;
		float[] phases = HoloGeometry.PARTICLE_PHASE;
		float[] zs = HoloGeometry.PARTICLE_Z;
		for (int i = 0; i < HoloGeometry.PARTICLES; i++) {
			float f = (base + offsets[i]) % 1;
			float x = Mth.cos(phases[i] + f) * (.08f + f * .2f);
			float y = .025f + f * .3f;
			float r = .006f * Mth.sin(f * (float) Math.PI);
			rect(x - r, y - r, x + r, y + r, zs[i], bright);
		}
	}

	private void emitRays(float[] data, int baseColor, int tipColor) {
		for (int i = 0; i < data.length; i += 12) {
			point(data[i], data[i + 1], data[i + 2], baseColor);
			point(data[i + 3], data[i + 4], data[i + 5], baseColor);
			point(data[i + 6], data[i + 7], data[i + 8], tipColor);
			point(data[i + 9], data[i + 10], data[i + 11], tipColor);
		}
	}

	private void emitQuads(float[] data, int color) {
		for (int i = 0; i < data.length; i += 3) {
			point(data[i], data[i + 1], data[i + 2], color);
		}
	}

	void rect(float x, float y, float right, float top, float z, int color) {
		point(x, y, z, color);
		point(right, y, z, color);
		point(right, top, z, color);
		point(x, top, z, color);
	}

	void line(float x, float y, float z, float u, float v, float depth, float w, int color) {
		float du = u - x, dv = v - y;
		float dx, dy;
		if (dv == 0) {
			dx = 0;
			dy = du >= 0 ? w : -w;
		} else {
			float inv = w / (float) Math.sqrt(du * du + dv * dv);
			dx = dv * inv;
			dy = du * inv;
		}
		point(x - dx, y + dy, z, color);
		point(x + dx, y - dy, z, color);
		point(u + dx, v - dy, depth, color);
		point(u - dx, v + dy, depth, color);
	}

	void point(float x, float y, float z, int color) {
		vertices.addVertex(
				m00 * x + m10 * y + m20 * z + m30,
				m01 * x + m11 * y + m21 * z + m31,
				m02 * x + m12 * y + m22 * z + m32)
				.setColor(color);
	}

	void submitItems(PoseStack pose, SubmitNodeCollector nodes) {
		float angle = time * .015f;
		float cosA = Mth.cos(angle);
		float sinA = Mth.sin(angle);
		int batchCount = 0;
		for (int i = 0; i < pulse.length; i++) {
			float c = HoloGeometry.ORBIT_COS[i] * cosA - HoloGeometry.ORBIT_SIN[i] * sinA;
			float s = HoloGeometry.ORBIT_SIN[i] * cosA + HoloGeometry.ORBIT_COS[i] * sinA;
			float x = .316f * c;
			float y = HoloGeometry.CORE_Y + .285f * s;
			float z = .14f * s;
			float size = .158f * pulse[i];
			itemX[i] = x;
			itemY[i] = y;
			itemZ[i] = z;
			itemScale[i] = size;

			HoloItemMesh baked = motion.baked[i];
			if (baked != null && !baked.fallback) {
				for (HoloItemMesh.Section section : baked.sections) {
					RenderType type = section.renderType();
					boolean found = false;
					for (int b = 0; b < batchCount; b++) {
						if (batches[b].type == type) {
							found = true;
							break;
						}
					}
					if (!found) {
						if (batchCount == batches.length) {
							int old = batches.length;
							batches = Arrays.copyOf(batches, old * 2);
							for (int k = old; k < batches.length; k++) {
								batches[k] = new ItemBatch();
							}
						}
						batches[batchCount++].type = type;
					}
				}
			} else if (!motion.models[i].isEmpty() || !motion.other[i].isEmpty()) {
				itemFallback(pose, nodes, i, x, y, z, size);
			}
		}
		for (int b = 0; b < batchCount; b++) {
			ItemBatch batch = batches[b];
			if (batch.type.hasBlending()) {
				nodes.order(-1).submitCustomGeometry(pose, batch.type, batch);
			} else {
				nodes.submitCustomGeometry(pose, batch.type, batch);
			}
		}
	}

	private void itemFallback(PoseStack pose, SubmitNodeCollector nodes, int i,
			float x, float y, float z, float size) {
		pose.pushPose();
		pose.translate(x, y, z);
		pose.scale(size, size, size);
		if (!motion.models[i].isEmpty()) {
			pose.last().normal().rotateX(-TAU / 8);
			motion.models[i].submit(pose, nodes, LIGHT, OverlayTexture.NO_OVERLAY, 0);
		} else {
			motion.other[i].submit(pose, nodes, LIGHT);
		}
		pose.popPose();
	}

	static int alpha(int color, int alpha) {
		return (color & 0xffffff) | alpha << 24;
	}

	static float sin(double angle) {
		return (float) Math.sin(angle);
	}

	private final class ItemBatch implements SubmitNodeCollector.CustomGeometryRenderer {
		RenderType type;

		@Override
		public void render(PoseStack.Pose pose, VertexConsumer vc) {
			Matrix4f m = pose.pose();
			for (int i = 0; i < motion.baked.length; i++) {
				HoloItemMesh baked = motion.baked[i];
				if (baked == null || baked.fallback) {
					continue;
				}
				for (HoloItemMesh.Section section : baked.sections) {
					if (section.renderType() == type) {
						section.emit(pose, m, itemX[i], itemY[i], itemZ[i], itemScale[i], flatEdges, vc, normalScratch);
					}
				}
			}
		}
	}
}
