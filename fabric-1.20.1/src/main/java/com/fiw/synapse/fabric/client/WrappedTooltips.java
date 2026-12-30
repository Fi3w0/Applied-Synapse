package com.fiw.synapse.fabric.client;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.fiw.synapse.AppliedSynapse;

import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;

/**
 * Breaks the lines of our tooltips where they would leave the window, by the same sums as Forge does for every
 * tooltip. Those of other mods and of the game stay as they are.
 */
public final class WrappedTooltips {
	private static final int FROM_MOUSE = 12;
	private static final int EDGE = 4;
	/** The lines last made for one of our items. */
	private static WeakReference<List<Component>> ours = new WeakReference<>(null);

	static void register() {
		ItemTooltipCallback.EVENT.register((stack, context, lines) -> {
			if (BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals(AppliedSynapse.MOD_ID)) {
				ours = new WeakReference<>(lines);
			}
		});
	}

	public static List<Component> wrap(Font font, List<Component> lines, int mouseX) {
		var screen = Minecraft.getInstance().screen;
		if (lines != ours.get() && (screen == null || !screen.getClass().getName().startsWith("com.fiw.synapse."))) {
			return lines;
		}
		int window = Minecraft.getInstance().getWindow().getGuiScaledWidth();
		int width = lines.stream().mapToInt(font::width).max().orElse(0);
		if (mouseX + FROM_MOUSE + width + EDGE <= window || mouseX - FROM_MOUSE - EDGE - width >= EDGE) {
			return lines;
		}
		int room = mouseX > window / 2 ? mouseX - FROM_MOUSE - 2 * EDGE : window - FROM_MOUSE - EDGE - mouseX;
		List<Component> wrapped = new ArrayList<>();
		for (Component line : lines) {
			var parts = font.getSplitter().splitLines(line, room, Style.EMPTY);
			if (parts.isEmpty()) {
				wrapped.add(line);
			}
			parts.forEach(part -> wrapped.add(component(part)));
		}
		return wrapped;
	}

	private static Component component(FormattedText text) {
		var whole = Component.empty();
		text.visit((style, piece) -> {
			whole.append(Component.literal(piece).withStyle(style));
			return Optional.empty();
		}, Style.EMPTY);
		return whole;
	}

	private WrappedTooltips() {
	}
}
