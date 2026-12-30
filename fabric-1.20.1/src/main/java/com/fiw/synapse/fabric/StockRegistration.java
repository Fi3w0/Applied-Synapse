package com.fiw.synapse.fabric;

import java.util.List;

import com.fiw.synapse.stock.CompressionRecipes;
import com.fiw.synapse.stock.CopyStockContentsFunction;
import com.fiw.synapse.stock.DecompressionPatternItem;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlock;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.fiw.synapse.stock.StockKeeperMenu;
import com.fiw.synapse.stock.StockRulePayload;

import net.fabricmc.fabric.api.event.lifecycle.v1.CommonLifecycleEvents;

import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;

import appeng.api.upgrades.Upgrades;
import appeng.core.definitions.AEItems;

/** Registry entries and packets of the ME Stock Keeper. */
final class StockRegistration {
	private static final String NAME = "me_stock_keeper";

	static void register() {
		StockContent.exporter = new NeighbourExporter();
		var machine = Registers.machine(NAME, StockKeeperBlock::new, StockKeeperBlockEntity::new);
		StockContent.block = machine.block();
		StockContent.blockEntity = machine.entity();
		StockContent.menu = Registers.menu(NAME, StockKeeperMenu::new);
		StockContent.copyStockContents = Registers.LOOT_FUNCTIONS.register("copy_stock_contents",
				() -> new LootItemFunctionType(CopyStockContentsFunction.SERIALIZER));
		var pattern = Registers.item("decompression_pattern", DecompressionPatternItem::new);
		StockContent.patternItem = pattern::get;
		SynapseTab.show(pattern, List::of);
		Upgrades.add(AEItems.SPEED_CARD, machine.block().get(), StockKeeperBlockEntity.UPGRADE_SLOTS);
		Payloads.toServer(StockRulePayload.class, StockRulePayload.STREAM_CODEC);
		CommonLifecycleEvents.TAGS_LOADED.register((registries, client) -> CompressionRecipes.recipesChanged());
	}

	private StockRegistration() {
	}
}
