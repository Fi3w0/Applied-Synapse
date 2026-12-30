package com.fiw.synapse.crafting;

import com.fiw.synapse.core.StallTracker;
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

/** Screen side of the Crafting Watchdog: the time setting, the job filter and the report. */
public class CraftingWatchdogMenu extends PartMenu<CraftingWatchdogPart> {
	private static final ClientActionKey<Integer> SET_SECONDS = new ClientActionKey<>("setSeconds");

	/** Synced all the time: another player can change it too. */
	@GuiSync(7)
	public int seconds;

	@GuiSync(1)
	public int running;
	@GuiSync(2)
	public GenericStack job;
	@GuiSync(3)
	public GenericStack waitingFor;
	@GuiSync(4)
	public long waitedSeconds;
	@GuiSync(5)
	public boolean stuck;
	/** Why it watches nothing at all, or null. */
	@GuiSync(6)
	public Component offline;

	public CraftingWatchdogMenu(MenuType<CraftingWatchdogMenu> type, int id, Inventory inventory,
			CraftingWatchdogPart host) {
		super(type, id, inventory, host);
		this.seconds = part.seconds();
		registerClientAction(SET_SECONDS, ByteBufCodecs.INT, this::setSeconds);
		addSlot(new FakeSlot(part.getConfig().createMenuWrapper(), 0), SlotSemantics.CONFIG);
		createPlayerInventorySlots(inventory);
	}

	/** Builds the menu type. Registration is up to the loader module. */
	public static MenuType<CraftingWatchdogMenu> buildType(Identifier id) {
		return MenuTypeBuilder.create(CraftingWatchdogMenu::new, CraftingWatchdogPart.class)
				.withMenuTitle(CraftingWatchdogPart::getName)
				.withInitialData((host, buffer) -> {
					GenericStack.writeBuffer(host.getConfig().getStack(0), buffer);
					buffer.writeVarInt(host.seconds());
				}, (host, menu, buffer) -> {
					host.getConfig().setStack(0, GenericStack.readBuffer(buffer));
					menu.seconds = buffer.readVarInt();
				})
				.buildUnregistered(id);
	}

	@Override
	public void broadcastChanges() {
		if (isServerSide()) {
			seconds = part.seconds();
			WatchdogReport report = part.report();
			running = report.running();
			job = report.job();
			waitingFor = report.waitingFor() == null ? null : new GenericStack(report.waitingFor(), 0);
			waitedSeconds = report.ticks() / 20;
			stuck = report.stuck();
			offline = DeviceState.offline(part.getMainNode());
		}
		super.broadcastChanges();
	}

	public int seconds() {
		return seconds;
	}

	public void setSeconds(int value) {
		if (isClientSide()) {
			int wanted = StallTracker.clampSeconds(value);
			// The field also reports what it is only shown. Sent back, that undid what another player typed next.
			if (wanted != seconds) {
				seconds = wanted;
				sendClientAction(SET_SECONDS, seconds);
			}
		} else if (stillValid(getPlayer())) {
			part.setSeconds(value);
			seconds = part.seconds();
		}
	}
}
