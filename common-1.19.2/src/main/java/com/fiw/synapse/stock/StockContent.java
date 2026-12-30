package com.fiw.synapse.stock;

import java.util.List;
import java.util.function.Supplier;

import com.fiw.synapse.ItemTagData;
import com.fiw.synapse.core.StockSettings;

import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;

/** Registered objects of the ME Stock Keeper. The loader module fills these in. */
public final class StockContent {
	public static Supplier<Block> block;
	public static Supplier<Item> patternItem;
	public static Supplier<BlockEntityType<StockKeeperBlockEntity>> blockEntity;
	public static Supplier<MenuType<StockKeeperMenu>> menu;
	public static Supplier<LootItemFunctionType> copyStockContents;
	public static final ItemTagData<DecompressionData> patternData = new ItemTagData<>("decompression",
			DecompressionData.CODEC);
	public static final ItemTagData<StoredContents> storedContents = ItemTagData.lenient("stored_contents",
			StoredContents.CODEC, new StoredContents(List.of()));
	/** The rules on a Memory Card. */
	public static final ItemTagData<StockRules.Snapshot> exportedRules = new ItemTagData<>("exported_stock_rules",
			StockRules.Snapshot.CODEC);
	public static Supplier<StockSettings> settings = () -> StockSettings.DEFAULT;

	public static ItemExporter exporter = (level, from, key, amount, mode) -> 0;

	private StockContent() {
	}
}
