package com.fiw.synapse.clienttest;

import com.fiw.synapse.gametest.Loader;
import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Matrix4f;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.FormattedCharSequence;

/**
 * Keeps the texts, poses and rectangles of one drawing for the layout checks. Minecraft 1.19.2 draws from everywhere
 * without a common object, so the mixins next to this listen to the font and the picture calls while one is open.
 */
public final class RecordingGraphics {
	static final class Text {
		final Font font;
		final FormattedCharSequence text;
		final int x, y, color;
		final FlatPose pose;
		@Nullable
		final ScreenRectangle scissor;

		Text(Font font, FormattedCharSequence text, int x, int y, int color, FlatPose pose,
				@Nullable ScreenRectangle scissor) {
			this.font = font;
			this.text = text;
			this.x = x;
			this.y = y;
			this.color = color;
			this.pose = pose;
			this.scissor = scissor;
		}
	}

	record Blit(FlatPose pose, int x0, int y0, int x1, int y1, int color) {
		ScreenRectangle bounds() {
			var start = pose.transformPosition(x0, y0);
			var end = pose.transformPosition(x1, y1);
			return new ScreenRectangle(Math.round(start.x), Math.round(start.y), Math.round(end.x - start.x),
					Math.round(end.y - start.y));
		}
	}

	private static final boolean MAPS = Loader.loaded("xaerominimap") || Loader.loaded("journeymap")
			|| Loader.loaded("ftbchunks");

	/** The one that listens now. */
	@Nullable
	public static RecordingGraphics current;

	final List<Text> texts = new ArrayList<>();
	final List<Blit> blits = new ArrayList<>();
	private final List<Text> tooltips = new ArrayList<>();
	private final Minecraft minecraft;
	@Nullable
	private ScreenRectangle clip;
	private boolean inTooltip;

	RecordingGraphics(Minecraft minecraft) {
		this.minecraft = minecraft;
	}

	/** The open screen with the mouse here, and everything the loader draws on it. */
	void screen(Screen screen, int mouseX, int mouseY) {
		during(() -> ClientLoader.drawScreen(screen, new PoseStack(), mouseX, mouseY));
	}

	void during(Runnable drawing) {
		current = this;
		try {
			drawing.run();
		} finally {
			current = null;
		}
	}

	void hud() {
		during(() -> minecraft.gui.render(new PoseStack(), minecraft.getFrameTime()));
	}

	void includeTooltips() {
		texts.addAll(tooltips);
	}

	public void clip(int left, int top, int right, int bottom) {
		clip = new ScreenRectangle(left, top, Math.max(0, right - left), Math.max(0, bottom - top));
	}

	public void noClip() {
		clip = null;
	}

	/** Whether the lines that follow belong to a tooltip. */
	public void tooltip(boolean on) {
		inTooltip = on;
	}

	public void text(Font font, FormattedCharSequence text, float x, float y, int color, Matrix4f pose) {
		if (byMapMod()) {
			return;
		}
		int visible = (color & 0xFC000000) == 0 ? color | 0xFF000000 : color;
		(inTooltip ? tooltips : texts)
				.add(new Text(font, text, Math.round(x), Math.round(y), visible, FlatPose.of(pose), inTooltip ? null : clip));
	}

	/** Map mods scale and place their texts in ways of their own; only what we write beside them counts. */
	private static boolean byMapMod() {
		return MAPS && StackWalker.getInstance().walk(frames -> frames.map(StackWalker.StackFrame::getClassName)
				.anyMatch(name -> name.startsWith("xaero.") || name.startsWith("journeymap.")
						|| name.startsWith("dev.ftb.mods.ftbchunks.")));
	}

	public void picture(Matrix4f pose, int left, int top, int right, int bottom, float alpha) {
		blits.add(new Blit(FlatPose.of(pose), left, top, right, bottom, Math.round(alpha * 255) << 24));
	}
}
