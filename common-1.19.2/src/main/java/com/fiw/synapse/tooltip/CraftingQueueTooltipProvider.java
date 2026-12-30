package com.fiw.synapse.tooltip;

import net.minecraft.server.level.ServerPlayer;
import com.fiw.synapse.crafting.queue.CraftingQueueBlockEntity;
import com.fiw.synapse.crafting.queue.QueuedCraft;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import appeng.api.integrations.igtooltip.TooltipBuilder;
import appeng.api.integrations.igtooltip.TooltipContext;
import appeng.api.integrations.igtooltip.providers.BodyProvider;
import appeng.api.integrations.igtooltip.providers.ServerDataProvider;

/** The Crafting Queue in Jade and WTHIT: how many crafts wait, the next one and the last problem. */
public final class CraftingQueueTooltipProvider
		implements ServerDataProvider<CraftingQueueBlockEntity>, BodyProvider<CraftingQueueBlockEntity> {
	@Override
	public void provideServerData(ServerPlayer player, CraftingQueueBlockEntity queue, CompoundTag data) {
		boolean ring = TooltipFormat.putRing(data, player);
		var jobs = queue.queue();
		data.putInt("cq_count", jobs.size());
		if (!jobs.isEmpty()) {
			QueuedCraft next = jobs.get(0);
			TooltipFormat.putName(data, "cq_next", next.what().getDisplayName());
			data.putString("cq_amt", TooltipFormat.amount(next.what(), next.amount()));
		}
		if (queue.lastError() && !queue.lastStatus().getString().isEmpty()) {
			TooltipFormat.putName(data, "cq_err", queue.lastStatus());
		}
		if (ring) {
			data.putInt("cq_busy", queue.cpus().busy());
			data.putInt("cq_cpus", queue.cpus().total());
		}
	}

	@Override
	public void buildTooltip(CraftingQueueBlockEntity queue, TooltipContext context, TooltipBuilder tooltip) {
		CompoundTag data = context.serverData();
		if (!data.contains("cq_count")) {
			return;
		}
		int count = data.getInt("cq_count");
		tooltip.addLine(Component.translatable(TooltipFormat.KEY + "queue.count", count));
		if (data.contains("cq_next")) {
			tooltip.addLine(Component.translatable(TooltipFormat.KEY + "queue.next",
					TooltipFormat.name(data, "cq_next"), data.getString("cq_amt"))
					.withStyle(ChatFormatting.GRAY));
		}
		if (data.contains("cq_err")) {
			tooltip.addLine(TooltipFormat.name(data, "cq_err").copy().withStyle(ChatFormatting.RED));
		}
		if (TooltipFormat.hasRing(data) && data.contains("cq_cpus")) {
			tooltip.addLine(Component.translatable(TooltipFormat.KEY + "queue.cpus",
					data.getInt("cq_busy"), data.getInt("cq_cpus")).withStyle(ChatFormatting.AQUA));
		}
	}
}
