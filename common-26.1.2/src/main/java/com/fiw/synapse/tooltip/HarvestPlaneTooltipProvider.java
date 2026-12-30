package com.fiw.synapse.tooltip;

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
	public void provideServerData(Player player, HarvestPlanePart part, CompoundTag data) {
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
		boolean tree = data.getBooleanOr("hp_tree", false);
		boolean crop = data.getBooleanOr("hp_crop", false);
		if (!tree && !crop) {
			tooltip.addLine(Component.translatable(TooltipFormat.KEY + "plane.no_module").withStyle(ChatFormatting.GOLD));
		} else {
			String mode = tree && crop ? "both" : tree ? "tree" : "crop";
			int side = data.getIntOr("hp_side", 1);
			tooltip.addLine(Component.translatable(TooltipFormat.KEY + "plane." + mode, side, side));
			String stuck = data.getStringOr("hp_stuck", "");
			if (!stuck.isEmpty()) {
				tooltip.addLine(Component.translatable(TooltipFormat.KEY + "plane.stuck_" + stuck).withStyle(ChatFormatting.RED));
			}
			if (data.getBooleanOr("hp_replant", false)) {
				tooltip.addLine(Component.translatable(TooltipFormat.KEY + "plane.replant").withStyle(ChatFormatting.GREEN));
			}
		}
		if (TooltipFormat.hasRing(data)) {
			tooltip.addLine(Component.translatable(TooltipFormat.KEY + "plane.cards",
					data.getIntOr("hp_speed", 0), data.getIntOr("hp_range", 0)).withStyle(ChatFormatting.AQUA));
		}
	}
}
