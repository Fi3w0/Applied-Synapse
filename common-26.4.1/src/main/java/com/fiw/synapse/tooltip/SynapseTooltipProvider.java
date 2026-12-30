package com.fiw.synapse.tooltip;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.bus.RuleIOBusPart;
import com.fiw.synapse.bus.RuleStorageBusPart;
import com.fiw.synapse.community.CommunityTerminalPart;
import com.fiw.synapse.crafting.CraftingWatchdogPart;
import com.fiw.synapse.crafting.queue.CraftingQueueBlock;
import com.fiw.synapse.crafting.queue.CraftingQueueBlockEntity;
import com.fiw.synapse.emitter.AnalogLevelEmitterPart;
import com.fiw.synapse.farming.HarvestPlanePart;
import com.fiw.synapse.holo.HoloTerminalBlock;
import com.fiw.synapse.holo.HoloTerminalBlockEntity;
import com.fiw.synapse.pylon.ChargingPylonBlock;
import com.fiw.synapse.pylon.ChargingPylonBlockEntity;
import com.fiw.synapse.security.SecurityStationBlock;
import com.fiw.synapse.security.SecurityStationBlockEntity;
import com.fiw.synapse.stock.StockKeeperBlock;
import com.fiw.synapse.stock.StockKeeperBlockEntity;

import appeng.api.integrations.igtooltip.ClientRegistration;
import appeng.api.integrations.igtooltip.CommonRegistration;
import appeng.api.integrations.igtooltip.PartTooltips;
import appeng.api.integrations.igtooltip.TooltipProvider;
import appeng.api.integrations.igtooltip.providers.BodyProvider;
import appeng.api.integrations.igtooltip.providers.ServerDataProvider;
import appeng.api.parts.IPart;

/**
 * Discovered by AE2's ServiceLoader ({@code META-INF/services/appeng.api.integrations.igtooltip.TooltipProvider})
 * to provide in-game tooltips for Jade and WTHIT without compiling against either mod.
 */
public final class SynapseTooltipProvider implements TooltipProvider {
	private static final StockKeeperTooltipProvider STOCK_KEEPER = new StockKeeperTooltipProvider();
	private static final SecurityStationTooltipProvider SECURITY_STATION = new SecurityStationTooltipProvider();
	private static final CraftingQueueTooltipProvider CRAFTING_QUEUE = new CraftingQueueTooltipProvider();
	private static final ChargingPylonTooltipProvider CHARGING_PYLON = new ChargingPylonTooltipProvider();
	private static final HoloTerminalTooltipProvider HOLO_TERMINAL = new HoloTerminalTooltipProvider();

	static {
		part(RuleIOBusPart.class, new RuleBusTooltipProvider.IoBus());
		part(RuleStorageBusPart.class, new RuleBusTooltipProvider.StorageBus());
		part(CraftingWatchdogPart.class, new CraftingWatchdogTooltipProvider());
		part(AnalogLevelEmitterPart.class, new AnalogLevelEmitterTooltipProvider());
		part(HarvestPlanePart.class, new HarvestPlaneTooltipProvider());
		part(CommunityTerminalPart.class, new CommunityTerminalTooltipProvider());
	}

	private static <P extends IPart, T extends ServerDataProvider<? super P> & BodyProvider<? super P>> void part(
			Class<P> type, T provider) {
		PartTooltips.addServerData(type, provider);
		PartTooltips.addBody(type, provider);
	}

	@Override
	public void registerCommon(CommonRegistration registration) {
		registration.addBlockEntityData(AppliedSynapse.id("stock_keeper"), StockKeeperBlockEntity.class, STOCK_KEEPER);
		registration.addBlockEntityData(AppliedSynapse.id("security_station"), SecurityStationBlockEntity.class,
				SECURITY_STATION);
		registration.addBlockEntityData(AppliedSynapse.id("crafting_queue"), CraftingQueueBlockEntity.class,
				CRAFTING_QUEUE);
		registration.addBlockEntityData(AppliedSynapse.id("charging_pylon"), ChargingPylonBlockEntity.class,
				CHARGING_PYLON);
		registration.addBlockEntityData(AppliedSynapse.id("holo_terminal"), HoloTerminalBlockEntity.class,
				HOLO_TERMINAL);
	}

	@Override
	public void registerClient(ClientRegistration registration) {
		registration.addBlockEntityBody(StockKeeperBlockEntity.class, StockKeeperBlock.class,
				AppliedSynapse.id("stock_keeper"), STOCK_KEEPER);
		registration.addBlockEntityBody(SecurityStationBlockEntity.class, SecurityStationBlock.class,
				AppliedSynapse.id("security_station"), SECURITY_STATION);
		registration.addBlockEntityBody(CraftingQueueBlockEntity.class, CraftingQueueBlock.class,
				AppliedSynapse.id("crafting_queue"), CRAFTING_QUEUE);
		registration.addBlockEntityBody(ChargingPylonBlockEntity.class, ChargingPylonBlock.class,
				AppliedSynapse.id("charging_pylon"), CHARGING_PYLON);
		registration.addBlockEntityBody(HoloTerminalBlockEntity.class, HoloTerminalBlock.class,
				AppliedSynapse.id("holo_terminal"), HOLO_TERMINAL);
	}
}
