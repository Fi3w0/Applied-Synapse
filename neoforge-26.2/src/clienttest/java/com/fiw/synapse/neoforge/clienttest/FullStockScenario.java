package com.fiw.synapse.neoforge.clienttest;

import java.util.List;

import com.fiw.synapse.client.StockKeeperScreen;
import com.fiw.synapse.core.RuleOptions;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.fiw.synapse.stock.StockRules;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;

/** A Stock Keeper with all nine rules at their largest numbers, every option and four Speed Cards. */
final class FullStockScenario implements ClientScenario {
	@Override
	public String name() {
		return "stock_keeper_full";
	}

	@Override
	public void run(TestClient test) {
		List<Item> items = List.of(Items.CUT_COPPER_STAIRS.waxed().weathered(), Items.GOLD_INGOT, Items.DIAMOND,
				Items.COPPER_INGOT, Items.REDSTONE, Items.COAL, Items.LAPIS_LAZULI, Items.EMERALD);
		test.onServer(server -> {
			PartRig.build(server, AEParts.TERMINAL::asItem);
			server.overworld().setBlockAndUpdate(PartRig.CABLE, StockContent.block.get().defaultBlockState());
			var keeper = keeper(server);
			for (int row = 0; row < StockRules.SIZE; row++) {
				keeper.setRuleKey(row, row < items.size() ? AEItemKey.of(items.get(row)) : AEFluidKey.of(Fluids.LAVA));
				keeper.setRuleTarget(row, StockRules.MAX_TARGET - row * 1_234_567);
				keeper.setRuleOptions(row, new RuleOptions(true, true, StockRules.MAX_TARGET, false));
				keeper.getUpgrades().addItems(AEItems.SPEED_CARD.stack());
			}
			for (int row = 1; row < items.size(); row++) {
				var form = keeper.form(row);
				if (form != null) {
					keeper.store().add(form.compressed(), 1_234_567L * row);
				}
			}
		});
		test.waitServer("the keeper online", server -> keeper(server).node().isActive());
		ScreenChecks.openByUse(test, StockKeeperScreen.class);
		test.waitClient("nine rules", () -> menu(test).target(8) > 0 && menu(test).options(8).refill());
		ScreenChecks.shoot(test, "nine_rules");
		var fluid = test.client(() -> menu(test).getSlot(8));
		ScreenChecks.clickPanel(test, fluid.x + 8, fluid.y + 8);
		ScreenChecks.shoot(test, "fluid_selected");
		ScreenChecks.close(test);
	}

	private static com.fiw.synapse.stock.StockKeeperMenu menu(TestClient test) {
		return ((StockKeeperScreen) test.minecraft.gui.screen()).getMenu();
	}

	private static StockKeeperBlockEntity keeper(net.minecraft.server.MinecraftServer server) {
		return (StockKeeperBlockEntity) server.overworld().getBlockEntity(PartRig.CABLE);
	}
}
