package com.fiw.synapse.crafting.queue;

import java.util.function.Supplier;

import com.fiw.synapse.core.queue.CraftingQueueRules;

import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** Registry holders and server settings for the ME Crafting Queue block. */
public final class CraftingQueueContent {
	public static Supplier<Block> block;
	public static Supplier<BlockEntityType<CraftingQueueBlockEntity>> blockEntity;
	public static Supplier<MenuType<CraftingQueueMenu>> menu;
	public static Supplier<Settings> settings = () -> Settings.DEFAULTS;

	public record Settings(int maxQueueSize, int checkIntervalTicks, double dispatchEnergyCost) {
		public static final Settings DEFAULTS = new Settings(
				CraftingQueueRules.DEFAULT_MAX_QUEUE,
				CraftingQueueRules.DEFAULT_CHECK_INTERVAL,
				CraftingQueueRules.DEFAULT_DISPATCH_ENERGY);
	}

	private CraftingQueueContent() {
	}
}
