package com.fiw.synapse.neoforge.clienttest;

import com.fiw.synapse.client.HarvestPlaneScreen;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.farming.HarvestPlanePart;

import net.minecraft.world.item.ItemStack;

import appeng.core.definitions.AEItems;

/** A Harvesting Plane with its six slots taken by modules and cards, and what its screen says of them. */
final class FullPlaneScenario implements ClientScenario {
	@Override
	public String name() {
		return "harvesting_plane_full";
	}

	@Override
	public void run(TestClient test) {
		test.onServer(server -> {
			PartRig.build(server, () -> FarmingContent.plane.get().asItem());
			var upgrades = ((HarvestPlanePart) PartRig.part(server)).getUpgrades();
			upgrades.addItems(new ItemStack(FarmingContent.treeFellerModule.get()));
			upgrades.addItems(new ItemStack(FarmingContent.cropHarvesterModule.get()));
			upgrades.addItems(new ItemStack(FarmingContent.replantModule.get()));
			upgrades.addItems(new ItemStack(FarmingContent.rangeCard.get()));
			upgrades.addItems(new ItemStack(FarmingContent.rangeCard.get()));
			upgrades.addItems(AEItems.SPEED_CARD.stack());
		});
		test.waitServer("the plane on the network", server -> PartRig.part(server).getGridNode() != null
				&& PartRig.part(server).getGridNode().isActive());
		ScreenChecks.openByUse(test, HarvestPlaneScreen.class);
		ScreenChecks.shoot(test, "modules");
		ScreenChecks.close(test);
	}
}
