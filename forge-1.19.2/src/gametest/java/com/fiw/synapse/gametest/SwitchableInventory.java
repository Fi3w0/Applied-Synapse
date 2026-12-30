package com.fiw.synapse.gametest;

import com.fiw.synapse.Stacks;
import net.minecraftforge.items.ItemStackHandler;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntSupplier;
import java.util.stream.IntStream;

import com.fiw.synapse.AppliedSynapse;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.items.IItemHandler;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * A lectern that offers an inventory only while a test says so. Nothing but the capability
 * changes, no block state or block entity. Forge has no other word for a new one than a neighbour update.
 */
@Mod.EventBusSubscriber(modid = AppliedSynapse.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
final class SwitchableInventory {
	private static final Map<BlockPos, ItemStackHandler> OFFERED = new ConcurrentHashMap<>();
	private static final Map<BlockPos, LazyOptional<IItemHandler>> GIVEN = new ConcurrentHashMap<>();

	@SubscribeEvent
	static void capabilities(AttachCapabilitiesEvent<BlockEntity> event) {
		if (!(event.getObject() instanceof LecternBlockEntity lectern)) {
			return;
		}
		event.addCapability(AppliedSynapse.id("switchable"), new ICapabilityProvider() {
			@Override
			public <T> LazyOptional<T> getCapability(Capability<T> wanted, @Nullable Direction side) {
				var inventory = OFFERED.get(lectern.getBlockPos());
				return wanted != ForgeCapabilities.ITEM_HANDLER || inventory == null ? LazyOptional.empty()
						: GIVEN.computeIfAbsent(lectern.getBlockPos(), pos -> LazyOptional.of(() -> inventory)).cast();
			}
		});
	}

	private static void changed(BlockPos pos) {
		var given = GIVEN.remove(pos);
		if (given != null) {
			given.invalidate();
		}
	}

	/** Swaps in a new inventory with this much gold, or none at all for 0. */
	static void offer(GameTestHelper helper, BlockPos relative, int gold) {
		BlockPos pos = helper.absolutePos(relative);
		if (gold == 0) {
			OFFERED.remove(pos);
		} else {
			ItemStackHandler inventory = new ItemStackHandler(1);
			inventory.setStackInSlot(0, new ItemStack(Items.GOLD_INGOT, gold));
			OFFERED.put(pos, inventory);
		}
		changed(pos);
		helper.getLevel().updateNeighborsAt(pos, helper.getLevel().getBlockState(pos).getBlock());
	}

	/**
	 * Two slots of iron that each say they hold the largest int, as bottomless storage of other
	 * mods does. Each really holds {@code each}, takes more up to a stack, and runs out.
	 * Returns a count of what is really there.
	 */
	static IntSupplier offerBottomless(GameTestHelper helper, BlockPos relative, int each) {
		BlockPos pos = helper.absolutePos(relative);
		ItemStackHandler inventory = new ItemStackHandler(2) {
			@Override
			public ItemStack getStackInSlot(int slot) {
				return Stacks.copy(super.getStackInSlot(slot), Integer.MAX_VALUE);
			}
		};
		for (int slot = 0; slot < 2; slot++) {
			inventory.setStackInSlot(slot, new ItemStack(Items.IRON_INGOT, each));
		}
		OFFERED.put(pos, inventory);
		changed(pos);
		return () -> IntStream.range(0, inventory.getSlots()).map(slot -> inventory.extractItem(slot, 64, true).getCount()).sum();
	}

	private SwitchableInventory() {
	}
}
