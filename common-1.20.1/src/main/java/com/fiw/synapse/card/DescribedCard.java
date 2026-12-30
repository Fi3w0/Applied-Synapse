package com.fiw.synapse.card;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import appeng.items.materials.UpgradeCardItem;

/**
 * An upgrade card that says in one line what it does, above AE2's list of what takes it. The
 * line is the item's translation key plus ".tooltip".
 */
public final class DescribedCard extends UpgradeCardItem {
	private final Object[] details;

	public DescribedCard(Properties properties) {
		this(properties, new Object[0]);
	}

	public DescribedCard(Properties properties, Object... details) {
		super(properties);
		this.details = details;
	}

	@Override
	public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flags) {
		lines.add(Component.translatable(getDescriptionId() + ".tooltip", details).withStyle(ChatFormatting.GRAY));
		super.appendHoverText(stack, level, lines, flags);
	}
}
