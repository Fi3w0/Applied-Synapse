package com.fiw.synapse.ring.feed;

import java.util.function.UnaryOperator;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.card.CardHost;
import com.fiw.synapse.card.HeldCardMenu;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingCardHost;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingSupply;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import appeng.api.inventories.BaseInternalInventory;
import appeng.menu.SlotSemantics;
import appeng.menu.slot.FakeSlot;

/** The food page's server half: when an Auto-feed Card eats and what. Everything is on the card. */
public final class FeedMenu extends HeldCardMenu {
	public FeedMenu(int containerId, Inventory inventory) {
		this(RingContent.feedMenu.get(), containerId, inventory, null);
	}

	private FeedMenu(MenuType<?> type, int containerId, Inventory inventory, @Nullable CardHost ring) {
		super(type, containerId, inventory, () -> RingContent.card(RingCard.AUTO_FEED), ring);
		Foods foods = new Foods();
		for (int slot = 0; slot < FeedSettings.SLOTS; slot++) {
			addSlot(new FakeSlot(foods, slot), SlotSemantics.CONFIG);
		}
		createPlayerInventorySlots(inventory);
		addInstalledCard();
	}

	/** For the card in the worn ring. */
	public static FeedMenu inRing(int containerId, Inventory inventory) {
		return new FeedMenu(RingContent.ringFeedMenu.get(), containerId, inventory, new RingCardHost(inventory.player));
	}

	public FeedSettings settings() {
		return FeedSettings.of(held());
	}

	/** Server side: one change from the screen. */
	void change(UnaryOperator<FeedSettings> change) {
		if (held().isEmpty()) {
			return;
		}
		FeedSettings before = settings();
		FeedSettings after = change.apply(before);
		if (!after.equals(before)) {
			edit(after::save);
		}
	}

	/** Shift-click in the inventory lists a food. */
	@Override
	public ItemStack quickMoveStack(Player player, int slotId) {
		ItemStack stack = getSlot(slotId).getItem();
		if (isClientSide() || getSlot(slotId) instanceof FakeSlot || !RingSupply.isFood(stack)
				|| settings().lists(stack.getItem())) {
			return ItemStack.EMPTY;
		}
		for (int slot = 0; slot < FeedSettings.SLOTS; slot++) {
			if (settings().food(slot) == Items.AIR) {
				list(slot, stack.getItem());
				break;
			}
		}
		return ItemStack.EMPTY;
	}

	private void list(int slot, Item food) {
		change(settings -> settings.withFood(slot, food));
	}

	/** Shows the list that is on the card. */
	private final class Foods extends BaseInternalInventory {
		@Override
		public int size() {
			return FeedSettings.SLOTS;
		}

		@Override
		public ItemStack getStackInSlot(int slot) {
			return new ItemStack(settings().food(slot));
		}

		@Override
		public void setItemDirect(int slot, ItemStack stack) {
			// The client learns the list with the card. AE2 does not ask isItemValid for these slots on this version.
			if (!isClientSide() && isItemValid(slot, stack)) {
				list(slot, stack.getItem());
			}
		}

		@Override
		public boolean isItemValid(int slot, ItemStack stack) {
			return stack.isEmpty() || RingSupply.isFood(stack);
		}
	}
}
