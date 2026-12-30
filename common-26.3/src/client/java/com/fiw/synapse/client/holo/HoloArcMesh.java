package com.fiw.synapse.client.holo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.locale.Language;
import net.minecraft.util.FormattedCharSequence;

/**
 * A curved arc of hologram lettering baked once through {@link Font#drawInBatch} into local-space
 * glyph quads. Replaying each section via {@link SubmitNodeCollector#submitCustomGeometry} avoids
 * per-letter {@code submitText} and {@code PreparedTextBuilder} work every frame.
 */
final class HoloArcMesh {
	private final Section[] sections;
	private final Language language;
	private final int glyphs;
	private final FormattedCharSequence text;
	private final int color;

	private HoloArcMesh(Section[] sections, Language language, int glyphs,
			FormattedCharSequence text, int color) {
		this.sections = sections;
		this.language = language;
		this.glyphs = glyphs;
		this.text = text;
		this.color = color;
	}

	boolean matches(FormattedCharSequence text, int color, Language language, int glyphs) {
		return this.text == text && this.color == color && this.language == language
				&& this.glyphs == glyphs;
	}

	void submit(PoseStack pose, SubmitNodeCollector nodes) {
		if (sections.length == 0) {
			return;
		}
		// Order -1 runs before order 0 custom geometry (the beam overlay), matching TextFeatureRenderer.
		var ordered = nodes.order(-1);
		for (Section section : sections) {
			ordered.submitCustomGeometry(pose, section.renderType, section);
		}
	}

	static HoloArcMesh bake(FormattedCharSequence text, int width, int side, int color,
			Language language, int glyphs) {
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
			matrix.identity()
					.translate(.55f * (float) Math.sin(a),
							HoloGeometry.CORE_Y + side * (.55f * (float) Math.cos(a) - .10f), 0)
					.rotateZ(-side * a)
					.scale(scale, -scale, scale);
			font.prepareText(letter, -w * .5f, -4, color, true, false, 0).visit(new Font.GlyphVisitor() {
				@Override
				public void acceptRenderable(TextRenderable piece) {
					piece.render(matrix, capture.getBuffer(piece.renderType(Font.DisplayMode.NORMAL)), HoloDraw.LIGHT, false);
				}
			});
			offset += w;
		}
		Section[] built = new Section[capture.sections.size()];
		int idx = 0;
		for (var entry : capture.sections.entrySet()) {
			built[idx++] = entry.getValue().build(entry.getKey());
		}
		return new HoloArcMesh(built, language, glyphs, text, color);
	}

	private static final class Section implements SubmitNodeCollector.CustomGeometryRenderer {
		final RenderType renderType;
		private final float[] pos;
		private final float[] uv;
		private final int[] color;
		private final int[] light;
		private final int count;

		Section(RenderType renderType, float[] pos, float[] uv, int[] color, int[] light, int count) {
			this.renderType = renderType;
			this.pos = pos;
			this.uv = uv;
			this.color = color;
			this.light = light;
			this.count = count;
		}

		@Override
		public void render(PoseStack.Pose pose, VertexConsumer vc) {
			Matrix4f m = pose.pose();
			float m00 = m.m00(), m01 = m.m01(), m02 = m.m02();
			float m10 = m.m10(), m11 = m.m11(), m12 = m.m12();
			float m20 = m.m20(), m21 = m.m21(), m22 = m.m22();
			float m30 = m.m30(), m31 = m.m31(), m32 = m.m32();
			for (int i = 0, p = 0, t = 0; i < count; i++, p += 3, t += 2) {
				float x = pos[p], y = pos[p + 1], z = pos[p + 2];
				vc.addVertex(
						m00 * x + m10 * y + m20 * z + m30,
						m01 * x + m11 * y + m21 * z + m31,
						m02 * x + m12 * y + m22 * z + m32)
						.setColor(color[i])
						.setUv(uv[t], uv[t + 1])
						.setLight(light[i]);
			}
		}
	}

	private static final class CaptureSource {
		final Map<RenderType, SectionBuilder> sections = new LinkedHashMap<>();

		VertexConsumer getBuffer(RenderType renderType) {
			return sections.computeIfAbsent(renderType, k -> new SectionBuilder());
		}
	}

	private static final class SectionBuilder implements VertexConsumer {
		private float[] pos = new float[192];
		private float[] uv = new float[128];
		private int[] color = new int[64];
		private int[] light = new int[64];
		private int count;

		private void ensure(int need) {
			if (need <= color.length) {
				return;
			}
			int cap = Math.max(color.length * 2, need);
			pos = Arrays.copyOf(pos, cap * 3);
			uv = Arrays.copyOf(uv, cap * 2);
			color = Arrays.copyOf(color, cap);
			light = Arrays.copyOf(light, cap);
		}

		@Override
		public VertexConsumer addVertex(float x, float y, float z) {
			ensure(count + 1);
			int p = count * 3;
			pos[p] = x;
			pos[p + 1] = y;
			pos[p + 2] = z;
			color[count] = -1;
			light[count] = HoloDraw.LIGHT;
			count++;
			return this;
		}

		@Override
		public VertexConsumer setColor(int r, int g, int b, int a) {
			color[count - 1] = (a & 0xff) << 24 | (r & 0xff) << 16 | (g & 0xff) << 8 | (b & 0xff);
			return this;
		}

		@Override
		public VertexConsumer setColor(int argb) {
			color[count - 1] = argb;
			return this;
		}

		@Override
		public VertexConsumer setUv(float u, float v) {
			int t = (count - 1) * 2;
			uv[t] = u;
			uv[t + 1] = v;
			return this;
		}

		@Override
		public VertexConsumer setUv1(int u, int v) {
			return this;
		}

		/** Only the enchantment glint uses these, and enchanted items are never baked. */
		@Override
		public VertexConsumer setUv3(float u, float v) {
			return this;
		}

		@Override
		public VertexConsumer setUv2(int u, int v) {
			light[count - 1] = (u & 0xffff) | ((v & 0xffff) << 16);
			return this;
		}

		@Override
		public VertexConsumer setLight(int packedLightCoords) {
			light[count - 1] = packedLightCoords;
			return this;
		}

		@Override
		public VertexConsumer setNormal(float x, float y, float z) {
			return this;
		}

		@Override
		public VertexConsumer setLineWidth(float width) {
			return this;
		}

		Section build(RenderType renderType) {
			return new Section(renderType,
					Arrays.copyOf(pos, count * 3),
					Arrays.copyOf(uv, count * 2),
					Arrays.copyOf(color, count),
					Arrays.copyOf(light, count),
					count);
		}
	}
}
