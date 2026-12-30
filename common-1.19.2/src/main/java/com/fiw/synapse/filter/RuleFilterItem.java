package com.fiw.synapse.filter;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.card.HeldCardItem;
import com.fiw.synapse.core.filter.RuleFilter;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * The Rule Filter card. Use it in the main hand to edit its rules; put it in a Rule bus to
 * apply them. As an AE2 upgrade card it lists where it fits and shift-uses into a bus.
 */
public final class RuleFilterItem extends HeldCardItem {
	private static final int TOOLTIP_RULES = 4;

	public RuleFilterItem(Properties properties) {
		super(properties, RuleFilterMenu::new);
	}

	public static RuleFilter filter(ItemStack stack) {
		RuleFilter filter = FilterContent.data.get(stack);
		return filter == null ? RuleFilter.EMPTY : filter;
	}

	public static void setFilter(ItemStack stack, RuleFilter filter) {
		if (filter.equals(RuleFilter.EMPTY)) {
			FilterContent.data.remove(stack);
		} else {
			FilterContent.data.set(stack, filter);
		}
	}

	@Override
	public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flags) {
		RuleFilter filter = filter(stack);
		if (filter.rules().isEmpty()) {
			lines.add(Component.translatable("item.applied_synapse.rule_filter.empty").withStyle(ChatFormatting.GRAY));
		}
		for (int i = 0; i < Math.min(TOOLTIP_RULES, filter.rules().size()); i++) {
			lines.add(RuleText.shortLine(filter.rules().get(i)).withStyle(ChatFormatting.GRAY));
		}
		if (filter.rules().size() > TOOLTIP_RULES) {
			lines.add(Component.translatable("item.applied_synapse.rule_filter.more",
					filter.rules().size() - TOOLTIP_RULES).withStyle(ChatFormatting.DARK_GRAY));
		}
		lines.add(Component.translatable(filter.invert() ? "item.applied_synapse.rule_filter.else_allow"
				: "item.applied_synapse.rule_filter.else_deny").withStyle(ChatFormatting.DARK_GRAY));
		super.appendHoverText(stack, level, lines, flags);
	}
}
