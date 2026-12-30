package com.fiw.synapse.card;

import java.util.function.Consumer;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.machine.CheckedMenu;
import com.fiw.synapse.security.MenuGuard;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import appeng.api.storage.ISubMenuHost;
import appeng.menu.ISubMenu;
import appeng.parts.AEBasePart;

/**
 * A screen for one card: held in the main hand, or installed in a machine and opened from that
 * machine's screen. The card edits itself through its data component. A held card reaches the
 * client with the normal inventory sync and cannot be moved while the screen is open; an
 * installed one is shown to the client through a slot nobody sees.
 */
public abstract class HeldCardMenu extends CheckedMenu implements ISubMenu {
	/** Behind a held card there is no screen to go back to. */
	private static final ISubMenuHost NO_MACHINE = new ISubMenuHost() {
		@Override
		public void returnToMainMenu(Player player, ISubMenu subMenu) {
		}

		@Override
		public ItemStack getMainMenuIcon() {
			return ItemStack.EMPTY;
		}
	};

	private final Inventory inventory;
	private final Supplier<Item> card;
	private final int heldSlot;
	/** Null for a held card. */
	@Nullable
	private final CardHost machine;
	@Nullable
	private Slot installed;

	protected HeldCardMenu(MenuType<?> type, int containerId, Inventory inventory, Supplier<Item> card,
			@Nullable CardHost machine) {
		// AE2 knows parts and blocks as hosts; for a card in a worn item the menu asks the card itself.
		super(type, containerId, inventory, machine instanceof AEBasePart ? machine : null);
		this.inventory = inventory;
		this.card = card;
		this.machine = machine;
		this.heldSlot = machine == null ? inventory.getSelectedSlot() : -1;
		if (machine == null) {
			lockPlayerInventorySlot(heldSlot);
		}
	}

	/** Called once all other slots are there, so their numbers are the same for held and installed cards. */
	protected final void addInstalledCard() {
		if (machine != null) {
			installed = addSlot(new InstalledCard());
		}
	}

	/** True when the card sits in a machine: this screen then has a way back to the machine's. */
	public final boolean inMachine() {
		return machine != null;
	}

	@Override
	public ISubMenuHost getHost() {
		return machine == null ? NO_MACHINE : machine;
	}

	/** The card this screen is about, or empty when it is gone. */
	public ItemStack held() {
		if (installed != null) {
			return installed.getItem();
		}
		ItemStack stack = machine == null ? inventory.getItem(heldSlot) : ItemStack.EMPTY;
		return stack.is(card.get()) ? stack : ItemStack.EMPTY;
	}

	/** Server side: changes the card, and tells the machine it sits in to read it again. */
	protected final void edit(Consumer<ItemStack> change) {
		int slot = installedIn();
		if (machine == null) {
			change.accept(held());
		} else if (slot >= 0) {
			ItemStack changed = machine.getUpgrades().getStackInSlot(slot).copy();
			change.accept(changed);
			machine.setCard(slot, changed);
		}
		broadcastChanges();
	}

	private int installedIn() {
		if (machine != null) {
			for (int slot = 0; slot < machine.getUpgrades().size(); slot++) {
				if (machine.getUpgrades().getStackInSlot(slot).is(card.get())) {
					return slot;
				}
			}
		}
		return -1;
	}

	public Player player() {
		return inventory.player;
	}

	@Override
	public void clicked(int slotId, int button, ContainerInput input, Player player) {
		// The locked slot cannot be picked up, but a hotbar/offhand swap or drop key could move the card away.
		if (machine == null && input == ContainerInput.SWAP && button == heldSlot) {
			return;
		}
		if (installed != null && slotId == installed.index) {
			return;
		}
		if ((input == ContainerInput.SWAP || input == ContainerInput.THROW)
				&& slotId >= 0 && slotId < slots.size()
				&& getSlot(slotId).container == inventory
				&& getSlot(slotId).getContainerSlot() == heldSlot) {
			return;
		}
		super.clicked(slotId, button, input, player);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int slotId) {
		return ItemStack.EMPTY;
	}

	@Override
	public boolean stillValid(Player player) {
		if (!super.stillValid(player) || held().isEmpty()
				|| !isClientSide() && !FeatureToggleManager.isItemEnabled(card.get())) {
			return false;
		}
		return machine == null ? player.isAlive() && !player.isSpectator() && inventory.getSelectedSlot() == heldSlot
				: isClientSide() || !player.isSpectator()
						&& (!(machine instanceof AEBasePart part) || MenuGuard.isUsable(part, player, this));
	}

	/** Carries the installed card to the client. It is never drawn and nothing moves in or out. */
	private final class InstalledCard extends Slot {
		InstalledCard() {
			super(new SimpleContainer(1), 0, 0, 0, Slot.Section.CONTAINER);
		}

		@Override
		public ItemStack getItem() {
			if (isClientSide()) {
				return super.getItem();
			}
			int slot = installedIn();
			return slot < 0 ? ItemStack.EMPTY : machine.getUpgrades().getStackInSlot(slot);
		}

		@Override
		public boolean isActive() {
			return false;
		}

		@Override
		public boolean mayPlace(ItemStack stack) {
			return false;
		}

		@Override
		public boolean mayPickup(Player player) {
			return false;
		}
	}
}
