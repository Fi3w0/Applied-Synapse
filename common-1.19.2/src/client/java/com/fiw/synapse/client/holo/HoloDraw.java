package com.fiw.synapse.client.holo;

import com.fiw.synapse.client.compat.MatrixValues;
import com.fiw.synapse.codec.KeyStacks;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import com.mojang.math.Matrix4f;
import com.mojang.math.Vector3f;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;

import appeng.api.client.AEStackRendering;
import appeng.api.stacks.AEItemKey;

/** Local origin at the lens, +Z towards the user. Reused for one terminal only. */
final class HoloDraw {
	static final float TAU = HoloGeometry.TAU;
	static final int LIGHT = 0xF000F0;
	/** Matches 26.1.2's AREA_OVERLAY_FACE: translucent, unculled, no depth write so items and footer stay unclipped. */
	static final RenderType BEAM = Types.beam();

	/** The letters' layers by the game's own: always fully lit, which shader packs here do not do for text. */
	private static final Map<RenderType, RenderType> LETTERS = new HashMap<>();

	static RenderType letters(RenderType text) {
		// A font file's letters are kept in one colour channel, which only their own shader can read.
		return text.toString().contains("text_intensity") ? text : LETTERS.computeIfAbsent(text, Types::letters);
	}

	/** Only a subclass sees the states a render type is made of. */
	private static final class Types extends RenderStateShard {
		private Types() {
			super("", () -> {
			}, () -> {
			});
		}

		static RenderType letters(RenderType text) {
			return RenderType.create("applied_synapse_holo_letters", DefaultVertexFormat.POSITION_TEX_COLOR,
					VertexFormat.Mode.QUADS, 4096, false, true, RenderType.CompositeState.builder()
							// Set first, so only the shader differs from the game's layer.
							.setTextureState(new EmptyTextureStateShard(text::setupRenderState, text::clearRenderState))
							.setShaderState(new ShaderStateShard(GameRenderer::getPositionTexColorShader))
							.setTransparencyState(TRANSLUCENT_TRANSPARENCY)
							.createCompositeState(false));
		}

		static RenderType beam() {
			return RenderType.create("applied_synapse_holo_beam", DefaultVertexFormat.POSITION_COLOR,
					VertexFormat.Mode.QUADS, 65536, false, false, RenderType.CompositeState.builder()
							.setShaderState(POSITION_COLOR_SHADER)
							.setTransparencyState(TRANSLUCENT_TRANSPARENCY)
							.setTextureState(NO_TEXTURE)
							.setLightmapState(NO_LIGHTMAP)
							.setDepthTestState(LEQUAL_DEPTH_TEST)
							.setWriteMaskState(COLOR_WRITE)
							.setCullState(NO_CULL)
							.createCompositeState(false));
		}
	}

	private final CoreProjection projection;
	final HoloMotion motion;
	private final Vector3f normalScratch = new Vector3f();
	private RenderType[] batchTypes = new RenderType[4];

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

	HoloDraw(CoreProjection projection, HoloMotion motion) {
		this.projection = projection;
		this.motion = motion;
		int slots = motion.keys.length;
		pulse = new float[slots];
		itemX = new float[slots];
		itemY = new float[slots];
		itemZ = new float[slots];
		itemScale = new float[slots];
	}

	void submit(HoloRenderState state, PoseStack pose, MultiBufferSource buffers, float yaw) {
		bright = locked ? 0xffff6659 : 0xff70ffeb;
		tint = locked ? 0x80ff303b : 0x8034dace;
		dim = locked ? 0x30ff3544 : 0x303ae9e2;
		pose.pushPose();
		pose.translate(.5, .375, .5);
		pose.mulPose(Vector3f.YP.rotation(yaw * TAU / 360));
		if (open < 1f) {
			float width = .24f + .76f * open;
			pose.scale(width, open, width);
		}
		projection.contents(this, state, pose, buffers);
		render(pose.last(), buffers.getBuffer(BEAM));
		pose.popPose();
	}

	private void render(PoseStack.Pose pose, VertexConsumer consumer) {
		MatrixValues m = MatrixValues.of(pose.pose());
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
		vertices.vertex(
				m00 * x + m10 * y + m20 * z + m30,
				m01 * x + m11 * y + m21 * z + m31,
				m02 * x + m12 * y + m22 * z + m32)
				.color(color)
				.endVertex();
	}

	void submitItems(PoseStack pose, MultiBufferSource buffers) {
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
						if (batchTypes[b] == type) {
							found = true;
							break;
						}
					}
					if (!found) {
						if (batchCount == batchTypes.length) {
							batchTypes = Arrays.copyOf(batchTypes, batchTypes.length * 2);
						}
						batchTypes[batchCount++] = type;
					}
				}
			} else if (motion.keys[i] != null) {
				itemFallback(pose, buffers, i, x, y, z, size);
			}
		}
		if (batchCount == 0) {
			return;
		}
		PoseStack.Pose last = pose.last();
		Matrix4f m = last.pose();
		for (int b = 0; b < batchCount; b++) {
			RenderType type = batchTypes[b];
			VertexConsumer vc = buffers.getBuffer(type);
			for (int i = 0; i < motion.baked.length; i++) {
				HoloItemMesh baked = motion.baked[i];
				if (baked == null || baked.fallback) {
					continue;
				}
				for (HoloItemMesh.Section section : baked.sections) {
					if (section.renderType() == type) {
						section.emit(last, m, itemX[i], itemY[i], itemZ[i], itemScale[i], flatEdges, vc, normalScratch);
					}
				}
			}
		}
	}

	private void itemFallback(PoseStack pose, MultiBufferSource buffers, int i,
			float x, float y, float z, float size) {
		pose.pushPose();
		pose.translate(x, y, z);
		pose.scale(size, size, size);
		var minecraft = Minecraft.getInstance();
		if (motion.keys[i] instanceof AEItemKey item) {
			pose.last().normal().mul(Vector3f.XP.rotation(-TAU / 8));
			minecraft.getItemRenderer().renderStatic(KeyStacks.of(item), ItemTransforms.TransformType.GUI,
					LIGHT, OverlayTexture.NO_OVERLAY, pose, buffers, i);
		} else {
			AEStackRendering.drawOnBlockFace(pose, buffers, motion.keys[i], 1, LIGHT);
		}
		pose.popPose();
	}

	static int alpha(int color, int alpha) {
		return (color & 0xffffff) | alpha << 24;
	}

	static float sin(double angle) {
		return (float) Math.sin(angle);
	}
}
