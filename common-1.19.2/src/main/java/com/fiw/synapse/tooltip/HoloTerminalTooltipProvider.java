package com.fiw.synapse.tooltip;

import net.minecraft.server.level.ServerPlayer;
import com.fiw.synapse.holo.HoloTerminalBlockEntity;
import com.fiw.synapse.security.GuardRules;
import com.fiw.synapse.security.NetworkGuard;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import appeng.api.integrations.igtooltip.TooltipBuilder;
import appeng.api.integrations.igtooltip.TooltipContext;
import appeng.api.integrations.igtooltip.providers.BodyProvider;
import appeng.api.integrations.igtooltip.providers.ServerDataProvider;

/** The Holo Terminal in Jade and WTHIT: how many types the network holds, for those who may see it. */
public final class HoloTerminalTooltipProvider
		implements ServerDataProvider<HoloTerminalBlockEntity>, BodyProvider<HoloTerminalBlockEntity> {
	@Override
	public void provideServerData(ServerPlayer player, HoloTerminalBlockEntity terminal, CompoundTag data) {
		boolean online = terminal.node().isActive();
		data.putBoolean("ht_online", online);
		if (!online) {
			return;
		}
		boolean lockdown = terminal.isLockdown();
		data.putBoolean("ht_lockdown", lockdown);
		NetworkGuard guard = GuardRules.guardOf(terminal.getActionableNode());
		boolean allowed = guard == null || player != null && guard.mayUse(player.getUUID());
		if (!lockdown && allowed) {
			data.putInt("ht_types", terminal.totalTypes());
		}
	}

	@Override
	public void buildTooltip(HoloTerminalBlockEntity terminal, TooltipContext context, TooltipBuilder tooltip) {
		CompoundTag data = context.serverData();
		if (!data.contains("ht_online")) {
			return;
		}
		if (!data.getBoolean("ht_online")) {
			tooltip.addLine(Component.translatable(TooltipFormat.KEY + "holo.offline").withStyle(ChatFormatting.RED));
			return;
		}
		if (data.getBoolean("ht_lockdown")) {
			tooltip.addLine(Component.translatable(TooltipFormat.KEY + "holo.lockdown").withStyle(ChatFormatting.RED));
			return;
		}
		if (data.contains("ht_types")) {
			tooltip.addLine(Component.translatable(TooltipFormat.KEY + "holo.types", data.getInt("ht_types"))
					.withStyle(ChatFormatting.GRAY));
		}
	}
}
