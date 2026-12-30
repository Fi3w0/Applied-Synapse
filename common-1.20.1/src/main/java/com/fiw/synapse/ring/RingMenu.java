package com.fiw.synapse.ring;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.core.admin.FeatureId;
import com.fiw.synapse.ring.terminal.RingTerminal;

import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import appeng.api.upgrades.Upgrades;

/**
 * The ring screen: the ring slot, the worn ring's cards and wireless terminal, and the player's inventory.
 * Card switches, waypoints and the tipped arrow setting go through {@link RingActionPayload}.
 */
public final class RingMenu extends AbstractContainerMenu {
	/** Slot positions on the painted screen. */
	public static final int WIDTH = 336;
	public static final int HEIGHT = 232;
	public static final int RING_X = 98;
	public static final int RING_Y = 58;
	public static final int INVENTORY_X = 21;
	public static final int INVENTORY_Y = 132;
	public static final int SIGNAL_X = 140;
	public static final int SIGNAL_Y = 58;
	private static final int[] CARDS_X = { 31, 171, 31, 171, 98, 98, SIGNAL_X };
	private static final int[] CARDS_Y = { 29, 29, 85, 85, 94, 27, SIGNAL_Y };
	public static final int TERMINAL_X = 58;
	public static final int TERMINAL_Y = 58;
	/** The slot of the wireless terminal, after the ring and its cards. */
	public static final int TERMINAL_SLOT = 1 + MeRingItem.ALL_SLOTS;
	/** The ring, all its cards and its terminal; the player's inventory comes after them. */
	public static final int OWN_SLOTS = TERMINAL_SLOT + 1;

	private final Player player;

	public RingMenu(int containerId, Inventory inventory) {
		super(RingContent.menu.get(), containerId);
		this.player = inventory.player;
		boolean client = player.level().isClientSide();
		Container ringSlot = client ? new SimpleContainer(1) : RingEquipSlot.contents(player);
		Container cards = client ? new SimpleContainer(MeRingItem.ALL_SLOTS) : RingContainers.cards(player);
		addSlot(new Slot(ringSlot, 0, RING_X, RING_Y) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return MeRingItem.isRing(stack);
			}

			@Override
			public int getMaxStackSize() {
				return 1;
			}
		});
		for (int i = 0; i < MeRingItem.ALL_SLOTS; i++) {
			addSlot(new Slot(cards, i, CARDS_X[i], CARDS_Y[i]) {
				@Override
				public boolean mayPlace(ItemStack stack) {
					return MeRingItem.fits(stack, getContainerSlot())
							&& Upgrades.getMaxInstallable(stack.getItem(), RingContent.ring.get()) > 0
							&& container.canPlaceItem(getContainerSlot(), stack);
				}

				@Override
				public int getMaxStackSize() {
					return 1;
				}
			});
		}
		addSlot(new Slot(client ? new SimpleContainer(1) : RingContainers.terminal(player), 0, TERMINAL_X, TERMINAL_Y) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return RingTerminal.fits(stack) && container.canPlaceItem(0, stack);
			}

			@Override
			public int getMaxStackSize() {
				return 1;
			}
		});
		for (int i = 0; i < 27; i++) {
			addSlot(new Slot(inventory, i + 9, INVENTORY_X + i % 9 * 18, INVENTORY_Y + i / 9 * 18));
		}
		for (int i = 0; i < 9; i++) {
			addSlot(new Slot(inventory, i, INVENTORY_X + i * 18, INVENTORY_Y + 58));
		}
	}

	static void open(Player player) {
		player.openMenu(new SimpleMenuProvider((id, inventory, opener) -> new RingMenu(id, inventory),
				Component.translatable("item.applied_synapse.me_ring")));
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		ItemStack original = stack.copy();
		if (index < OWN_SLOTS) {
			if (!moveItemStackTo(stack, OWN_SLOTS, slots.size(), true)) {
				return ItemStack.EMPTY;
			}
		} else if (!putOn(stack)) {
			return ItemStack.EMPTY;
		}
		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		return original;
	}

	/** Puts one of these where it goes. The game's own move would pile cards up in a slot for one. */
	private boolean putOn(ItemStack stack) {
		for (Slot slot : slots.subList(0, OWN_SLOTS)) {
			if (!slot.hasItem() && slot.mayPlace(stack)) {
				slot.setByPlayer(stack.split(1));
				return true;
			}
		}
		return false;
	}

	/** The client opens the terminal in the ring from its own copy of the ring, so it gets that before a key can. */
	@Override
	public void removed(Player player) {
		super.removed(player);
		if (!player.level().isClientSide()) {
			player.inventoryMenu.broadcastChanges();
		}
	}

	@Override
	public boolean stillValid(Player player) {
		return player.isAlive() && !player.isSpectator()
				&& (player.level().isClientSide() || FeatureToggleManager.isEnabled(FeatureId.ME_RING));
	}
}
