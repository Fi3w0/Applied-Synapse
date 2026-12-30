package com.fiw.synapse.ring.feed;

import java.util.List;

import com.fiw.synapse.card.HeldCardItem;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** The Auto-feed Card. It keeps its {@link FeedSettings}; using it in the main hand opens them. */
public final class FeedCardItem extends HeldCardItem {
	public FeedCardItem(Properties properties) {
		super(properties, FeedMenu::new);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flags) {
		lines.add(Component.translatable(getDescriptionId() + ".tooltip").withStyle(ChatFormatting.GRAY));
		lines.add(Component.translatable(getDescriptionId() + ".mode",
				Component.translatable("gui.applied_synapse.auto_feed.mode." + FeedSettings.of(stack).mode().id()))
				.withStyle(ChatFormatting.GRAY));
		super.appendHoverText(stack, context, lines, flags);
	}
}
