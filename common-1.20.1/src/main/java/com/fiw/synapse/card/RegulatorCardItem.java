package com.fiw.synapse.card;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.bus.BusContent;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * The Regulator Card: holds a number N that limits one Rule bus, counted for each item or
 * fluid separately. Use it in the main hand to set N.
 */
public final class RegulatorCardItem extends HeldCardItem {
	public static final int MAX_LIMIT = 9_999_999;

	public RegulatorCardItem(Properties properties) {
		super(properties, RegulatorMenu::new);
	}

	public static int limit(ItemStack stack) {
		Integer set = CardContent.regulatorLimit.get(stack);
		return set != null ? set : Math.min(MAX_LIMIT, BusContent.settings.get().regulatorDefault());
	}

	public static void setLimit(ItemStack stack, int value) {
		CardContent.regulatorLimit.set(stack, com.fiw.synapse.Numbers.clamp(value, 0, MAX_LIMIT));
	}

	@Override
	public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flags) {
		lines.add(Component.translatable("item.applied_synapse.regulator_card.limit", limit(stack))
				.withStyle(ChatFormatting.GRAY));
		lines.add(Component.translatable("item.applied_synapse.regulator_card.tooltip")
				.withStyle(ChatFormatting.GRAY));
		super.appendHoverText(stack, level, lines, flags);
	}
}
