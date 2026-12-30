package com.fiw.synapse.farming;

import com.fiw.synapse.machine.DeviceState;
import com.fiw.synapse.machine.UpgradeablePartMenu;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;

import appeng.api.util.IConfigManager;
import appeng.menu.guisync.GuiSync;

/** The plane has no settings of its own: the screen is its upgrade slots and what the plane is waiting for. */
public final class HarvestPlaneMenu extends UpgradeablePartMenu<HarvestPlanePart> {
	/** Why the plane stands still, or null. */
	@GuiSync(20)
	public Component trouble;
	/** Nothing is wrong, there is just nothing ripe in the area. */
	@GuiSync(21)
	public boolean findsNothing;

	public HarvestPlaneMenu(MenuType<HarvestPlaneMenu> type, int id, Inventory inventory, HarvestPlanePart host) {
		super(type, id, inventory, host);
	}

	@Override
	public void broadcastChanges() {
		if (isServerSide()) {
			HarvestPlanePart plane = getHost();
			Component offline = DeviceState.offline(plane.getMainNode());
			trouble = offline != null ? offline
					: plane.lacksPower() ? Component.translatable("tooltip.applied_synapse.plane.stuck_power")
							: plane.lacksRoom() ? Component.translatable("tooltip.applied_synapse.plane.stuck_room") : null;
			findsNothing = plane.findsNothing();
		}
		super.broadcastChanges();
	}

	/** AE2 reads a fuzzy and a redstone mode here and throws on a host without them, which broke the open menu. */
	@Override
	protected void loadSettingsFromHost(IConfigManager settings) {
	}
}
