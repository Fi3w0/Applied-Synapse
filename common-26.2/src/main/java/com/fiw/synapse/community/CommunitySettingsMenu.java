package com.fiw.synapse.community;

import com.fiw.synapse.core.security.DailyLimits;
import com.fiw.synapse.machine.PartMenu;
import com.fiw.synapse.security.MenuGuard;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;

import appeng.menu.ISubMenu;
import appeng.menu.SlotSemantics;
import appeng.menu.guisync.ClientActionKey;
import appeng.menu.guisync.GuiSync;
import appeng.menu.implementations.MenuTypeBuilder;
import appeng.menu.slot.FakeSlot;

/**
 * The public list and the daily limits of a Community Terminal. Only its managers get this
 * screen open (see {@code MenuGuard.mayOpen}); every change is checked again here.
 */
public class CommunitySettingsMenu extends PartMenu<CommunityTerminalPart> implements ISubMenu {
	private static final ClientActionKey<Long> SET_PER_ITEM = new ClientActionKey<>("setPerItem");
	private static final ClientActionKey<Long> SET_TOTAL = new ClientActionKey<>("setTotal");

	/** Synced all the time: another manager can change them too. */
	@GuiSync(1)
	public long perItem;
	@GuiSync(2)
	public long total;

	public CommunitySettingsMenu(MenuType<CommunitySettingsMenu> type, int id, Inventory inventory,
			CommunityTerminalPart terminal) {
		super(type, id, inventory, terminal);
		perItem = part.limits().perItem();
		total = part.limits().total();
		registerClientAction(SET_PER_ITEM, ByteBufCodecs.VAR_LONG, this::setPerItem);
		registerClientAction(SET_TOTAL, ByteBufCodecs.VAR_LONG, this::setTotal);
		var config = part.publicConfig().createMenuWrapper();
		for (int slot = 0; slot < CommunityTerminalPart.PUBLIC_SLOTS; slot++) {
			addSlot(new FakeSlot(config, slot), SlotSemantics.CONFIG);
		}
		createPlayerInventorySlots(inventory);
	}

	public static MenuType<CommunitySettingsMenu> buildType(Identifier id) {
		return MenuTypeBuilder.create(CommunitySettingsMenu::new, CommunityTerminalPart.class)
				.withInitialData((host, buffer) -> {
					buffer.writeVarLong(host.limits().perItem());
					buffer.writeVarLong(host.limits().total());
				}, (host, menu, buffer) -> {
					menu.perItem = buffer.readVarLong();
					menu.total = buffer.readVarLong();
				})
				.buildUnregistered(id);
	}

	public long perItem() {
		return perItem;
	}

	public long total() {
		return total;
	}

	@Override
	public void broadcastChanges() {
		if (isServerSide()) {
			perItem = part.limits().perItem();
			total = part.limits().total();
		}
		super.broadcastChanges();
	}

	@Override
	public boolean stillValid(Player player) {
		return super.stillValid(player) && part.mayManage(player);
	}

	public void setPerItem(long value) {
		perItem = Math.clamp(value, 0, DailyLimits.MAX_LIMIT);
		if (isClientSide()) {
			sendClientAction(SET_PER_ITEM, perItem);
		} else if (stillValid(getPlayer())) {
			part.setLimits(new DailyLimits.Limits(perItem, part.limits().total()));
		}
	}

	public void setTotal(long value) {
		total = Math.clamp(value, 0, DailyLimits.MAX_LIMIT);
		if (isClientSide()) {
			sendClientAction(SET_TOTAL, total);
		} else if (stillValid(getPlayer())) {
			part.setLimits(new DailyLimits.Limits(part.limits().perItem(), total));
		}
	}

	@Override
	public CommunityTerminalPart getHost() {
		return part;
	}
}
