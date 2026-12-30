package com.fiw.synapse.client;

import java.util.ArrayList;
import java.util.List;

import org.joml.Vector3f;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;

/**
 * Keeps translated text inside its place. A text is wrapped where the box has room for more
 * lines, else drawn a little smaller, else cut with an ellipsis; a cut text shows in full in
 * a tooltip under the mouse.
 */
public final class TextFit {
	private static final float MIN_SCALE = 0.75F;
	private static final int LINE = 10;
	private static final int GLYPH = 8;
	private static final String ELLIPSIS = "\u2026";

	public enum Align {
		LEFT,
		CENTER,
		RIGHT
	}

	private record Layout(List<FormattedText> lines, float scale, boolean cut) {
		int height() {
			return Math.round(((lines.size() - 1) * LINE + GLYPH) * scale);
		}
	}

	private TextFit() {
	}

	/**
	 * Draws a label into a box of {@code width} by {@code height} pixels (a height of 8 is one
	 * line, 18 is two). Returns the height used.
	 */
	public static int box(GuiGraphics g, Font font, Component text, int x, int y, int width, int height,
			int color, Align align) {
		Layout layout = layout(font, text, width, height, MIN_SCALE);
		draw(g, font, layout, x, y, width, color, false, align);
		if (layout.cut()) {
			tooltip(g, font, text, x, y, width, layout.height());
		}
		return layout.height();
	}

	public static int box(GuiGraphics g, Font font, Component text, int x, int y, int width, int height,
			int color) {
		return box(g, font, text, x, y, width, height, color, Align.LEFT);
	}

	/** A list row: always full size, so rows look alike; cut and tooltip when too long. */
	public static void row(GuiGraphics g, Font font, Component text, int x, int y, int width, int color) {
		Layout layout = layout(font, text, width, GLYPH, 1.0F);
		draw(g, font, layout, x, y, width, color, false, Align.LEFT);
		if (layout.cut()) {
			tooltip(g, font, text, x, y, width, GLYPH);
		}
	}

	/** HUD text: shadowed, and without a tooltip since there is no cursor. */
	public static int hud(GuiGraphics g, Font font, Component text, int x, int y, int width, int height,
			int color, Align align) {
		Layout layout = layout(font, text, width, height, MIN_SCALE);
		draw(g, font, layout, x, y, width, color, true, align);
		return layout.height();
	}

	/** The height {@link #box} or {@link #hud} will use. */
	public static int height(Font font, Component text, int width, int height) {
		return layout(font, text, width, height, MIN_SCALE).height();
	}

	/**
	 * A left and a right aligned text sharing one line. The longer one gives way first, and
	 * neither takes more than it needs.
	 */
	public static void pair(GuiGraphics g, Font font, Component left, Component right, int x, int y,
			int width, int leftColor, int rightColor) {
		int gap = 6;
		int free = width - gap;
		int leftWidth = Math.min(font.width(left), Math.max(free / 2, free - font.width(right)));
		int rightWidth = Math.min(font.width(right), free - leftWidth);
		box(g, font, left, x, y, leftWidth, GLYPH, leftColor);
		box(g, font, right, x + width - rightWidth, y, rightWidth, GLYPH, rightColor, Align.RIGHT);
	}

	/** The text cut to the width, for rows whose screen already has a tooltip with all of it. */
	public static Component cut(Font font, Component text, int width) {
		if (font.width(text) <= width) {
			return text;
		}
		return Component.literal(font.substrByWidth(text, width - font.width(ELLIPSIS)).getString() + ELLIPSIS);
	}

	/** An edit box hint; a cut hint is the box's tooltip. */
	public static void hint(Font font, EditBox box, Component hint) {
		Component shown = cut(font, hint, box.getInnerWidth());
		box.setHint(shown);
		box.setTooltip(shown == hint ? null : Tooltip.create(hint));
	}

