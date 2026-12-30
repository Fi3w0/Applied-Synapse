package com.fiw.synapse.forge;

import java.util.List;

import com.fiw.synapse.stock.CompressionRecipes;
import com.fiw.synapse.stock.CopyStockContentsFunction;
import com.fiw.synapse.stock.DecompressionPatternItem;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlock;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.fiw.synapse.stock.StockKeeperMenu;
import com.fiw.synapse.stock.StockRulePayload;

import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TagsUpdatedEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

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
		StockContent.copyStockContents = Registers.LOOT_FUNCTIONS.register("copy_stock_contents",
				() -> new LootItemFunctionType(CopyStockContentsFunction.SERIALIZER));
		var pattern = Registers.item("decompression_pattern", DecompressionPatternItem::new);
		StockContent.patternItem = pattern::get;
		SynapseTab.show(pattern, List::of);
		bus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(
				() -> Upgrades.add(AEItems.SPEED_CARD, machine.block().get(), StockKeeperBlockEntity.UPGRADE_SLOTS)));
		Payloads.toServer(StockRulePayload.class, StockRulePayload.STREAM_CODEC);
		MinecraftForge.EVENT_BUS.addListener((TagsUpdatedEvent event) -> CompressionRecipes.recipesChanged());
	}

	private StockRegistration() {
	}
}
