package com.fiw.synapse.bus;

import com.fiw.synapse.card.CardContent;
import com.fiw.synapse.filter.FilterContent;
import com.fiw.synapse.filter.KeyRuleFilter;
import com.fiw.synapse.machine.DeviceState;
import com.fiw.synapse.machine.UpgradeablePartMenu;

import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;

import appeng.api.config.Settings;
import appeng.api.util.IConfigManager;
import appeng.menu.MenuOpener;
import appeng.menu.guisync.ClientActionKey;
import appeng.menu.guisync.GuiSync;
import appeng.parts.AEBasePart;

/**
 * The screen of all three Rule buses: AE2's upgrade slots and redstone mode, plus a summary of
 * the installed cards. The numbers reach the client through AE2's {@link GuiSync} fields.
 */
public class RuleBusMenu extends UpgradeablePartMenu<RuleBusHost> {
	/** Rules on the installed Rule Filter, or -1 without one. */
	@GuiSync(20)
	public int ruleCount = -1;
	@GuiSync(21)
	public boolean elseAllow;
	/** N of the installed Regulator Card, or -1 without one. */
	@GuiSync(22)
	public long regulator = -1;
	/** 0: the bus has no bound, 1: off, 2: on, 3: turned off because AE2 changed. */
	@GuiSync(23)
	public int boundState;
	@GuiSync(24)
	public int bound;
	/** Why the bus stands still, or null. A missing Rule Filter has its own place on the screen. */
	@GuiSync(25)
	public Component trouble;
	@GuiSync(26)
	public Component lastMoved;

	/** Finding out why a bus is stuck asks the inventory and the network, so not on every tick. */
	private static final int REPORT_TICKS = 10;
	private int sinceReport = REPORT_TICKS;

	public static final int BOUND_NONE = 0;
	public static final int BOUND_OFF = 1;
	public static final int BOUND_ON = 2;
	public static final int BOUND_UNAVAILABLE = 3;

	private static final ClientActionKey<Integer> SET_BOUND = new ClientActionKey<>("setBound");

	public RuleBusMenu(MenuType<?> type, int id, Inventory inventory, RuleBusHost host) {
		super(type, id, inventory, host);
		registerClientAction(SET_BOUND, ByteBufCodecs.INT, this::setBound);
	}

	/** The bound's number, typed on the screen. */
	public void setBound(int value) {
		if (isClientSide()) {
			sendClientAction(SET_BOUND, value);
		} else if (stillValid(getPlayer()) && getHost() instanceof PriorityBoundHost host && PriorityBounds.available()) {
			host.setPriority(value);
		}
	}

	@Override
	public void broadcastChanges() {
		if (isServerSide()) {
			KeyRuleFilter filter = getHost().installedFilter();
			ruleCount = filter == null ? -1 : filter.rules().rules().size();
			elseAllow = filter != null && filter.rules().invert();
			regulator = getHost().regulatorLimit();
			if (getHost() instanceof PriorityBoundHost host) {
				boundState = !PriorityBounds.available() ? BOUND_UNAVAILABLE
						: host.boundEnabled() ? BOUND_ON : BOUND_OFF;
				bound = host.getPriority();
			}
			if (++sinceReport >= REPORT_TICKS) {
				sinceReport = 0;
				report(filter != null);
			}
		}
		super.broadcastChanges();
	}

	private void report(boolean filter) {
		Component offline = getHost() instanceof AEBasePart part ? DeviceState.offline(part.getMainNode()) : null;
		trouble = offline != null ? offline : filter ? BusReport.trouble(getHost()) : null;
		lastMoved = BusReport.lastMoved(getHost());
	}

	/** AE2 also reads a fuzzy mode here and throws on a host without one, such as the storage bus. */
	@Override
	protected void loadSettingsFromHost(IConfigManager settings) {
		if (settings.hasSetting(Settings.REDSTONE_CONTROLLED)) {
			setRedStoneMode(settings.getSetting(Settings.REDSTONE_CONTROLLED));
		}
	}

	/** Server side: a button from the screen. */
	void apply(Player player, RuleBusPayload.Op op) {
		PriorityBoundHost bounded = getHost() instanceof PriorityBoundHost host && PriorityBounds.available()
				? host : null;
		switch (op) {
			case BOUND_ON, BOUND_OFF -> {
				if (bounded != null) {
					bounded.setBoundEnabled(op == RuleBusPayload.Op.BOUND_ON);
				}
			}
			case EDIT_FILTER -> open(player, FilterContent.busMenu.get(), installed(FilterContent.item.get()));
			case EDIT_REGULATOR -> open(player, CardContent.busRegulatorMenu.get(),
					installed(CardContent.regulator.get()));
		}
	}

	private boolean installed(Item card) {
		return getHost().getUpgrades().isInstalled(card);
	}

	private void open(Player player, MenuType<?> screen, boolean allowed) {
		if (allowed && getLocator() != null) {
			MenuOpener.open(screen, player, getLocator());
		}
	}
}
