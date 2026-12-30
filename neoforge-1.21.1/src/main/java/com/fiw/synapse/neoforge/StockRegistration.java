package com.fiw.synapse.neoforge;

import java.util.List;

import com.fiw.synapse.stock.CompressionRecipes;
import com.fiw.synapse.stock.DecompressionData;
import com.fiw.synapse.stock.DecompressionPattern;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlock;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.fiw.synapse.stock.StockKeeperMenu;
import com.fiw.synapse.stock.StockRulePayload;
import com.fiw.synapse.stock.StockRules;
import com.fiw.synapse.stock.StoredContents;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.TagsUpdatedEvent;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.upgrades.Upgrades;
import appeng.core.definitions.AEItems;

/** Registry entries and packets of the ME Stock Keeper. */
final class StockRegistration {
	private static final String NAME = "me_stock_keeper";

	static void register(IEventBus bus) {
		StockContent.exporter = new NeighbourExporter();
		var machine = Registers.machine(NAME, StockKeeperBlock::new, StockKeeperBlockEntity::new);
		StockContent.block = machine.block();
		StockContent.blockEntity = machine.entity();
		StockContent.menu = Registers.menu(NAME, StockKeeperMenu::new);
		var pattern = Registers.ITEMS.registerItem("decompression_pattern", properties -> PatternDetailsHelper
				.encodedPatternItemBuilder(DecompressionPattern::new).itemProperties(properties).build());
		StockContent.patternItem = pattern::get;
		SynapseTab.show(pattern, List::of);
		StockContent.patternData = Registers.component("decompression", DecompressionData.CODEC,
				DecompressionData.STREAM_CODEC);
		StockContent.storedContents = Registers.component("stored_contents", StoredContents.CODEC,
				StoredContents.STREAM_CODEC, new StoredContents(List.of()));
		StockContent.exportedRules = Registers.component("exported_stock_rules", StockRules.Snapshot.CODEC,
				StockRules.Snapshot.STREAM_CODEC);
		bus.addListener(FMLCommonSetupEvent.class, event -> event.enqueueWork(
				() -> Upgrades.add(AEItems.SPEED_CARD, machine.block().get(), StockKeeperBlockEntity.UPGRADE_SLOTS)));
		Payloads.toServer(bus, StockRulePayload.TYPE, StockRulePayload.STREAM_CODEC);
		NeoForge.EVENT_BUS.addListener((TagsUpdatedEvent event) -> CompressionRecipes.recipesChanged());
	}

	private StockRegistration() {
	}
}
