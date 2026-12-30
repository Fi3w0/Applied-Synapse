package com.fiw.synapse.tooltip;

import net.minecraft.server.level.ServerPlayer;
import com.fiw.synapse.emitter.AnalogLevelEmitterPart;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import appeng.api.integrations.igtooltip.TooltipBuilder;
import appeng.api.integrations.igtooltip.TooltipContext;
import appeng.api.integrations.igtooltip.providers.BodyProvider;
import appeng.api.integrations.igtooltip.providers.ServerDataProvider;
import appeng.api.stacks.AEKey;

/** The Analog Level Emitter in Jade and WTHIT: the watched item and the signal it gives. */
public final class AnalogLevelEmitterTooltipProvider
		implements ServerDataProvider<AnalogLevelEmitterPart>, BodyProvider<AnalogLevelEmitterPart> {
	@Override
	public void provideServerData(ServerPlayer player, AnalogLevelEmitterPart part, CompoundTag data) {
		boolean ring = TooltipFormat.putRing(data, player);
		AEKey watched = part.watchedKey();
		if (watched != null) {
			TooltipFormat.putName(data, "ae_key", watched.getDisplayName());
			data.putInt("ae_str", part.strength());
			if (ring) {
				data.putString("ae_stock", TooltipFormat.amount(watched, part.stock()));
				data.putString("ae_lo", TooltipFormat.amount(watched, part.lower()));
				data.putString("ae_hi", TooltipFormat.amount(watched, part.upper()));
			}
		}
	}

	@Override
	public void buildTooltip(AnalogLevelEmitterPart part, TooltipContext context, TooltipBuilder tooltip) {
		CompoundTag data = context.serverData();
		if (!data.contains("ae_key")) {
			return;
		}
		tooltip.addLine(Component.translatable(TooltipFormat.KEY + "emitter.signal",
				TooltipFormat.name(data, "ae_key"), data.getInt("ae_str")));
		if (TooltipFormat.hasRing(data) && data.contains("ae_stock")) {
			tooltip.addLine(Component.translatable(TooltipFormat.KEY + "emitter.bounds",
					(data.contains("ae_stock") ? data.getString("ae_stock") : "0"), (data.contains("ae_lo") ? data.getString("ae_lo") : "0"), (data.contains("ae_hi") ? data.getString("ae_hi") : "0"))
					.withStyle(ChatFormatting.AQUA));
		}
	}
}
