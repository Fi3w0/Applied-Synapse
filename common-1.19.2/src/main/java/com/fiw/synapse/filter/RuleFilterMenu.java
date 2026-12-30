package com.fiw.synapse.filter;

import com.fiw.synapse.Stacks;
import com.fiw.synapse.card.CardHost;
import com.fiw.synapse.card.HeldCardMenu;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleFilter;

import org.jetbrains.annotations.Nullable;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

import appeng.api.inventories.InternalInventory;
import appeng.menu.SlotSemantics;
import appeng.menu.slot.FakeSlot;
import appeng.util.inv.AppEngInternalInventory;

/**
 * The Rule Filter screen's server half. Slot 0 is the tag picker: clicking it with an item
 * shows that item there without taking it. The rules live on the card.
 */
public final class RuleFilterMenu extends HeldCardMenu {
	private final AppEngInternalInventory picker = new AppEngInternalInventory(null, 1, 1);

	public RuleFilterMenu(int containerId, Inventory inventory) {
		this(FilterContent.menu.get(), containerId, inventory, null);
	}

	/** For the filter installed in a machine. */
	public RuleFilterMenu(MenuType<?> type, int containerId, Inventory inventory, @Nullable CardHost machine) {
		super(type, containerId, inventory, FilterContent.item, machine);
		addSlot(new PickerSlot(picker), SlotSemantics.CONFIG);
		createPlayerInventorySlots(inventory);
		addInstalledCard();
	}

	public RuleFilter filter() {
		return RuleFilterItem.filter(held());
	}

	public ItemStack pickerItem() {
		return picker.getStackInSlot(0);
	}

	@Override
	public void clicked(int slotId, int button, ClickType input, Player player) {
		if (slotId == 0) {
			if (stillValid(player) && (input == ClickType.PICKUP || input == ClickType.QUICK_MOVE)) {
				getSlot(0).set(getCarried());
			}
			return;
		}
		super.clicked(slotId, button, input, player);
	}

	/** Shift-click in the inventory puts a copy of the item in the picker. */
	@Override
	public ItemStack quickMoveStack(Player player, int slotId) {
		ItemStack stack = getSlot(slotId).getItem();
		if (!isClientSide() && slotId > 0 && !stack.isEmpty() && !stack.is(FilterContent.item.get())) {
			getSlot(0).set(stack);
		}
		return ItemStack.EMPTY;
	}

	/** Server side: one edit from the screen. See {@link RuleFilterPayload} for what the rule means. */
	public void apply(RuleFilterPayload.Op op, int row, Rule rule) {
		ItemStack held = held();
		if (held.isEmpty()) {
			return;
		}
		RuleFilter filter = RuleFilterItem.filter(held);
		RuleFilter next = switch (op) {
			case ADD -> filter.add(rule);
			case REMOVE -> filter.remove(filter.find(row, rule));
			case UP -> filter.move(filter.find(row, rule), -1);
			case DOWN -> filter.move(filter.find(row, rule), 1);
			case TOGGLE -> filter.toggleAllow(filter.find(row, rule));
			case INVERT -> filter.withInvert(rule.allow());
		};
		if (!next.equals(filter)) {
			edit(card -> RuleFilterItem.setFilter(card, next));
		}
	}

	/** Shows one of the item, whatever the size of the stack it was clicked with. */
	private static final class PickerSlot extends FakeSlot {
		PickerSlot(InternalInventory picker) {
			super(picker, 0);
		}

		@Override
		public void set(ItemStack stack) {
			super.set(stack.isEmpty() ? ItemStack.EMPTY : Stacks.copy(stack, 1));
		}
	}
}
