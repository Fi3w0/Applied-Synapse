package com.fiw.synapse.stock;

import java.util.Objects;
import java.util.Optional;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.core.RuleOptions;
import com.fiw.synapse.machine.CheckedMenu;
import com.fiw.synapse.security.GuardedMenu;
import com.fiw.synapse.security.MenuGuard;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import appeng.api.behaviors.ContainerItemStrategies;
import appeng.api.inventories.BaseInternalInventory;
import appeng.api.networking.IGridNode;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.upgrades.IUpgradeInventory;
import appeng.api.upgrades.UpgradeInventories;
import appeng.menu.SlotSemantics;
import appeng.menu.ToolboxMenu;
import appeng.menu.slot.FakeSlot;

/**
 * The rule screen. Slots 0 to 8 are ghost slots for the items, 9 to 17 show the compressed
 * forms; no items are ever moved into them. Targets travel as two 16 bit data values each.
 */
public final class StockKeeperMenu extends CheckedMenu implements GuardedMenu {
	private static final int GHOSTS = StockRules.SIZE * 2;
	private final StockKeeperBlockEntity keeper;
	private final SimpleContainer ghosts = new SimpleContainer(GHOSTS);
	/** What the ghost slots show, so an unchanged rule needs no new stacks each tick. */
	private final AEKey[] shownKeys = new AEKey[StockRules.SIZE];
	private final DecompressionData[] shownForms = new DecompressionData[StockRules.SIZE];
	private final ContainerData data;
	private final IUpgradeInventory upgrades;
	private final ToolboxMenu toolbox;

	/** Client side: the contents arrive by slot and data sync. */
	public StockKeeperMenu(int containerId, Inventory inventory) {
		this(containerId, inventory, null, new SimpleContainerData(StockMenuData.SIZE));
	}

	StockKeeperMenu(int containerId, Inventory inventory, StockKeeperBlockEntity keeper) {
		this(containerId, inventory, keeper, new StockMenuData(keeper));
	}

	private StockKeeperMenu(int containerId, Inventory inventory, StockKeeperBlockEntity keeper,
			ContainerData data) {
		super(StockContent.menu.get(), containerId, inventory, keeper);
		this.keeper = keeper;
		this.data = data;
		for (int row = 0; row < StockRules.SIZE; row++) {
			addSlot(new FakeSlot(new RuleKeys(), row), SlotSemantics.CONFIG);
		}
		for (int row = 0; row < StockRules.SIZE; row++) {
			addSlot(new Shown(ghosts, StockRules.SIZE + row), SlotSemantics.STORAGE);
		}
		toolbox = new ToolboxMenu(this);
		createPlayerInventorySlots(inventory);
		upgrades = keeper != null ? keeper.getUpgrades()
				: UpgradeInventories.forMachine(StockContent.block.get(), StockKeeperBlockEntity.UPGRADE_SLOTS,
						() -> {
						});
		setupUpgrades(upgrades);
		addDataSlots(data);
		refreshGhosts();
	}

	/** The cards of a Network Tool the player carries. */
	public ToolboxMenu getToolbox() {
		return toolbox;
	}

	public int target(int row) {
		return StockMenuData.read(data, row, StockMenuData.TARGET);
	}

	/** Compressed items of this row held inside the block. */
	public int stored(int row) {
		return StockMenuData.read(data, row, StockMenuData.STORED);
	}

	/** What the network has loose of this row's item right now, in whole items or buckets. */
	public int loose(int row) {
		return StockMenuData.read(data, row, StockMenuData.LOOSE);
	}

	public RuleOptions options(int row) {
		return RuleOptions.of(data.get(row * StockMenuData.PER_ROW + StockMenuData.FLAGS),
				StockMenuData.read(data, row, StockMenuData.MAX));
	}

	/** What keeps this row's rule from doing what is set. */
	public StockTrouble trouble(int row) {
		return StockTrouble.values()[com.fiw.synapse.Numbers.clamp(data.get(row * StockMenuData.PER_ROW + StockMenuData.TROUBLE), 0,
				StockTrouble.values().length - 1)];
	}

	public StockStatus status() {
		return StockStatus.values()[com.fiw.synapse.Numbers.clamp(data.get(StockMenuData.STATUS), 0, StockStatus.values().length - 1)];
	}

	/** The row the built-in crafter is working for, or -1. */
	public int craftingRow() {
		return data.get(StockMenuData.JOB_ROW) - 1;
	}

	public int craftingPercent() {
		return data.get(StockMenuData.JOB_PERCENT);
	}

	/** Server side: a setting changed on the screen. */
	public void apply(int row, StockRulePayload.Field field, int value) {
		if (keeper == null || row < 0 || row >= StockRules.SIZE) {
			return;
		}
		apply(row, field, value, Optional.ofNullable(keeper.rules().key(row)));
	}

