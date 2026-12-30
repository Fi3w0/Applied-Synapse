package com.fiw.synapse.tooltip;

import net.minecraft.server.level.ServerPlayer;
import java.util.Locale;

import com.fiw.synapse.security.SecurityStationBlockEntity;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import appeng.api.integrations.igtooltip.TooltipBuilder;
import appeng.api.integrations.igtooltip.TooltipContext;
import appeng.api.integrations.igtooltip.providers.BodyProvider;
import appeng.api.integrations.igtooltip.providers.ServerDataProvider;

/** The Security Station in Jade and WTHIT: whether it guards the network, and whose it is. */
public final class SecurityStationTooltipProvider
		implements ServerDataProvider<SecurityStationBlockEntity>, BodyProvider<SecurityStationBlockEntity> {
	@Override
	public void provideServerData(ServerPlayer player, SecurityStationBlockEntity station, CompoundTag data) {
		boolean ring = TooltipFormat.putRing(data, player);
		data.putString("ss_status", station.status().name().toLowerCase(Locale.ROOT));
		var trust = station.trust();
		if (trust != null) {
			data.putString("ss_owner", trust.ownerName());
			if (ring && (station.mayManage(player) || trust.isTrusted(player.getUUID()))) {
				data.putInt("ss_trusted", trust.trusted().size());
			}
		}
	}

	@Override
	public void buildTooltip(SecurityStationBlockEntity station, TooltipContext context, TooltipBuilder tooltip) {
		CompoundTag data = context.serverData();
		if (!data.contains("ss_status")) {
			return;
		}
		String status = (data.contains("ss_status") ? data.getString("ss_status") : "offline");
		ChatFormatting color = "guarding".equals(status) ? ChatFormatting.GREEN : ChatFormatting.GOLD;
		tooltip.addLine(Component.translatable(TooltipFormat.KEY + "security." + status).withStyle(color));
		if (data.contains("ss_owner")) {
			tooltip.addLine(Component.translatable(TooltipFormat.KEY + "security.owner", data.getString("ss_owner"))
					.withStyle(ChatFormatting.GRAY));
		}
		if (TooltipFormat.hasRing(data) && data.contains("ss_trusted")) {
			tooltip.addLine(Component.translatable(TooltipFormat.KEY + "security.trusted", data.getInt("ss_trusted"))
					.withStyle(ChatFormatting.AQUA));
		}
	}
}
