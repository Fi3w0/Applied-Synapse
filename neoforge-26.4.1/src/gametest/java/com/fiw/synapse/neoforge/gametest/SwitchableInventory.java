package com.fiw.synapse.neoforge.gametest;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.fiw.synapse.AppliedSynapse;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;

/**
 * A lodestone that offers an inventory only while a test says so. Nothing but the capability
 * changes: no block state, block entity or neighbour update tells a bus about it.
 */
@EventBusSubscriber(modid = AppliedSynapse.MOD_ID)
final class SwitchableInventory {
	private static final Map<BlockPos, ItemStacksResourceHandler> OFFERED = new ConcurrentHashMap<>();

	@SubscribeEvent
	static void capabilities(RegisterCapabilitiesEvent event) {
		event.registerBlock(Capabilities.Item.BLOCK, (level, pos, state, be, side) -> OFFERED.get(pos),
				Blocks.LODESTONE);
	}

	/** Swaps in a new inventory with this much gold, or none at all for 0. */
	static void offer(GameTestHelper helper, BlockPos relative, int gold) {
		BlockPos pos = helper.absolutePos(relative);
		if (gold == 0) {
			OFFERED.remove(pos);
		} else {
			ItemStacksResourceHandler inventory = new ItemStacksResourceHandler(1);
			inventory.set(0, ItemResource.of(new ItemStack(Items.GOLD_INGOT)), gold);
			OFFERED.put(pos, inventory);
		}
		helper.getLevel().invalidateCapabilities(pos);
	}

	/**
	 * Two slots of iron that each say they hold the largest long, as bottomless storage of other
	 * mods does. Each really holds {@code each}, takes more up to a stack, and runs out.
	 */
	static ItemStacksResourceHandler offerBottomless(GameTestHelper helper, BlockPos relative, int each) {
		BlockPos pos = helper.absolutePos(relative);
		ItemStacksResourceHandler inventory = new ItemStacksResourceHandler(2) {
			@Override
			public long getAmountAsLong(int slot) {
				return super.getAmountAsLong(slot) > 0 ? Long.MAX_VALUE : 0;
			}
		};
		for (int slot = 0; slot < 2; slot++) {
			inventory.set(slot, ItemResource.of(new ItemStack(Items.IRON_INGOT)), each);
		}
		OFFERED.put(pos, inventory);
		helper.getLevel().invalidateCapabilities(pos);
		return inventory;
	}

	private SwitchableInventory() {
	}
}
