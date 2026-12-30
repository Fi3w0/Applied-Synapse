package com.fiw.synapse.emitter;

import com.fiw.synapse.machine.DeviceState;
import com.fiw.synapse.machine.PartMenu;

import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;

import appeng.api.stacks.GenericStack;
import appeng.menu.SlotSemantics;
import appeng.menu.guisync.ClientActionKey;
import appeng.menu.guisync.GuiSync;
import appeng.menu.implementations.MenuTypeBuilder;
import appeng.menu.slot.FakeSlot;

/** Screen side of the Analog Level Emitter: the watched item and the two bounds. */
public class AnalogLevelEmitterMenu extends PartMenu<AnalogLevelEmitterPart> {
	private static final ClientActionKey<Long> SET_LOWER = new ClientActionKey<>("setLower");
	private static final ClientActionKey<Long> SET_UPPER = new ClientActionKey<>("setUpper");

	/** Synced all the time: another player, or an Emitter Terminal, can change them too. */
	@GuiSync(4)
	public long lower;
	@GuiSync(5)
	public long upper;

	@GuiSync(1)
	public long stock;
	@GuiSync(2)
	public int strength;
	/** Why the stock is not known, or null. */
	@GuiSync(3)
	public Component offline;

	public AnalogLevelEmitterMenu(MenuType<AnalogLevelEmitterMenu> type, int id, Inventory inventory,
			AnalogLevelEmitterPart host) {
		super(type, id, inventory, host);
		this.lower = part.lower();
		this.upper = part.upper();
		registerClientAction(SET_LOWER, ByteBufCodecs.LONG, this::setLower);
		registerClientAction(SET_UPPER, ByteBufCodecs.LONG, this::setUpper);
		addSlot(new FakeSlot(part.getConfig().createMenuWrapper(), 0), SlotSemantics.CONFIG);
		createPlayerInventorySlots(inventory);
	}

	/** Builds the menu type. Registration is up to the loader module. */
	public static MenuType<AnalogLevelEmitterMenu> buildType(Identifier id) {
		return MenuTypeBuilder.create(AnalogLevelEmitterMenu::new, AnalogLevelEmitterPart.class)
				.withMenuTitle(AnalogLevelEmitterPart::getName)
				.withInitialData((host, buffer) -> {
					GenericStack.writeBuffer(host.getConfig().getStack(0), buffer);
					buffer.writeVarLong(host.lower());
					buffer.writeVarLong(host.upper());
				}, (host, menu, buffer) -> {
					host.getConfig().setStack(0, GenericStack.readBuffer(buffer));
					menu.lower = buffer.readVarLong();
					menu.upper = buffer.readVarLong();
				})
				.buildUnregistered(id);
	}

	@Override
	public void broadcastChanges() {
		if (isServerSide()) {
			lower = part.lower();
			upper = part.upper();
			stock = part.watchedKey() == null ? 0 : part.stock();
			strength = part.strength();
			offline = DeviceState.offline(part.getMainNode());
		}
		super.broadcastChanges();
	}

	public long lower() {
		return lower;
	}

	public long upper() {
		return upper;
	}

	public void setLower(long value) {
		if (isClientSide()) {
			// Not what the field is only shown: sent back, that undid what another player typed next.
			if (Math.max(0, value) != lower) {
				lower = Math.max(0, value);
				sendClientAction(SET_LOWER, lower);
			}
		} else if (stillValid(getPlayer())) {
			part.setBounds(value, part.upper());
			lower = part.lower();
		}
	}

	public void setUpper(long value) {
		if (isClientSide()) {
			if (Math.max(0, value) != upper) {
				upper = Math.max(0, value);
				sendClientAction(SET_UPPER, upper);
			}
		} else if (stillValid(getPlayer())) {
			part.setBounds(part.lower(), value);
			upper = part.upper();
		}
	}
}
