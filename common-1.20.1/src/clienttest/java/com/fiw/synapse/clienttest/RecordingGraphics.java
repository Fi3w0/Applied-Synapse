package com.fiw.synapse.clienttest;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

import org.joml.Matrix3x2f;
import org.joml.Matrix4f;
import org.joml.Vector2f;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

/** 1.20.1 draws immediately. Keep the text, poses and rectangles for the layout checks. */
public final class RecordingGraphics extends GuiGraphics {
	static final class Text {
		final Font font;
		final FormattedCharSequence text;
		final int x, y, color;
		final Matrix3x2f pose;
		final ScreenRectangle scissor;

		Text(Font font, FormattedCharSequence text, int x, int y, int color, Matrix4f pose, ScreenRectangle scissor) {
			this.font = font;
			this.text = text;
			this.x = x;
			this.y = y;
			this.color = color;
			this.pose = flat(pose);
			this.scissor = scissor;
		}
	}

	record Blit(Matrix3x2f pose, int x0, int y0, int x1, int y1, int color) {
		ScreenRectangle bounds() {
			var start = pose.transformPosition(x0, y0, new Vector2f());
			var end = pose.transformPosition(x1, y1, new Vector2f());
			return new ScreenRectangle(Math.round(start.x), Math.round(start.y), Math.round(end.x - start.x),
					Math.round(end.y - start.y));
		}
	}

	private static Matrix3x2f flat(Matrix4f m) {
		return new Matrix3x2f(m.m00(), m.m01(), m.m10(), m.m11(), m.m30(), m.m31());
	}

	public static final class Buffers extends MultiBufferSource.BufferSource {
		private final List<Text> lines = new ArrayList<>();

		Buffers() {
			super(null, new LinkedHashMap<>());
		}

		@Override
		public VertexConsumer getBuffer(RenderType type) {
			return Minecraft.getInstance().renderBuffers().bufferSource().getBuffer(type);
		}

		@Override
		public void endBatch() {
			Minecraft.getInstance().renderBuffers().bufferSource().endBatch();
		}

		public void tooltip(Font font, FormattedCharSequence text, int x, int y, Matrix4f pose) {
			lines.add(new Text(font, text, x, y, -1, pose, null));
		}
	}

	final List<Text> texts = new ArrayList<>();
	final List<Blit> blits = new ArrayList<>();
	private final ArrayDeque<ScreenRectangle> clips = new ArrayDeque<>();

	RecordingGraphics(Minecraft minecraft) {
		super(minecraft, new Buffers());
	}

	void includeTooltips() {
		texts.addAll(((Buffers) bufferSource()).lines);
	}

	@Override
	public void enableScissor(int left, int top, int right, int bottom) {
		var rect = new ScreenRectangle(left, top, right - left, bottom - top);
		var clip = clips.isEmpty() ? rect : clips.peek().intersection(rect);
		clips.push(clip == null ? ScreenRectangle.empty() : clip);
		super.enableScissor(left, top, right, bottom);
	}

	@Override
	public void disableScissor() {
		clips.pop();
		super.disableScissor();
	}

	@Override
	public int drawString(Font font, String text, int x, int y, int color, boolean shadow) {
		return drawString(font, text, (float) x, (float) y, color, shadow);
	}

	@Override
	public int drawString(Font font, FormattedCharSequence text, int x, int y, int color, boolean shadow) {
		return drawString(font, text, (float) x, (float) y, color, shadow);
	}

	/** Not an override on Fabric: only Forge has the two with fractions. */
	public int drawString(Font font, String text, float x, float y, int color, boolean shadow) {
		return text == null ? 0 : drawString(font, Component.literal(text).getVisualOrderText(), x, y, color, shadow);
	}

	public int drawString(Font font, FormattedCharSequence text, float x, float y, int color, boolean shadow) {
		int visible = (color & 0xFC000000) == 0 ? color | 0xFF000000 : color;
		texts.add(new Text(font, text, Math.round(x), Math.round(y), visible, pose().last().pose(), clips.peek()));
		return (int) x + font.width(text) + (shadow ? 1 : 0);
	}

	public void picture(int x, int y, int w, int h, int alpha) {
		blits.add(new Blit(flat(pose().last().pose()), x, y, x + w, y + h, alpha << 24));
	}

	private void picture(int x, int y, int w, int h) {
		picture(x, y, w, h, Math.round(RenderSystem.getShaderColor()[3] * 255));
	}

	@Override
	public void blitNineSliced(ResourceLocation texture, int x, int y, int w, int h, int left, int top, int right,
			int bottom, int sw, int sh, int u, int v) {
		picture(x, y, w, h);
	}

	@Override
	public void blit(ResourceLocation texture, int x, int y, int u, int v, int w, int h) {
		picture(x, y, w, h);
	}

	@Override
	public void blit(ResourceLocation texture, int x, int y, int z, float u, float v, int w, int h, int tw, int th) {
		picture(x, y, w, h);
	}

	@Override
	public void blit(ResourceLocation texture, int x, int y, float u, float v, int w, int h, int tw, int th) {
		picture(x, y, w, h);
	}

	@Override
	public void blit(ResourceLocation texture, int x, int y, int w, int h, float u, float v, int sw, int sh, int tw, int th) {
		picture(x, y, w, h);
	}
}
