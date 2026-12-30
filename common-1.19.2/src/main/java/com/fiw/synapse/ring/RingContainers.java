package com.fiw.synapse.ring;

import com.fiw.synapse.ring.terminal.RingTerminal;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import appeng.api.upgrades.IUpgradeInventory;

/**
 * Server-side containers of the ring screen. They read and write the worn ring's cards (and,
 * through {@link RingEquipSlot}, the ring slot) directly, so nothing is lost on close.
 */
final class RingContainers {
	private RingContainers() {
	}

	/** The card, battery and HUD slots of the worn ring; empty and closed when no ring is worn. */
	static Container cards(Player player) {
		return new Base(MeRingItem.ALL_SLOTS) {
			@Override
			public ItemStack getItem(int slot) {
				WornStack worn = Rings.worn(player);
				return worn == null ? ItemStack.EMPTY : MeRingItem.cards(worn.stack()).getStackInSlot(slot);
			}

			@Override
			public void setItem(int slot, ItemStack stack) {
				WornStack worn = Rings.worn(player);
				if (worn != null) {
					MeRingItem.cards(worn.stack()).setItemDirect(slot, stack);
					worn.save();
				}
			}

			@Override
			public boolean canPlaceItem(int slot, ItemStack stack) {
				WornStack worn = Rings.worn(player);
				if (worn == null) {
					return false;
				}
				IUpgradeInventory cards = MeRingItem.cards(worn.stack());
				return cards.getStackInSlot(slot).isEmpty() && cards.isItemValid(slot, stack);
			}
		};
	}

	/** The terminal inside the worn ring. */
	static Container terminal(Player player) {
		return new Base(1) {
			@Override
			public ItemStack getItem(int slot) {
				WornStack worn = Rings.worn(player);
				return worn == null ? ItemStack.EMPTY : RingTerminal.in(worn.stack());
			}

			@Override
			public void setItem(int slot, ItemStack stack) {
				WornStack worn = Rings.worn(player);
				if (worn != null) {
					RingTerminal.put(worn.stack(), stack);
					worn.save();
				}
			}

			@Override
			public boolean canPlaceItem(int slot, ItemStack stack) {
				WornStack worn = Rings.worn(player);
				return worn != null && RingTerminal.in(worn.stack()).isEmpty() && RingTerminal.fits(stack);
			}
		};
	}

	abstract static class Base implements Container {
		private final int size;

		Base(int size) {
			this.size = size;
		}

		@Override
		public int getContainerSize() {
			return size;
		}

		@Override
		public boolean isEmpty() {
			for (int slot = 0; slot < size; slot++) {
				if (!getItem(slot).isEmpty()) {
					return false;
				}
			}
			return true;
		}

		@Override
		public ItemStack removeItem(int slot, int count) {
			ItemStack stack = getItem(slot);
			if (stack.isEmpty() || count <= 0) {
				return ItemStack.EMPTY;
			}
			ItemStack rest = stack.copy();
			ItemStack taken = rest.split(count);
			setItem(slot, rest);
			return taken;
		}

		@Override
		public ItemStack removeItemNoUpdate(int slot) {
			ItemStack stack = getItem(slot);
			setItem(slot, ItemStack.EMPTY);
			return stack;
		}

		@Override
		public int getMaxStackSize() {
			return 1;
		}

		@Override
		public void setChanged() {
		}

		@Override
		public boolean stillValid(Player player) {
			return true;
		}

		@Override
		public void clearContent() {
			for (int slot = 0; slot < size; slot++) {
				setItem(slot, ItemStack.EMPTY);
			}
		}
	}
}
