package com.fiw.synapse.client.ae;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import appeng.client.gui.style.Blitter;
import appeng.client.gui.widgets.IconButton;
import appeng.util.Icons;

/** One of AE2's square icon buttons: the first tooltip line names it. */
public final class IconAction extends IconButton {
	private Identifier icon;
	private List<Component> tooltip;

	public IconAction(Identifier icon, Runnable action, Component name, Component... details) {
		super(button -> action.run());
		show(icon, name, details);
	}

	public void show(Identifier icon, Component name, Component... details) {
		this.icon = icon;
		setMessage(name);
		List<Component> lines = new ArrayList<Component>();
		lines.add(name);
		lines.addAll(List.of(details));
		tooltip = lines;
	}

	/** AE2 fades only its small icon buttons when they are off; a full size one would look usable. */
	@Override
	public void extractContents(GuiGraphicsExtractor g) {
		if (active) {
			super.extractContents(g);
			return;
		}
		Blitter.guiSprite(Icons.TOOLBAR_BUTTON_BACKGROUND).dest(getX() - 1, getY(), 18, 20).blit(g);
		Blitter.guiSprite(icon).opacity(0.5F).dest(getX(), getY() + 1).blit(g);
	}

	@Override
	protected Identifier getIcon() {
		return icon;
	}

	@Override
	public List<Component> getTooltipMessage() {
		return tooltip;
	}
}
