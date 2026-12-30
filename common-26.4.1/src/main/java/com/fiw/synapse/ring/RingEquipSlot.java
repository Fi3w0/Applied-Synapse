package com.fiw.synapse.ring;

import com.fiw.synapse.ring.terminal.RingTerminal;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The ring's equipment slot in the player's own inventory menu, beside the armor. It holds
 * only the ME Ring. The stack lives on the player ({@link RingContent#slot}); the menu syncs
 * it like any other slot.
 */
public final class RingEquipSlot extends Slot {
	/** Position in the survival inventory: touching the chestplate's slot. */
	public static final int X = 26;
	public static final int Y = 26;
	private final Player owner;

	public RingEquipSlot(Player owner) {
		super(new Contents(owner), 0, X, Y, Slot.Section.EQUIPMENT);
		this.owner = owner;
	}

	/** Also true for the creative screen's wrapper of this slot, which shares its container. */
	public static boolean is(Slot slot) {
		return slot.container instanceof Contents;
	}

	/** The client opens and closes the slot; closed it is not drawn and takes no clicks. Open until told otherwise. */
	public static void show(Slot slot, boolean shown) {
		if (slot.container instanceof Contents contents) {
			contents.shown = shown;
		}
	}

	/** The container of the player's ring slot, for the ring screen. */
	static Contents contents(Player player) {
		return new Contents(player);
	}

	/**
	 * Creative mode changes inventory slots with a packet that vanilla only accepts for its own
	 * slots. Handles that packet when it names the ring slot.
	 *
	 * @return false when the packet is for another slot
	 */
	public static boolean setFromCreative(ServerPlayer player, int index, ItemStack stack) {
		AbstractContainerMenu menu = player.inventoryMenu;
		if (index < 0 || index >= menu.slots.size() || !is(menu.getSlot(index))) {
			return false;
		}
		if (player.hasInfiniteMaterials() && (stack.isEmpty() || MeRingItem.isRing(stack) && stack.getCount() == 1)) {
			menu.getSlot(index).setByPlayer(stack);
			menu.setRemoteSlot(index, stack);
			menu.broadcastChanges();
		}
		return true;
	}

	@Override
	public boolean isActive() {
		return ((Contents) container).shown;
	}

	@Override
	public boolean mayPlace(ItemStack stack) {
		return MeRingItem.isRing(stack);
	}

	@Override
	public int getMaxStackSize() {
		return 1;
	}

	@Override
	public void setByPlayer(ItemStack stack, ItemStack previous) {
		if (!owner.level().isClientSide() && MeRingItem.isRing(stack)
				&& !ItemStack.isSameItemSameComponents(previous, stack)) {
			owner.level().playSound(null, owner.getX(), owner.getY(), owner.getZ(),
					SoundEvents.ARMOR_EQUIP_GENERIC.value(), SoundSource.PLAYERS, 1, 1.4F);
		}
		super.setByPlayer(stack, previous);
	}

	/** One stack, read from and written to the player. */
	static final class Contents extends RingContainers.Base {
		private final Player player;
		private boolean shown = true;

		private Contents(Player player) {
			super(1);
			this.player = player;
		}

		@Override
		public ItemStack getItem(int slot) {
			RingTerminal.settle(player);
			return RingContent.slot.get(player);
		}

		@Override
		public void setItem(int slot, ItemStack stack) {
			RingContent.slot.set(player, stack);
		}

		@Override
		public boolean canPlaceItem(int slot, ItemStack stack) {
			return MeRingItem.isRing(stack);
		}
	}
}
