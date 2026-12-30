package com.fiw.synapse.gametest;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntSupplier;
import java.util.stream.IntStream;

import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.base.CombinedStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.base.SingleVariantStorage;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** A lectern that offers an inventory only while a test says so. No block state or block entity changes. */
final class SwitchableInventory {
	private static final Map<BlockPos, Storage<ItemVariant>> OFFERED = new ConcurrentHashMap<>();

	static void register() {
		ItemStorage.SIDED.registerForBlockEntity((lectern, side) -> OFFERED.get(lectern.getBlockPos()), BlockEntityType.LECTERN);
	}

	/** Swaps in a new inventory with this much gold, or none at all for 0. */
	static void offer(GameTestHelper helper, BlockPos relative, int gold) {
		BlockPos pos = helper.absolutePos(relative);
		if (gold == 0) {
			OFFERED.remove(pos);
		} else {
			OFFERED.put(pos, new Slot(Items.GOLD_INGOT, gold, false));
		}
		helper.getLevel().updateNeighborsAt(pos, helper.getLevel().getBlockState(pos).getBlock());
	}

	/**
	 * Two slots of iron that each say they hold the largest int, as bottomless storage of other
	 * mods does. Each really holds {@code each}, takes more up to a stack, and runs out.
	 * Returns a count of what is really there.
	 */
	static IntSupplier offerBottomless(GameTestHelper helper, BlockPos relative, int each) {
		var slots = IntStream.range(0, 2).mapToObj(i -> new Slot(Items.IRON_INGOT, each, true)).toList();
		OFFERED.put(helper.absolutePos(relative), new CombinedStorage<>(slots));
		return () -> slots.stream().mapToInt(slot -> (int) slot.amount).sum();
	}

	private static final class Slot extends SingleVariantStorage<ItemVariant> {
		private final boolean bottomless;

		private Slot(ItemLike item, int count, boolean bottomless) {
			this.variant = ItemVariant.of(item);
			this.amount = count;
			this.bottomless = bottomless;
		}

		@Override
		public long getAmount() {
			return bottomless && amount > 0 ? Integer.MAX_VALUE : amount;
		}

		@Override
		protected ItemVariant getBlankVariant() {
			return ItemVariant.blank();
		}

		@Override
		protected long getCapacity(ItemVariant item) {
			return 64;
		}
	}

	private SwitchableInventory() {
	}
}
