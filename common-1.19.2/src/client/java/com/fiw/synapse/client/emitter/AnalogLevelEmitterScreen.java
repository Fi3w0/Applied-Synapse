package com.fiw.synapse.client.emitter;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import java.util.function.LongConsumer;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.client.TextFit;
import com.fiw.synapse.client.TypedText;
import com.fiw.synapse.client.ae.AePaint;
import com.fiw.synapse.client.ae.SynapseScreen;
import com.fiw.synapse.client.ae.TypedNumber;
import com.fiw.synapse.core.UnitAmount;
import com.fiw.synapse.emitter.AnalogLevelEmitterMenu;

import com.fiw.synapse.client.compat.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.AmountFormat;
import appeng.api.stacks.GenericStack;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.AETextField;
import appeng.menu.SlotSemantics;
import appeng.menu.slot.AppEngSlot;

/** The watched item, a meter with the 15 signal strengths, and the stock at each end of it. */
public class AnalogLevelEmitterScreen extends SynapseScreen<AnalogLevelEmitterMenu> {
	private static final String KEY = "gui.applied_synapse.analog_level_emitter.";
	private static final int STEPS = 15;
	private static final int METER_Y = 42;

	private final AETextField lower;
	private final AETextField upper;

	public AnalogLevelEmitterScreen(AnalogLevelEmitterMenu menu, Inventory inventory, Component title,
			ScreenStyle style) {
		super(menu, inventory, title, style);
		lower = boundField("lower", menu.lower(), menu::setLower);
		upper = boundField("upper", menu.upper(), menu::setUpper);
		((AppEngSlot) menu.getSlots(SlotSemantics.CONFIG).get(0))
				.setEmptyTooltip(List.of(Component.translatable(KEY + "slot_tip")));
	}

	private AETextField boundField(String id, long value, LongConsumer apply) {
		AETextField field = addText(id, Component.translatable(KEY + id), Component.empty(), 20);
		TypedText.show(field, Long.toString(value));
		field.setResponder(text -> TypedNumber.parse(text, unit(watched())).ifPresent(apply));
		return field;
	}

	@Nullable
	private AEKey watched() {
		GenericStack stack = GenericStack.fromItemStack(menu.getSlots(SlotSemantics.CONFIG).get(0).getItem());
		return stack == null ? null : stack.what();
	}

	@Override
	protected void updateBeforeRender() {
		super.updateBeforeRender();
		update(lower, "lower", menu.lower());
		update(upper, "upper", menu.upper());
	}

	/** A bound left empty or unreadable was not taken: the field goes back to the one in use. */
	private void update(AETextField field, String id, long bound) {
		AEKey watched = watched();
		var typed = TypedNumber.parse(field.getValue(), unit(watched));
		if (!field.isFocused() && typed.orElse(-1) != bound) {
			TypedText.show(field, UnitAmount.show(bound, unit(watched)));
		}
		name(field, inUnits(Component.translatable(KEY + id), watched));
		mark(field, !field.isFocused() || typed.isPresent());
	}

	@Override
	public void drawFG(PoseStack poses, int offsetX, int offsetY, int mouseX, int mouseY) {
		GuiGraphics g = new GuiGraphics(poses);
		super.drawFG(poses, offsetX, offsetY, mouseX, mouseY);
		AEKey watched = watched();
		if (watched == null) {
			TextFit.box(g, font, Component.translatable(KEY + "no_filter"), 30, 18, 138, 18, text());
		} else {
			label(g, watched.getDisplayName(), 30, 18, 138);
			Component stock = menu.offline != null ? menu.offline
					: Component.translatable(KEY + "stock", watched.formatAmount(menu.stock, AmountFormat.FULL));
			TextFit.box(g, font, stock, 30, 28, 138, 8, menu.offline != null ? error() : text());
		}
		for (int step = 0; step < STEPS; step++) {
			AePaint.lamp(g, 8 + step * 9, METER_Y, step < menu.strength);
		}
		TextFit.box(g, font, Component.literal(menu.strength + "/" + STEPS), 144, METER_Y, 24, 8, text(),
				TextFit.Align.RIGHT);
		TextFit.box(g, font, inUnits(Component.translatable(KEY + "lower"), watched()), 8, 54, 76, 18, text());
		TextFit.box(g, font, inUnits(Component.translatable(KEY + "upper"), watched()), 92, 54, 76, 18, text());
	}

	@Override
	public void drawBG(PoseStack poses, int offsetX, int offsetY, int mouseX, int mouseY,
			float partialTicks) {
		GuiGraphics g = new GuiGraphics(poses);
		super.drawBG(poses, offsetX, offsetY, mouseX, mouseY, partialTicks);
		frames(g, offsetX, offsetY, SlotSemantics.CONFIG);
	}
}
