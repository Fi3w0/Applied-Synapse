package com.fiw.synapse.client.ae;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.client.TextFit;

import com.fiw.synapse.client.compat.GuiGraphics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import appeng.client.Point;
import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.ICompositeWidget;
import appeng.client.gui.Tooltip;
import appeng.client.gui.style.PaletteColor;
import appeng.client.gui.widgets.Scrollbar;

/**
 * A scrolling list in AE2's look, tied to one of AE2's scrollbars. Its place and size come
 * from the screen's style file: the height is the rows plus two pixels of frame.
 */
public final class RowList<T> implements ICompositeWidget {
	/** Draws one row's content; the row's own background is already there. */
	public interface Painter<T> {
		void draw(GuiGraphics g, T row, int x, int y, int width);
	}

	/** A click on a row, {@code x} from the row's left edge and {@code width} wide. */
	public interface Click<T> {
		void at(T row, int x, int width, int button);
	}

	public interface Tip<T> {
		@Nullable
		List<Component> of(T row, int x, int width);
	}

	private final int rowHeight;
	private final Scrollbar bar;
	private final Supplier<List<T>> source;
	private final Painter<T> painter;
	private Predicate<T> selected = row -> false;
	private Click<T> click = (row, x, width, button) -> {
	};
	private Tip<T> tip = (row, x, width) -> null;
	private Supplier<Component> whenEmpty = Component::empty;
	private boolean plain;
	private List<T> rows = List.of();
	private int x;
	private int y;
	private int width;
	private int height;
	@Nullable
	private AEBaseScreen<?> screen;
	@Nullable
	private T revealed;

	public RowList(int rowHeight, Scrollbar bar, Supplier<List<T>> source, Painter<T> painter) {
		this.rowHeight = rowHeight;
		this.bar = bar;
		this.source = source;
		this.painter = painter;
		// The wheel belongs to the list under the mouse, not to the first scrollbar of the screen.
		bar.setCaptureMouseWheel(false);
	}

	public RowList<T> selected(Predicate<T> selected) {
		this.selected = selected;
		return this;
	}

	public RowList<T> onClick(Click<T> click) {
		this.click = click;
		return this;
	}

	public RowList<T> tooltip(Tip<T> tip) {
		this.tip = tip;
		return this;
	}

	/** The text shown while there are no rows. */
	public RowList<T> whenEmpty(Supplier<Component> text) {
		this.whenEmpty = text;
		return this;
	}

	/** Rows without a background or hover of their own, for grids of slots. */
	public RowList<T> plain() {
		plain = true;
		return this;
	}

	/** Scrolls to a row, once the list has it. */
	public void reveal(T row) {
		revealed = row;
	}

	@Override
	public void setPosition(Point position) {
		x = position.getX();
		y = position.getY();
	}

	@Override
	public void setSize(int width, int height) {
		this.width = width;
		this.height = height;
	}

	@Override
	public Rect2i getBounds() {
		return new Rect2i(x, y, width, height);
	}

	@Override
	public void populateScreen(Consumer<AbstractWidget> addWidget, Rect2i bounds, AEBaseScreen<?> screen) {
		this.screen = screen;
	}

	@Override
	public void updateBeforeRender() {
		rows = source.get();
		bar.setRange(0, Math.max(0, rows.size() - visibleRows()), 1);
		int index = revealed == null ? -1 : rows.indexOf(revealed);
		if (index >= 0) {
			bar.setCurrentScroll(index - visibleRows() / 2);
			revealed = null;
		}
	}

	private int visibleRows() {
		return (height - 2) / rowHeight;
	}

	/** The row under a spot relative to the screen, or null. */
	@Nullable
	private T at(int mouseX, int mouseY) {
		if (mouseX <= x || mouseX >= x + width - 1 || mouseY <= y) {
			return null;
		}
		int line = (mouseY - y - 1) / rowHeight;
		int index = bar.getCurrentScroll() + line;
		return line < visibleRows() && index < rows.size() ? rows.get(index) : null;
	}

	@Override
	public void drawBackgroundLayer(PoseStack poses, int depth, Rect2i bounds, Point mouse) {
		GuiGraphics g = new GuiGraphics(poses);
		AePaint.well(g, bounds.getX() + x, bounds.getY() + y, width, height);
		Rect2i trough = bar.getBounds();
		AePaint.well(g, bounds.getX() + trough.getX() - 1, bounds.getY() + trough.getY() - 1, trough.getWidth() + 2,
				trough.getHeight() + 2);
	}

	@Override
	public void drawForegroundLayer(PoseStack poses, int depth, Rect2i bounds, Point mouse) {
		GuiGraphics g = new GuiGraphics(poses);
		if (rows.isEmpty() && screen != null) {
			var font = Minecraft.getInstance().font;
			TextFit.box(g, font, whenEmpty.get(), x + 5, y + 5, width - 10, height - 10,
					screen.getStyle().getColor(PaletteColor.DEFAULT_TEXT_COLOR).toARGB());
			return;
		}
		T hovered = at(mouse.getX(), mouse.getY());
		for (int line = 0; line < visibleRows() && bar.getCurrentScroll() + line < rows.size(); line++) {
			T row = rows.get(bar.getCurrentScroll() + line);
			int rowY = y + 1 + line * rowHeight;
			if (!plain) {
				AePaint.row(g, x + 1, rowY, width - 2, rowHeight, selected.test(row), row == hovered);
			}
			painter.draw(g, row, x + 1, rowY, width - 2);
		}
	}

	@Override
	public boolean onMouseDown(Point mouse, int button) {
		// Leaving a field applies what was typed in it, before the click changes the selection.
		if (screen != null) {
			screen.setFocused(null);
		}
		T row = at(mouse.getX(), mouse.getY());
		if (row != null) {
			Minecraft.getInstance().getSoundManager()
					.play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
			click.at(row, mouse.getX() - x - 1, width - 2, button);
		}
		return true;
	}

	@Override
	public boolean onMouseWheel(Point mouse, double delta) {
		bar.onMouseWheel(mouse, delta);
		return true;
	}

	@Override
	@Nullable
	public Tooltip getTooltip(int mouseX, int mouseY) {
		T row = at(mouseX, mouseY);
		List<Component> lines = row == null ? null : tip.of(row, mouseX - x - 1, width - 2);
		return lines == null || lines.isEmpty() ? null : new Tooltip(lines);
	}
}
