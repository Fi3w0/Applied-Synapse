package com.fiw.synapse.community;

import com.fiw.synapse.Stacks;
import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.security.MenuGuard;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.storage.StorageHelper;
import appeng.helpers.InventoryAction;
import appeng.menu.MenuOpener;
import appeng.menu.guisync.GuiSync;
import com.fiw.synapse.machine.SynapseMenuBuilder;
import appeng.menu.me.common.MEStorageMenu;

/**
 * AE2's terminal screen on a Community Terminal. The storage already hides what is not public;
 * this menu also offers only public items for crafting and hides the view cell slots, which
 * would let anyone take the terminal's view cells.
 */
public class CommunityTerminalMenu extends MEStorageMenu {
	private static final String OPEN_LOG = "openCommunityLog";
	private static final String OPEN_SETTINGS = "openCommunitySettings";

	private final CommunityTerminalPart terminal;

	@GuiSync(200)
	public boolean mayManage;

	public CommunityTerminalMenu(MenuType<CommunityTerminalMenu> type, int id, Inventory inventory,
			CommunityTerminalPart terminal) {
		super(type, id, inventory, terminal);
		this.terminal = terminal;
		registerClientAction(OPEN_LOG, this::openLog);
		registerClientAction(OPEN_SETTINGS, this::openSettings);
	}

	public static MenuType<CommunityTerminalMenu> buildType(ResourceLocation id) {
		return SynapseMenuBuilder.create(CommunityTerminalMenu::new, CommunityTerminalPart.class).buildUnregistered(id);
	}

	@Override
	protected boolean hideViewCells() {
		return true;
	}

	@Override
	public boolean isKeyVisible(AEKey key) {
		return super.isKeyVisible(key) && terminal.isPublic(key);
	}

	/** Anyone may shift-click any item into the network, even items that are not public. */
	@Override
	protected ItemStack transferStackToMenu(ItemStack input) {
		if (!canInteractWithGrid()) {
			return super.transferStackToMenu(input);
		}
		if (!stillValid(getPlayer())) {
			return input;
		}
		AEItemKey what = AEItemKey.of(input);
		if (what == null) {
			return input;
		}
		int inserted = (int) StorageHelper.poweredInsert(powerSource, storage, what, input.getCount(), getActionSource());
		return Stacks.copy(input, input.getCount() - inserted);
	}

	@Override
	protected void handleNetworkInteraction(ServerPlayer player, @Nullable AEKey clickedKey, InventoryAction action) {
		if (!stillValid(player)) {
			return;
		}
		if (action == InventoryAction.AUTO_CRAFT && (clickedKey == null || !terminal.isPublic(clickedKey))) {
			return;
		}
		super.handleNetworkInteraction(player, clickedKey, action);
	}

	@Override
	public void doAction(ServerPlayer player, InventoryAction action, int slot, long id) {
		if (!stillValid(player)) {
			return;
		}
		super.doAction(player, action, slot, id);
	}

	@Override
	public void swapSlotContents(int slotA, int slotB) {
		if (MenuGuard.canSwapSlots(this, getPlayer(), slotA, slotB)) {
			super.swapSlotContents(slotA, slotB);
		}
	}

	@Override
	public boolean stillValid(Player player) {
		return super.stillValid(player) && MenuGuard.isUsable(terminal, player, this);
	}

	@Override
	public void broadcastChanges() {
		if (isServerSide()) {
			mayManage = terminal.mayManage(getPlayer());
		}
		super.broadcastChanges();
	}

	public void openLog() {
		if (isClientSide()) {
			sendClientAction(OPEN_LOG);
		} else if (getLocator() != null && stillValid(getPlayer())) {
			MenuOpener.open(CommunityContent.logMenu.get(), getPlayer(), getLocator());
		}
	}

	public void openSettings() {
		if (isClientSide()) {
			sendClientAction(OPEN_SETTINGS);
		} else if (getLocator() != null && stillValid(getPlayer()) && terminal.mayManage(getPlayer())) {
			MenuOpener.open(CommunityContent.settingsMenu.get(), getPlayer(), getLocator());
		}
	}
}
