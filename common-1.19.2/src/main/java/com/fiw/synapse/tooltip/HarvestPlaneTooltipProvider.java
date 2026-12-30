package com.fiw.synapse.tooltip;

import net.minecraft.server.level.ServerPlayer;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.farming.HarvestPlanePart;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import appeng.api.integrations.igtooltip.TooltipBuilder;
import appeng.api.integrations.igtooltip.TooltipContext;
import appeng.api.integrations.igtooltip.providers.BodyProvider;
import appeng.api.integrations.igtooltip.providers.ServerDataProvider;
import appeng.core.definitions.AEItems;

/** The Harvest Plane in Jade and WTHIT: its modules, the field they work on and why it stands still. */
public final class HarvestPlaneTooltipProvider
		implements ServerDataProvider<HarvestPlanePart>, BodyProvider<HarvestPlanePart> {
	@Override
	public void provideServerData(ServerPlayer player, HarvestPlanePart part, CompoundTag data) {
		boolean ring = TooltipFormat.putRing(data, player);
		boolean crop = part.isUpgradedWith(FarmingContent.cropHarvesterModule.get());
		data.putBoolean("hp_tree", part.isUpgradedWith(FarmingContent.treeFellerModule.get()));
		data.putBoolean("hp_crop", crop);
		data.putBoolean("hp_replant", crop && part.isUpgradedWith(FarmingContent.replantModule.get()));
		int range = part.getInstalledUpgrades(FarmingContent.rangeCard.get());
		int radius = FarmingContent.settings.get().radius(range);
		data.putInt("hp_side", radius * 2 + 1);
		data.putString("hp_stuck", part.lacksPower() ? "power" : part.lacksRoom() ? "room" : "");
		if (ring) {
			data.putInt("hp_speed", part.getInstalledUpgrades(AEItems.SPEED_CARD));
			data.putInt("hp_range", range);
		}
	}

	@Override
	public void buildTooltip(HarvestPlanePart part, TooltipContext context, TooltipBuilder tooltip) {
		CompoundTag data = context.serverData();
		if (!data.contains("hp_side")) {
			return;
		}
		boolean tree = data.getBoolean("hp_tree");
		boolean crop = data.getBoolean("hp_crop");
		if (!tree && !crop) {
			tooltip.addLine(Component.translatable(TooltipFormat.KEY + "plane.no_module").withStyle(ChatFormatting.GOLD));
		} else {
			String mode = tree && crop ? "both" : tree ? "tree" : "crop";
			int side = (data.contains("hp_side") ? data.getInt("hp_side") : 1);
			tooltip.addLine(Component.translatable(TooltipFormat.KEY + "plane." + mode, side, side));
			String stuck = data.getString("hp_stuck");
			if (!stuck.isEmpty()) {
				tooltip.addLine(Component.translatable(TooltipFormat.KEY + "plane.stuck_" + stuck).withStyle(ChatFormatting.RED));
			}
			if (data.getBoolean("hp_replant")) {
				tooltip.addLine(Component.translatable(TooltipFormat.KEY + "plane.replant").withStyle(ChatFormatting.GREEN));
			}
		}
		if (TooltipFormat.hasRing(data)) {
			tooltip.addLine(Component.translatable(TooltipFormat.KEY + "plane.cards",
					data.getInt("hp_speed"), data.getInt("hp_range")).withStyle(ChatFormatting.AQUA));
		}
	}
}
