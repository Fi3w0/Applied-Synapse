package com.fiw.synapse.client.ae;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.systems.RenderSystem;

import com.fiw.synapse.client.compat.GuiGraphics;
import net.minecraft.network.chat.Component;

import appeng.client.gui.Icon;
import appeng.client.gui.style.Blitter;
import appeng.client.gui.widgets.IconButton;

/** One of AE2's square icon buttons: the first tooltip line names it. */
public final class IconAction extends IconButton {
	private Icon icon;
	private List<Component> tooltip;

	public IconAction(Icon icon, Runnable action, Component name, Component... details) {
		super(button -> action.run());
		show(icon, name, details);
	}

	public void show(Icon icon, Component name, Component... details) {
		this.icon = icon;
		setMessage(name);
		List<Component> lines = new ArrayList<Component>();
		lines.add(name);
		lines.addAll(List.of(details));
		tooltip = lines;
	}

	/** AE2 15 only draws a small button faded when it is off. */
	@Override
	public void renderButton(PoseStack poses, int mouseX, int mouseY, float partial) {
		GuiGraphics graphics = new GuiGraphics(poses);
		if (active || !visible || isHalfSize()) {
			super.renderButton(poses, mouseX, mouseY, partial);
			return;
		}
		RenderSystem.disableDepthTest();
		RenderSystem.enableBlend();
		Icon.TOOLBAR_BUTTON_BACKGROUND.getBlitter().dest(x, y).blit(graphics.pose(), 0);
		icon.getBlitter().opacity(0.5F).dest(x, y).blit(graphics.pose(), 0);
		RenderSystem.enableDepthTest();
	}

	@Override
	protected Icon getIcon() {
		return icon;
	}

	@Override
	public List<Component> getTooltipMessage() {
		return tooltip;
	}
}
