package com.fiw.synapse.client.config;

import java.util.List;

import com.fiw.synapse.config.ConfigBuilder;

import org.jetbrains.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** A title, a list of rows and a line of buttons: the frame of every config page. Leaving a page goes up one. */
abstract class ConfigListScreen extends Screen {
	private static final int HEADER = 33;
	private static final int FOOTER = 33;
	private static final int DONE_WIDTH = 200;

	@Nullable
	private final Screen parent;
	private ConfigList list;

	ConfigListScreen(@Nullable Screen parent, Component title) {
		super(title);
		this.parent = parent;
	}

	/** A text of the config pages themselves, not of a setting. */
	static Component text(String name, Object... with) {
		return Component.translatable(ConfigBuilder.KEY + "page." + name, with);
	}

	/** The place of a page under another one. */
	static Component under(Component above, Component name) {
		return above.copy().append(Component.literal(" > ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)).append(name);
	}

	abstract List<ConfigList.Row> rows();

	/** Buttons left of Done; none for most pages. */
	List<Button> moreButtons() {
		return List.of();
	}

	@Override
	protected void init() {
		double scrolled = list == null ? 0 : list.getScrollAmount();
		list = new ConfigList(minecraft, width, height, HEADER, height - FOOTER);
		rows().forEach(list::add);
		list.setScrollAmount(scrolled);
		addRenderableWidget(list);

		Button done = Button.builder(CommonComponents.GUI_DONE, button -> onClose()).build();
		List<Button> more = moreButtons();
		int each = more.isEmpty() ? DONE_WIDTH : 120;
		int x = (width - (each + 8) * (more.size() + 1) + 8) / 2;
		for (Button button : more) {
			x = place(button, x, each);
		}
		place(done, x, each);
	}

	private int place(Button button, int x, int width) {
		button.setX(x);
		button.setY(height - FOOTER + 6);
		button.setWidth(width);
		addRenderableWidget(button);
		return x + width + 8;
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
		renderBackground(graphics);
		super.render(graphics, mouseX, mouseY, partial);
		graphics.drawCenteredString(font, title, width / 2, (HEADER - font.lineHeight) / 2, 0xFFFFFF);
	}

	@Override
	public void onClose() {
		minecraft.setScreen(parent);
	}
}
