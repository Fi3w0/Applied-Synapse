package com.fiw.synapse.client.config;

import com.fiw.synapse.client.compat.Tooltips;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.client.compat.Tooltip;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.network.chat.Component;

/** The rows of a config page, laid out like Minecraft's own options. */
final class ConfigList extends ContainerObjectSelectionList<ConfigList.Row> {
	static final int WIDTH = 310;
	static final int WIDGET_WIDTH = 150;
	private static final int ROW_HEIGHT = 25;

	ConfigList(Minecraft minecraft, int width, int height, int top, int bottom) {
		super(minecraft, width, height, top, bottom, ROW_HEIGHT);
	}

	void add(Row row) {
		addEntry(row);
	}

	@Override
	public int getRowWidth() {
		return WIDTH;
	}

	@Override
	protected int getScrollbarPosition() {
		return width / 2 + WIDTH / 2 + 8;
	}

	/** A name with its widget on the right, a widget as wide as the list, or only a heading. */
	static final class Row extends ContainerObjectSelectionList.Entry<Row> {
		@Nullable
		private final Component name;
		@Nullable
		private final AbstractWidget widget;

		private Row(@Nullable Component name, @Nullable AbstractWidget widget) {
			this.name = name;
			this.widget = widget;
		}

		static Row heading(Component text) {
			return new Row(text.copy().withStyle(ChatFormatting.UNDERLINE), null);
		}

		static Row wide(AbstractWidget widget) {
			widget.setWidth(WIDTH);
			return new Row(null, widget);
		}

		/** The explanation shows over the whole line. */
		static Row named(Component name, @Nullable Component explanation, AbstractWidget widget) {
			widget.setWidth(WIDGET_WIDTH);
			if (explanation != null) {
				Tooltips.set(widget, Tooltip.create(explanation));
			}
			return new Row(name, widget);
		}

		@Override
		public void render(PoseStack poses, int index, int top, int left, int width, int height, int mouseX,
				int mouseY, boolean hovered, float partial) {
			var minecraft = Minecraft.getInstance();
			if (name != null) {
				minecraft.font.drawShadow(poses, name, left, top + 6, 0xFFFFFF);
			}
			if (widget != null) {
				widget.x = left + WIDTH - widget.getWidth();
				widget.y = top;
				widget.render(poses, mouseX, mouseY, partial);
				if (hovered) {
					Tooltips.afterScreen(widget);
				}
			}
		}

		@Override
		public List<? extends GuiEventListener> children() {
			return widget == null ? List.of() : List.of(widget);
		}

		@Override
		public List<? extends NarratableEntry> narratables() {
			return widget == null ? List.of() : List.of(widget);
		}
	}
}
