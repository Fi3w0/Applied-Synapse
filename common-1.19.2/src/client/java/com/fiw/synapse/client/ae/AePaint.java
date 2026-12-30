package com.fiw.synapse.client.ae;

import appeng.core.AEConfig;
import com.fiw.synapse.client.TextFit;

import com.fiw.synapse.client.compat.GuiGraphics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

import appeng.api.client.AEStackRendering;
import appeng.api.stacks.AEKey;
import appeng.client.gui.Icon;
import appeng.client.gui.me.common.StackSizeRenderer;
import appeng.client.gui.style.Blitter;

/** The parts of AE2's screens that AE2 has only inside its background images, in AE2's colours. */
public final class AePaint {
	public static final int GOOD = 0xFF2E7D32;
	private static final int SHADE = 0xFF696D88;
	private static final int WELL = 0xFF9A9FB4;
	private static final int LIGHT = 0xFFF2F2F2;
	private static final int ROW = 0xFFADB0C4;
	private static final int ROW_SELECTED = 0xFF9CD3FF;
	private static final int EDGE_SELECTED = 0xFFDAFFFF;
	private static final int BAR = 0xFF413F54;

	private static final int VEIL = 0xA0CBCCD4;
	private static final int ITEM_FRONT = 200;
	private static final int LAMP_ON = 0xFFE8321A;
	private static final int LAMP_OFF = 0xFF5B1A12;

	private AePaint() {
	}

	/** The 27 and 9 inventory slots, as wide as a 176 wide panel's inside. */
	public static void inventory(GuiGraphics g, int x, int y) {
		Blitter.texture("guis/level_emitter.png").src(7, 101, 162, 76).dest(x, y).blit(g.pose(), 0);
	}

	/** An 18 by 18 slot frame; the item goes one pixel in. */
	public static void slot(GuiGraphics g, int x, int y) {
		Icon.SLOT_BACKGROUND.getBlitter().dest(x, y).blit(g.pose(), 0);
	}

	/** A card in its slot, under a veil of the panel's own grey while it is not installed. */
	public static void card(GuiGraphics g, ItemLike card, int x, int y, boolean installed) {
		slot(g, x, y);
		g.renderItem(new ItemStack(card), x + 1, y + 1);
		if (!installed) {
			veil(g, x + 1, y + 1, 16, 16, VEIL);
		}
	}

	/** A see-through box over an item: items stand 150 in front of the panel, a plain fill would go behind them. */
	public static void veil(GuiGraphics g, int x, int y, int width, int height, int color) {
		g.fill(x, y, x + width, y + height, ITEM_FRONT, color);
	}

	/** A sunken area for lists and scrollbars. */
	public static void well(GuiGraphics g, int x, int y, int width, int height) {
		g.fill(x, y, x + width, y + height, LIGHT);
		g.fill(x, y, x + width - 1, y + height - 1, SHADE);
		g.fill(x + 1, y + 1, x + width - 1, y + height - 1, WELL);
	}

	/** One line of a list, drawn like AE2's unselected and selected list buttons. */
	public static void row(GuiGraphics g, int x, int y, int width, int height, boolean selected,
			boolean hovered) {
		g.fill(x, y, x + width, y + height - 1, selected ? ROW_SELECTED : ROW);
		if (selected || hovered) {
			g.renderOutline(x, y, width, height - 1, EDGE_SELECTED);
		}
	}

	/** A progress bar; {@code part} runs from 0 to 1. */
	public static void bar(GuiGraphics g, int x, int y, int width, int height, float part, int color) {
		g.fill(x, y, x + width, y + height, BAR);
		int filled = Math.round((width - 2) * com.fiw.synapse.Numbers.clamp(part, 0.0F, 1.0F));
		g.fill(x + 1, y + 1, x + 1 + filled, y + height - 1, color);
	}

	/** A small redstone lamp, 8 by 8. */
	public static void lamp(GuiGraphics g, int x, int y, boolean on) {
		g.fill(x, y, x + 8, y + 8, on ? LAMP_ON : LAMP_OFF);
	}

	/** Any item, fluid or other key, 16 by 16. */
	public static void key(GuiGraphics g, AEKey key, int x, int y) {
		g.renderKey(key, x, y);
	}

	/** An amount in the corner of a slot, in AE2's size setting. */
	public static void amount(GuiGraphics g, Font font, String text, int x, int y) {
		g.pose().pushPose();
		// Over the item; later versions of AE2 lift the label themselves.
		g.pose().translate(0, 0, 200);
		StackSizeRenderer.renderSizeLabel(g.pose(), font, x, y, text, AEConfig.instance().isUseLargeFonts());
		g.pose().popPose();
	}

	public static void icon(GuiGraphics g, Icon icon, int x, int y) {
		icon.getBlitter().dest(x, y).blit(g.pose(), 0);
	}

	/** The same at half its size, 8 by 8, for rows. */
	public static void smallIcon(GuiGraphics g, Icon icon, int x, int y) {
		icon.getBlitter().copy().dest(x, y, 8, 8).blit(g.pose(), 0);
	}

	/** A line of text that shrinks or is cut to the width. */
	public static void text(GuiGraphics g, Font font, Component text, int x, int y,
			int width, int color) {
		TextFit.box(g, font, text, x, y, width, 8, color);
	}
}
