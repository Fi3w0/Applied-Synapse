package com.fiw.synapse.stock;

import java.util.function.Supplier;

import com.fiw.synapse.core.StockSettings;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** Registered objects of the ME Stock Keeper. The loader module fills these in. */
public final class StockContent {
	public static Supplier<Block> block;
	public static Supplier<Item> patternItem;
	public static Supplier<BlockEntityType<StockKeeperBlockEntity>> blockEntity;
	public static Supplier<MenuType<StockKeeperMenu>> menu;
	public static Supplier<DataComponentType<DecompressionData>> patternData;
	public static Supplier<DataComponentType<StoredContents>> storedContents;
	/** The rules on a Memory Card. */
	public static Supplier<DataComponentType<StockRules.Snapshot>> exportedRules;
	public static Supplier<StockSettings> settings = () -> StockSettings.DEFAULT;

	public static ItemExporter exporter = (level, from, key, amount, mode) -> 0;

	private StockContent() {
	}
}
