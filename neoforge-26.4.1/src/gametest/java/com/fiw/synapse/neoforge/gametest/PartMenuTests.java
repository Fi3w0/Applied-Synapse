package com.fiw.synapse.neoforge.gametest;

import java.util.List;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleBusHost;
import com.fiw.synapse.bus.RuleBusMenu;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.farming.HarvestPlaneMenu;
import com.fiw.synapse.farming.HarvestPlanePart;
import com.fiw.synapse.filter.FilterContent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

import appeng.api.parts.IPart;
import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.util.AEColor;
import appeng.core.definitions.AEParts;

/**
 * The upgradeable parts' menus as the server runs them when a player opens one. AE2's menu reads
 * settings the part may not have, and the game swallows the exception.
 */
final class PartMenuTests {
	static void menusReachThePlayer(GameTestHelper helper) {
		var level = helper.getLevel();
		BlockPos cable = helper.absolutePos(new BlockPos(1, 1, 1));
		var player = helper.makeMockPlayer(GameType.SURVIVAL);
		PartHelper.setPart(level, cable, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		List<Item> buses = List.of(BusContent.importBus.get(), BusContent.exportBus.get(), BusContent.storageBus.get());
		for (int i = 0; i < buses.size(); i++) {
			IPart bus = PartHelper.setPart(level, cable, Direction.from2DDataValue(i), null, (IPartItem<?>) buses.get(i));
			((RuleBusHost) bus).getUpgrades().addItems(new ItemStack(FilterContent.item.get()));
			var menu = new RuleBusMenu(BusContent.menu.get(), 1 + i, player.getInventory(), (RuleBusHost) bus);
			menu.broadcastChanges();
			if (menu.ruleCount != 0) {
				helper.fail("the menu of " + buses.get(i) + " does not see its Rule Filter");
			}
		}
		var plane = (HarvestPlanePart) PartHelper.setPart(level, cable, Direction.UP, null, FarmingContent.plane.get());
		new HarvestPlaneMenu(FarmingContent.menu.get(), 9, player.getInventory(), plane).broadcastChanges();
		helper.succeed();
	}

	private PartMenuTests() {
	}
}
