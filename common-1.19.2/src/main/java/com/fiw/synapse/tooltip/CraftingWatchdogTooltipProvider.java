package com.fiw.synapse.tooltip;

import net.minecraft.server.level.ServerPlayer;
import com.fiw.synapse.crafting.CraftingWatchdogPart;
import com.fiw.synapse.crafting.WatchdogReport;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import appeng.api.integrations.igtooltip.TooltipBuilder;
import appeng.api.integrations.igtooltip.TooltipContext;
import appeng.api.integrations.igtooltip.providers.BodyProvider;
import appeng.api.integrations.igtooltip.providers.ServerDataProvider;

/** The Crafting Watchdog in Jade and WTHIT: which job is stuck and what it waits for. */
public final class CraftingWatchdogTooltipProvider
		implements ServerDataProvider<CraftingWatchdogPart>, BodyProvider<CraftingWatchdogPart> {
	@Override
	public void provideServerData(ServerPlayer player, CraftingWatchdogPart part, CompoundTag data) {
		boolean ring = TooltipFormat.putRing(data, player);
		WatchdogReport report = part.report();
		data.putBoolean("wd_stuck", report.stuck());
		data.putInt("wd_running", report.running());
		if (report.job() != null) {
			TooltipFormat.putName(data, "wd_job", report.job().what().getDisplayName());
			data.putLong("wd_secs", report.ticks() / 20);
			if (report.waitingFor() != null) {
				TooltipFormat.putName(data, "wd_wait", report.waitingFor().getDisplayName());
			}
		}
		if (ring) {
			data.putInt("wd_threshold", part.seconds());
		}
	}

	@Override
	public void buildTooltip(CraftingWatchdogPart part, TooltipContext context, TooltipBuilder tooltip) {
		CompoundTag data = context.serverData();
		if (!data.contains("wd_running")) {
			return;
		}
		if (data.getBoolean("wd_stuck")) {
			Component job = TooltipFormat.name(data, "wd_job");
			long secs = data.getLong("wd_secs");
			tooltip.addLine(Component.translatable(TooltipFormat.KEY + "watchdog.stuck", job, TimeText.ofSeconds(secs))
					.withStyle(ChatFormatting.RED));
			if (data.contains("wd_wait")) {
				tooltip.addLine(Component.translatable(TooltipFormat.KEY + "watchdog.waiting",
						TooltipFormat.name(data, "wd_wait")).withStyle(ChatFormatting.GOLD));
			} else {
				tooltip.addLine(Component.translatable(TooltipFormat.KEY + "watchdog.no_push").withStyle(ChatFormatting.GOLD));
			}
		} else if (data.getInt("wd_running") > 0) {
			tooltip.addLine(Component.translatable(TooltipFormat.KEY + "watchdog.watching", data.getInt("wd_running"))
					.withStyle(ChatFormatting.GRAY));
		}
		if (TooltipFormat.hasRing(data) && data.contains("wd_threshold")) {
			tooltip.addLine(Component.translatable(TooltipFormat.KEY + "watchdog.threshold",
					TimeText.ofSeconds((data.contains("wd_threshold") ? data.getInt("wd_threshold") : 60)))
					.withStyle(ChatFormatting.AQUA));
		}
	}
}
