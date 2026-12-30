package com.fiw.synapse.card;

import java.util.function.Consumer;

import com.fiw.synapse.bus.BusContent;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * The Regulator Card: holds a number N that limits one Rule bus, counted for each item or
 * fluid separately. Use it in the main hand to set N.
 */
public final class RegulatorCardItem extends HeldCardItem {
	public static final int MAX_LIMIT = 9_999_999;

	public RegulatorCardItem(Properties properties) {
		super(properties, RegulatorMenu::new);
	}

	/** N on the card, or the server default when it was never set. */
	public static int limit(ItemStack stack) {
		Integer set = stack.get(CardContent.regulatorLimit.get());
		return set != null ? set : Math.min(MAX_LIMIT, BusContent.settings.get().regulatorDefault());
	}

	public static void setLimit(ItemStack stack, int value) {
		stack.set(CardContent.regulatorLimit.get(), Math.clamp(value, 0, MAX_LIMIT));
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
			Consumer<Component> lines, TooltipFlag flags) {
		lines.accept(Component.translatable("item.applied_synapse.regulator_card.limit", limit(stack))
				.withStyle(ChatFormatting.GRAY));
		lines.accept(Component.translatable("item.applied_synapse.regulator_card.tooltip")
				.withStyle(ChatFormatting.GRAY));
		super.appendHoverText(stack, context, display, lines, flags);
	}
}
