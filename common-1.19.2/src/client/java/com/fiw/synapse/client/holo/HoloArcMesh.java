package com.fiw.synapse.client.holo;

import com.mojang.math.Vector3f;
import com.fiw.synapse.client.compat.MatrixValues;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.mojang.math.Matrix4f;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.locale.Language;
import net.minecraft.util.FormattedCharSequence;

/**
 * A curved arc of hologram lettering baked once through {@link Font#drawInBatch} into local-space
 * glyph quads. Replaying each section directly avoids per-letter {@code drawInBatch} and font
 * lookup work every frame.
 */
final class HoloArcMesh {
	private final Section[] sections;
	private final Language language;
	private final BakedModel missingModel;
	private final int glyphs;
	private final FormattedCharSequence text;
	private final int color;

	private HoloArcMesh(Section[] sections, Language language, BakedModel missingModel, int glyphs,
			FormattedCharSequence text, int color) {
		this.sections = sections;
		this.language = language;
		this.missingModel = missingModel;
		this.glyphs = glyphs;
		this.text = text;
		this.color = color;
	}

	boolean matches(FormattedCharSequence text, int color, Language language, BakedModel missingModel, int glyphs) {
		return this.text == text && this.color == color && this.language == language
				&& this.missingModel == missingModel && this.glyphs == glyphs;
	}

	void render(PoseStack.Pose pose, MultiBufferSource buffers) {
		if (sections.length == 0) {
			return;
		}
		Matrix4f m = pose.pose();
		for (Section section : sections) {
			section.render(m, buffers.getBuffer(section.renderType));
		}
	}

	static HoloArcMesh bake(FormattedCharSequence text, int width, int side, int color,
			Language language, BakedModel missingModel, int glyphs) {
		Font font = Minecraft.getInstance().font;
		var letters = new ArrayList<FormattedCharSequence>();
		text.accept((index, style, code) -> letters.add(FormattedCharSequence.codepoint(code, style)));
		float scale = Math.min(.0105f, .62f / Math.max(1, width));
		float offset = -width * .5f;
		var capture = new CaptureSource();
		var matrix = new Matrix4f();
		for (int i = 0; i < letters.size(); i++) {
			var letter = letters.get(i);
			int w = font.width(letter);
			float a = (offset + w * .5f) * scale / .55f;
			matrix.setIdentity();
			matrix.multiply(Matrix4f.createTranslateMatrix(.55f * (float) Math.sin(a),
					HoloGeometry.CORE_Y + side * (.55f * (float) Math.cos(a) - .10f), 0));
			matrix.multiply(Vector3f.ZP.rotation(-side * a));
			matrix.multiply(Matrix4f.createScaleMatrix(scale, -scale, scale));
			font.drawInBatch(letter, -w * .5f, -4, color, true, matrix, capture,
					false, 0, HoloDraw.LIGHT);
			offset += w;
		}
		Section[] built = new Section[capture.sections.size()];
		int idx = 0;
		for (var entry : capture.sections.entrySet()) {
			built[idx++] = CaptureSource.read(entry.getKey(), entry.getValue());
		}
		return new HoloArcMesh(built, language, missingModel, glyphs, text, color);
	}

	private static final class Section {
		final RenderType renderType;
		/** A layer that is lit by the map; the others take no light at all. */
		private final boolean lit;
		private final float[] pos;
		private final float[] uv;
		private final int[] color;
		private final int[] light;
		private final int count;

		Section(RenderType renderType, float[] pos, float[] uv, int[] color, int[] light, int count) {
			this.renderType = renderType;
			this.lit = renderType.format() == DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP;
			this.pos = pos;
			this.uv = uv;
			this.color = color;
			this.light = light;
			this.count = count;
		}

		void render(Matrix4f matrix, VertexConsumer vc) {
			MatrixValues m = MatrixValues.of(matrix);
			float m00 = m.m00(), m01 = m.m01(), m02 = m.m02();
			float m10 = m.m10(), m11 = m.m11(), m12 = m.m12();
			float m20 = m.m20(), m21 = m.m21(), m22 = m.m22();
			float m30 = m.m30(), m31 = m.m31(), m32 = m.m32();
			for (int i = 0, p = 0, t = 0; i < count; i++, p += 3, t += 2) {
				float x = pos[p], y = pos[p + 1], z = pos[p + 2];
				vc.vertex(
						m00 * x + m10 * y + m20 * z + m30,
						m01 * x + m11 * y + m21 * z + m31,
						m02 * x + m12 * y + m22 * z + m32);
				if (lit) {
					vc.color(color[i]).uv(uv[t], uv[t + 1]).uv2(light[i]).endVertex();
				} else {
					vc.uv(uv[t], uv[t + 1]).color(color[i]).endVertex();
				}
			}
		}
	}

	/**
	 * Takes the letters in real buffers and reads them back: Sodium's text drawing accepts no other kind.
	 * The buffers hold memory of their own that is never given back, so all letterings share them.
	 */
	private static final class CaptureSource implements MultiBufferSource {
		private static final List<BufferBuilder> SHARED = new ArrayList<>();
		/** Position, colour, texture and light, the first of a vertex; shader mods add theirs behind. */
		private static final int COLOR = 12;
		private static final int UV = 16;
		private static final int LIGHT = 24;

		final Map<RenderType, BufferBuilder> sections = new LinkedHashMap<>();

		@Override
		public VertexConsumer getBuffer(RenderType renderType) {
			return sections.computeIfAbsent(renderType, type -> {
				if (SHARED.size() == sections.size()) {
					SHARED.add(new BufferBuilder(4096));
				}
				BufferBuilder buffer = SHARED.get(sections.size());
				buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP);
				return buffer;
			});
		}

		static Section read(RenderType renderType, BufferBuilder buffer) {
			var drawn = buffer.end();
			try {
				ByteBuffer data = drawn.vertexBuffer().order(ByteOrder.nativeOrder());
				int size = drawn.drawState().format().getVertexSize();
				int count = drawn.drawState().vertexCount();
				float[] pos = new float[count * 3];
				float[] uv = new float[count * 2];
				int[] color = new int[count];
				int[] light = new int[count];
				for (int i = 0; i < count; i++) {
					int at = data.position() + i * size;
					for (int axis = 0; axis < 3; axis++) {
						pos[i * 3 + axis] = data.getFloat(at + axis * 4);
					}
					color[i] = (data.get(at + COLOR + 3) & 0xFF) << 24 | (data.get(at + COLOR) & 0xFF) << 16
							| (data.get(at + COLOR + 1) & 0xFF) << 8 | data.get(at + COLOR + 2) & 0xFF;
					uv[i * 2] = data.getFloat(at + UV);
					uv[i * 2 + 1] = data.getFloat(at + UV + 4);
					light[i] = data.getShort(at + LIGHT) & 0xFFFF | (data.getShort(at + LIGHT + 2) & 0xFFFF) << 16;
				}
				return new Section(HoloDraw.letters(renderType), pos, uv, color, light, count);
			} finally {
				drawn.release();
			}
		}
	}
}
