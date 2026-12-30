package com.fiw.synapse.neoforge.clienttest;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleBusHost;
import com.fiw.synapse.client.HarvestPlaneScreen;
import com.fiw.synapse.client.StockKeeperScreen;
import com.fiw.synapse.client.ae.AmountField;
import com.fiw.synapse.client.bus.RuleBusScreen;
import com.fiw.synapse.core.RuleOptions;
import com.fiw.synapse.core.filter.RuleFilter;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.farming.HarvestPlanePart;
import com.fiw.synapse.filter.FilterContent;
import com.fiw.synapse.filter.RuleFilterItem;
import com.fiw.synapse.stock.StockTrouble;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;

/** What a new player reads on the screen of a part that does nothing: why, and what it needs. */
final class StandstillScenario implements ClientScenario {
	private static final String BUS = "tooltip.applied_synapse.rule_bus.";
	private static final String PLANE = "gui.applied_synapse.harvesting_plane.";
	private static final String STOCK = "gui.applied_synapse.stock_keeper.";

	@Override
	public String name() {
		return "standstill";
	}

	@Override
	public void run(TestClient test) {
		bus(test);
		plane(test);
		keeper(test);
	}

	/** An Export Bus with a filter, first with nothing in front of it, then with a chest. */
	private static void bus(TestClient test) {
		PartRig.swap(test, BusContent.exportBus);
		test.onServer(server -> {
			ItemStack filter = new ItemStack(FilterContent.item.get());
			RuleFilterItem.setFilter(filter, RuleFilter.EMPTY.withInvert(true));
			((RuleBusHost) PartRig.part(server)).getUpgrades().addItems(filter);
		});
		ScreenChecks.openByUse(test, RuleBusScreen.class);
		reads(test, BUS + "idle_no_target");
		ScreenChecks.shoot(test, "bus_no_target");
		// The mouse is out of the way and the player stands there: the chest goes in from the server.
		test.onServer(server -> server.overworld().setBlockAndUpdate(PartRig.CABLE.south(),
				Blocks.CHEST.defaultBlockState()));
		reads(test, "gui.applied_synapse.rule_bus.nothing_moved");
		ScreenChecks.shoot(test, "bus_nothing_moved");
		test.onServer(server -> PartRig.part(server).getGridNode().getGrid().getStorageService().getInventory()
				.insert(AEItemKey.of(Items.IRON_INGOT), 1, Actionable.MODULATE, IActionSource.empty()));
		reads(test, BUS + "last_moved", Component.translatable("item.minecraft.iron_ingot"), "1");
		ScreenChecks.shoot(test, "bus_last_moved");
		ScreenChecks.close(test);
		test.onServer(server -> server.overworld().removeBlock(PartRig.CABLE.south(), false));
	}

	/** A Replant Module alone does nothing; with the Crop Harvester there is just nothing to harvest. */
	private static void plane(TestClient test) {
		PartRig.swap(test, () -> FarmingContent.plane.get().asItem());
		install(test, FarmingContent.replantModule.get());
		ScreenChecks.openByUse(test, HarvestPlaneScreen.class);
		reads(test, PLANE + "replant_alone");
		ScreenChecks.shoot(test, "plane_replant_alone");
		install(test, FarmingContent.cropHarvesterModule.get());
		reads(test, PLANE + "nothing_ripe");
		ScreenChecks.shoot(test, "plane_nothing_ripe");
		ScreenChecks.close(test);
	}

	private static void install(TestClient test, Item card) {
		test.onServer(server -> ((HarvestPlanePart) PartRig.part(server)).getUpgrades().addItems(new ItemStack(card)));
	}

	/** Sticks that cannot be made, dirt that cannot leave. */
	private static void keeper(TestClient test) {
		test.onServer(StockKeeperScenario::build);
		test.waitServer("the keeper on the network", server -> StockKeeperScenario.keeper(server).node().isActive());
		test.onServer(server -> {
			var keeper = StockKeeperScenario.keeper(server);
			keeper.node().getGrid().getStorageService().getInventory().insert(AEItemKey.of(Items.DIRT), 300,
					Actionable.MODULATE, IActionSource.ofMachine(keeper));
			keeper.setRuleItem(0, AEItemKey.of(Items.STICK));
			keeper.setRuleOptions(0, RuleOptions.NONE.withCraft(true));
			keeper.setRuleItem(1, AEItemKey.of(Items.DIRT));
			keeper.setRuleOptions(1, RuleOptions.NONE.withMax(100));
		});
		ScreenChecks.openByUse(test, StockKeeperScreen.class);
		test.waitClient("both troubles", () -> screen(test).getMenu().trouble(0) == StockTrouble.NO_PATTERN
				&& screen(test).getMenu().trouble(1) == StockTrouble.NO_INVENTORY);
		hover(test, test.client(() -> test.minecraft.gui.screen().children().stream()
				.filter(child -> child instanceof AbstractWidget widget && widget.getMessage().getString()
						.equals(Component.translatable(STOCK + "craft").getString()))
				.map(AbstractWidget.class::cast).findFirst().orElseThrow()));
		reads(test, STOCK + "craft_no_pattern");
		test.screenshot("keeper_no_pattern");
		var slot = test.client(() -> screen(test).getMenu().getSlot(1));
		ScreenChecks.clickPanel(test, slot.x + 8, slot.y + 8);
		test.waitClient("the maximum in red", () -> ((AmountField) ScreenChecks.fields(test).get(1)).isRed());
		hover(test, test.client(() -> ScreenChecks.fields(test).get(1)));
		reads(test, STOCK + "maximum_stays");
		test.screenshot("keeper_no_inventory");
		ScreenChecks.close(test);
	}

	private static StockKeeperScreen screen(TestClient test) {
		return (StockKeeperScreen) test.minecraft.gui.screen();
	}

	/** Long enough for the tooltip of a button, which comes late. */
	private static void hover(TestClient test, AbstractWidget widget) {
		int[] at = test.client(() -> new int[] { widget.getX() + 6, widget.getY() + widget.getHeight() / 2 });
		test.input.move(at[0], at[1]);
		test.waitTicks(20);
	}

	private static void reads(TestClient test, String key, Object... about) {
		String line = Component.translatable(key, about).getString();
		test.waitClient("\"" + line + "\"", () -> LayoutChecks.uncut(test, line));
	}
}
