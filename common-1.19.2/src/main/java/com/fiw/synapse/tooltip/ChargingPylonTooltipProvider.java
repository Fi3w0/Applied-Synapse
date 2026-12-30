package com.fiw.synapse.tooltip;

import net.minecraft.server.level.ServerPlayer;
import com.fiw.synapse.pylon.ChargingPylonBlockEntity;
import com.fiw.synapse.pylon.PylonContent;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import appeng.api.integrations.igtooltip.TooltipBuilder;
import appeng.api.integrations.igtooltip.TooltipContext;
import appeng.api.integrations.igtooltip.providers.BodyProvider;
import appeng.api.integrations.igtooltip.providers.ServerDataProvider;

/** The Charging Pylon in Jade and WTHIT: whether it charges, and how far. */
public final class ChargingPylonTooltipProvider
		implements ServerDataProvider<ChargingPylonBlockEntity>, BodyProvider<ChargingPylonBlockEntity> {
	@Override
	public void provideServerData(ServerPlayer player, ChargingPylonBlockEntity pylon, CompoundTag data) {
		data.putBoolean("cp_online", pylon.node().isActive());
		data.putInt("cp_range", PylonContent.settings.get().range());
	}

	@Override
	public void buildTooltip(ChargingPylonBlockEntity pylon, TooltipContext context, TooltipBuilder tooltip) {
		CompoundTag data = context.serverData();
		if (!data.contains("cp_online")) {
			return;
		}
		boolean online = data.getBoolean("cp_online");
		tooltip.addLine(Component.translatable(TooltipFormat.KEY + (online ? "pylon.online" : "pylon.offline"),
				(data.contains("cp_range") ? data.getInt("cp_range") : 6)).withStyle(online ? ChatFormatting.GREEN : ChatFormatting.RED));
	}
}