	/** Server side: applies only when the row still holds the item the sender saw. */
	public void apply(int row, StockRulePayload.Field field, int value, Optional<AEKey> expectedKey) {
		if (keeper == null || row < 0 || row >= StockRules.SIZE) {
			return;
		}
		AEKey current = keeper.rules().key(row);
		if (current == null || expectedKey.isEmpty() || !current.equals(expectedKey.get())) {
			return;
		}
		RuleOptions options = keeper.rules().options(row);
		switch (field) {
			case TARGET -> keeper.setRuleTarget(row, value);
			case MAX -> keeper.setRuleOptions(row, options.withMax(value));
			case REFILL -> keeper.setRuleOptions(row, options.withRefill(value != 0));
			case CRAFT -> keeper.setRuleOptions(row, options.withCraft(value != 0));
			case VOID -> keeper.setRuleOptions(row, options.withVoidExtra(value != 0));
		}
	}

	private void refreshGhosts() {
		if (keeper == null) {
			return;
		}
		for (int row = 0; row < StockRules.SIZE; row++) {
			AEKey key = keeper.rules().key(row);
			DecompressionData form = keeper.form(row);
			if (!Objects.equals(key, shownKeys[row])) {
				shownKeys[row] = key;
				ghosts.setItem(row, key == null ? ItemStack.EMPTY : key.wrapForDisplayOrFilter());
			}
			if (form != shownForms[row]) {
				shownForms[row] = form;
				ghosts.setItem(StockRules.SIZE + row, form == null ? ItemStack.EMPTY : form.compressed().toStack());
			}
		}
	}

	/** Unwraps a ghost slot stack back into its item or fluid key, or null when empty. */
	public static AEKey keyOf(ItemStack stack) {
		GenericStack held = GenericStack.fromItemStack(stack);
		return held == null ? null : held.what();
	}

	@Override
	public void broadcastChanges() {
		toolbox.tick();
		refreshGhosts();
		super.broadcastChanges();
	}

	@Override
	public void clicked(int slotId, int button, ClickType input, Player player) {
		if (slotId >= 0 && slotId < GHOSTS) {
			// The client waits for the server's answer instead of guessing.
			if (keeper != null && slotId < StockRules.SIZE && stillValid(player)
					&& (input == ClickType.PICKUP || input == ClickType.QUICK_MOVE)) {
				keeper.setRuleKey(slotId, pickKey(getCarried(), button == 1));
				broadcastChanges();
			}
			return;
		}
		super.clicked(slotId, button, input, player);
	}

	/** Right-clicking with a bucket or tank selects its fluid; left-clicking selects the item. */
	private static AEKey pickKey(ItemStack stack, boolean fluidFromContainer) {
		GenericStack contained = fluidFromContainer ? ContainerItemStrategies.getContainedStack(stack) : null;
		return contained != null ? contained.what() : keyOf(stack);
	}

	/** Shift-click: a card moves in or out of the card slots; anything else becomes a rule. */
	@Override
	public ItemStack quickMoveStack(Player player, int slotId) {
		Slot slot = getSlot(slotId);
		ItemStack stack = slot.getItem();
		if (slot.container instanceof Inventory && upgrades.getMaxInstalled(stack.getItem()) > 0
				&& getSlots(SlotSemantics.UPGRADE).stream().noneMatch(s -> s.mayPlace(stack) && !s.hasItem())) {
			// AE2 would make a rule of a card that no longer fits.
			return ItemStack.EMPTY;
		}
		return super.quickMoveStack(player, slotId);
	}

	/** The rule packets bypass vanilla's spectator check on clicks, so it is made here. */
	@Override
	public boolean stillValid(Player player) {
		return keeper == null
				|| super.stillValid(player) && keeper.isUsableBy(player) && MenuGuard.mayOpen(player, this);
	}

	@Override
	@Nullable
	public IGridNode guardNode() {
		return keeper == null ? null : keeper.getActionableNode();
	}

	/** The rule slots' contents: on the server a change is a new rule, on the client only a picture. */
	private final class RuleKeys extends BaseInternalInventory {
		@Override
		public int size() {
			return StockRules.SIZE;
		}

		@Override
		public ItemStack getStackInSlot(int slot) {
			return ghosts.getItem(slot);
		}

		@Override
		public void setItemDirect(int slot, ItemStack stack) {
			if (keeper == null) {
				ghosts.setItem(slot, stack);
			} else {
				keeper.setRuleKey(slot, keyOf(stack));
				refreshGhosts();
			}
		}
	}

	private static final class Shown extends Slot {
		Shown(SimpleContainer container, int index) {
			super(container, index, 0, 0);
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
