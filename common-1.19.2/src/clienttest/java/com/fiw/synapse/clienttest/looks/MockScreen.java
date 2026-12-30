package com.fiw.synapse.clienttest.looks;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;

import com.fiw.synapse.client.compat.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Shows one {@link MockPainter} centred over the blurred world, like a real container
 * screen. Test code only: nothing here is part of the mod.
 */
public final class MockScreen extends Screen {
	private final MockPainter painter;
	private final List<String> overflow = new ArrayList<>();
	private int ticks;

	public MockScreen(MockPainter painter) {
		super(Component.literal(painter.name()));
		this.painter = painter;
	}

	/** Every text that did not fit, from the frames drawn so far. */
	public List<String> overflow() {
		return List.copyOf(overflow);
	}

	/** True when the whole mockup is inside the GUI area. */
	public boolean fits() {
		return painter.width() <= width && painter.height() <= height;
	}

	@Override
	public void tick() {
		ticks++;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void render(PoseStack poses, int mouseX, int mouseY, float partialTick) {
		GuiGraphics graphics = new GuiGraphics(poses);
		super.render(poses, mouseX, mouseY, partialTick);
		int x = (width - painter.width()) / 2;
		int y = (height - painter.height()) / 2;
		List<String> frame = new ArrayList<>();
		painter.paint(new MockKit(graphics, font, painter.name(), frame, ticks), x, y);
		for (String line : frame) {
			if (!overflow.contains(line)) {
				overflow.add(line);
			}
		}
	}
}
