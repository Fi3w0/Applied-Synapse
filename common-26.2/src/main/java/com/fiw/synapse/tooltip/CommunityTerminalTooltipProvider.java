package com.fiw.synapse.tooltip;

import com.fiw.synapse.community.CommunityTerminalPart;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import appeng.api.integrations.igtooltip.TooltipBuilder;
import appeng.api.integrations.igtooltip.TooltipContext;
import appeng.api.integrations.igtooltip.providers.BodyProvider;
import appeng.api.integrations.igtooltip.providers.ServerDataProvider;

/** The Community Terminal in Jade and WTHIT: how much is public and what the player took today. */
public final class CommunityTerminalTooltipProvider
		implements ServerDataProvider<CommunityTerminalPart>, BodyProvider<CommunityTerminalPart> {
	@Override
	public void provideServerData(Player player, CommunityTerminalPart part, CompoundTag data) {
		boolean ring = TooltipFormat.putRing(data, player);
		data.putInt("ct_public", part.publicKeys().size());
		if (ring && player != null) {
			data.putLong("ct_used", part.takenToday(player));
			data.putLong("ct_limit", part.limits().total());
		}
	}

	@Override
	public void buildTooltip(CommunityTerminalPart part, TooltipContext context, TooltipBuilder tooltip) {
		CompoundTag data = context.serverData();
		if (!data.contains("ct_public")) {
			return;
		}
		tooltip.addLine(Component.translatable(TooltipFormat.KEY + "community.public", data.getIntOr("ct_public", 0)));
		if (TooltipFormat.hasRing(data) && data.getLongOr("ct_limit", 0L) > 0) {
			tooltip.addLine(Component.translatable(TooltipFormat.KEY + "community.used",
					data.getLongOr("ct_used", 0L), data.getLongOr("ct_limit", 0L)).withStyle(ChatFormatting.AQUA));
		}
	}
}
