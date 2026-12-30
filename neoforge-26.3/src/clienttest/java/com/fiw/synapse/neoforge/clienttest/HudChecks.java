package com.fiw.synapse.neoforge.clienttest;

import java.util.ArrayList;
import java.util.List;

import org.joml.Matrix3x2fc;
import org.joml.Vector2f;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.client.resources.language.I18n;

/**
 * Reads what is drawn over the world: no two texts run into each other, Minecraft's and ours alike, and none
 * leaves the window; no text lies on an icon of the HUD, a potion effect or a boss bar. The HUD's panes lean, so
 * this compares the leaning shapes and not upright boxes.
 */
final class HudChecks {
	/** Letters are 7 px high, and one more below the line. */
	private static final int LETTERS = 8;
	/** How far the copies that make a text's outline lie from it, at the HUD's largest size. */
	private static final float OUTLINE = 3.6F;
	private static final float SLACK = 0.6F;
	private static final String BOSS_BAR = "boss bar";

	/** A text and its corners, in order around it. */
	private record Shape(String what, List<Vector2f> corners) {
		boolean copyOf(Shape other) {
			return what.equals(other.what) && corners.getFirst().distance(other.corners.getFirst()) < OUTLINE;
		}

		/** Two such shapes are apart when a line along one of their sides separates them. */
		boolean touches(Shape other) {
			return !separates(other) && !other.separates(this);
		}

		private boolean separates(Shape other) {
			for (int i = 0; i < 4; i++) {
				Vector2f side = new Vector2f(corners.get((i + 1) % 4)).sub(corners.get(i));
				Vector2f across = new Vector2f(-side.y, side.x).normalize();
				if (Math.min(end(across, true), other.end(across, true))
						- Math.max(end(across, false), other.end(across, false)) <= SLACK) {
					return true;
				}
			}
			return false;
		}

		/** Whether this is the name over a boss bar. */
		boolean names(Shape bar) {
			return bar.what.equals(BOSS_BAR) && corners.getFirst().y + 9 == bar.corners.getFirst().y;
		}

		private float end(Vector2f across, boolean far) {
			var places = corners.stream().mapToDouble(across::dot);
			return (float) (far ? places.max() : places.min()).orElseThrow();
		}

		boolean inside(int width, int height) {
			return corners.stream().allMatch(at -> at.x >= -1 && at.y >= -1 && at.x <= width + 1 && at.y <= height + 1);
		}

		@Override
		public String toString() {
			return "\"" + what + "\" (" + Math.round(corners.getFirst().x) + "," + Math.round(corners.getFirst().y) + ")";
		}
	}

	/** Whether this text is drawn over the world now. */
	static boolean shows(TestClient test, String key) {
		String text = I18n.get(key);
		return texts(test).stream().anyMatch(shape -> shape.what().equals(text));
	}

	/** The same for a text that has more in it, such as a waypoint's distance. */
	static boolean showsPart(TestClient test, String part) {
		return texts(test).stream().anyMatch(shape -> shape.what().contains(part));
	}

	private static List<Shape> texts(TestClient test) {
		return texts(draw(test));
	}

	private static GuiRenderState draw(TestClient test) {
		var state = new GuiRenderState();
		var graphics = new GuiGraphicsExtractor(test.minecraft, state, 0, 0);
		test.minecraft.gui.hud.extractRenderState(graphics, test.minecraft.getDeltaTracker());
		test.minecraft.gui.hud.extractDeferredSubtitles();
		return state;
	}

	private static List<Shape> texts(GuiRenderState state) {
		List<Shape> texts = new ArrayList<>();
		state.forEachText(text -> {
			// Fainter ones are fading in or out.
			if (DrawnText.color(text) >>> 24 >= 0x80 && !LayoutChecks.letters(text).isBlank()) {
				Shape shape = shape(text);
				if (texts.stream().noneMatch(shape::copyOf)) {
					texts.add(shape);
				}
			}
		});
		return texts;
	}

	/** Vanilla's effect icons and boss bars in the upper half, and the HUD's own icons, all told by their size. */
	private static List<Shape> pictures(GuiRenderState state, int height) {
		List<Shape> pictures = new ArrayList<>();
		state.forEachElement(element -> {
			if (element instanceof BlitRenderState blit) {
				int wide = blit.x1() - blit.x0();
				int tall = blit.y1() - blit.y0();
				boolean upper = blit.y1() < height / 2;
				if (upper && wide == 24 && tall == 24) {
					pictures.add(shape("effect icon", blit, 0));
				} else if (upper && wide == 182 && tall == 5) {
					pictures.add(shape(BOSS_BAR, blit, 0));
				} else if (wide == 13 && tall >= 9 && tall <= 13 && blit.color() >>> 24 >= 0x80) {
					pictures.add(shape("icon", blit, 1));
				}
			}
		}, GuiRenderState.TraverseRange.ALL);
		return pictures;
	}

	/** Without this much of a dark edge around it. */
	private static Shape shape(String what, BlitRenderState blit, int edge) {
		return shape(what, blit.pose(), blit.x0() + edge, blit.y0() + edge, blit.x1() - edge, blit.y1() - edge);
	}

	/** On the client thread, with no screen open. */
	static List<String> faults(TestClient test) {
		GuiRenderState state = draw(test);
		List<Shape> texts = texts(state);
		var window = test.minecraft.getWindow();
		List<Shape> pictures = pictures(state, window.getGuiScaledHeight());
		List<String> faults = new ArrayList<>();
		for (int i = 0; i < texts.size(); i++) {
			Shape text = texts.get(i);
			if (!text.inside(window.getGuiScaledWidth(), window.getGuiScaledHeight())) {
				faults.add("over the world " + text + " leaves the window");
			}
			// Minecraft itself draws the names of its boss bars over the effects.
			boolean bossName = pictures.stream().anyMatch(text::names);
			pictures.stream().filter(picture -> !bossName && text.touches(picture))
					.forEach(picture -> faults.add("over the world " + text + " lies on the " + picture));
			texts.subList(i + 1, texts.size()).stream().filter(text::touches)
					.forEach(other -> faults.add("over the world " + text + " runs into " + other));
		}
		return faults;
	}

	private static Shape shape(GuiTextRenderState text) {
		return shape(LayoutChecks.letters(text), text.pose, DrawnText.x(text), DrawnText.y(text), DrawnText.x(text) + DrawnText.font(text).width(DrawnText.text(text)) - 1,
				DrawnText.y(text) + LETTERS);
	}

	private static Shape shape(String what, Matrix3x2fc pose, int left, int top, int right, int bottom) {
		return new Shape(what, List.of(
				pose.transformPosition(left, top, new Vector2f()),
				pose.transformPosition(right, top, new Vector2f()),
				pose.transformPosition(right, bottom, new Vector2f()),
				pose.transformPosition(left, bottom, new Vector2f())));
	}

	private HudChecks() {
	}
}