	private static Layout layout(Font font, Component text, int width, int height, float minScale) {
		for (float scale : new float[] { 1.0F, 0.9F, 0.8F, MIN_SCALE }) {
			if (scale < minScale) {
				break;
			}
			int room = (int) (width / scale);
			List<FormattedText> lines = split(font, text, room);
			boolean wordsFit = lines.stream().allMatch(line -> font.width(line) <= room);
			if (wordsFit && lines.size() <= maxLines(height, scale) && whole(text, lines)) {
				return new Layout(lines, scale, false);
			}
		}
		int room = (int) (width / minScale);
		int max = maxLines(height, minScale);
		List<FormattedText> lines = new ArrayList<>(split(font, text, room));
		int keep = Math.min(max, lines.size()) - 1;
		String rest = String.join(" ", lines.subList(keep, lines.size()).stream()
				.map(line -> line.getString().strip()).toList());
		List<FormattedText> result = new ArrayList<>(lines.subList(0, keep));
		result.add(FormattedText.of(font.plainSubstrByWidth(rest, Math.max(0, room - font.width(ELLIPSIS)))
				.stripTrailing() + ELLIPSIS));
		return new Layout(result, minScale, true);
	}

	private static List<FormattedText> split(Font font, Component text, int width) {
		return font.getSplitter().splitLines(text, Math.max(1, width), Style.EMPTY);
	}

	private static int maxLines(int height, float scale) {
		return Math.max(1, (int) ((height / scale - GLYPH) / LINE) + 1);
	}

	/** False when the splitter had to break inside a word, which reads worse than shrinking. */
	private static boolean whole(Component text, List<FormattedText> lines) {
		if (lines.size() < 2) {
			return true;
		}
		String full = text.getString();
		int from = 0;
		for (FormattedText line : lines) {
			String part = line.getString().strip();
			int at = full.indexOf(part, from);
			if (at > 0 && !Character.isWhitespace(full.charAt(at - 1))) {
				return false;
			}
			from = at + part.length();
		}
		return true;
	}

	private static void draw(GuiGraphics g, Font font, Layout layout, int x, int y, int width, int color,
			boolean shadow, Align align) {
		float scale = layout.scale();
		var pose = g.pose();
		pose.pushPose();
		// A shrunk single line stays centred on the line it replaces.
		pose.translate(x, y + (layout.lines().size() == 1 ? Math.round(GLYPH * (1 - scale) / 2) : 0), 0);
		pose.scale(scale, scale, 1);
		int room = (int) (width / scale);
		int lineY = 0;
		for (FormattedText line : layout.lines()) {
			int offset = switch (align) {
				case LEFT -> 0;
				case CENTER -> (room - font.width(line)) / 2;
				case RIGHT -> room - font.width(line);
			};
			g.drawString(font, Language.getInstance().getVisualOrder(line), offset, lineY, color, shadow);
			lineY += LINE;
		}
		pose.popPose();
	}

	private static void tooltip(GuiGraphics g, Font font, Component text, int x, int y, int width,
			int height) {
		Minecraft minecraft = Minecraft.getInstance();
		int mouseX = (int) (minecraft.mouseHandler.xpos() * minecraft.getWindow().getGuiScaledWidth() / minecraft.getWindow().getScreenWidth());
		int mouseY = (int) (minecraft.mouseHandler.ypos() * minecraft.getWindow().getGuiScaledHeight() / minecraft.getWindow().getScreenHeight());
		Vector3f from = g.pose().last().pose().transformPosition(x, y, 0, new Vector3f());
		Vector3f to = g.pose().last().pose().transformPosition(x + width, y + height, 0, new Vector3f());
		if (minecraft.screen != null && mouseX >= from.x && mouseX < to.x && mouseY >= from.y && mouseY < to.y) {
			// Drawn after the screen, at the mouse: here the pose still has the panel's corner in it.
			minecraft.screen.setTooltipForNextRenderPass(font.split(text, 200));
		}
	}
}
