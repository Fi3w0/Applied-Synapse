package com.fiw.synapse.clienttest;

import com.google.common.util.concurrent.Futures;
import java.util.List;
import java.util.concurrent.Future;

import org.lwjgl.glfw.GLFW;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleExportBusPart;
import com.fiw.synapse.card.CardContent;
import com.fiw.synapse.client.bus.RuleBusScreen;
import com.fiw.synapse.client.crafting.CraftingWatchdogScreen;
import com.fiw.synapse.client.emitter.AnalogLevelEmitterScreen;
import com.fiw.synapse.crafting.CraftingWatchdogPart;
import com.fiw.synapse.crafting.WatchdogContent;
import com.fiw.synapse.emitter.AnalogLevelEmitterPart;
import com.fiw.synapse.emitter.EmitterContent;
import com.fiw.synapse.filter.FilterContent;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;

/**
 * Part screens with something to say, all about the item with the longest vanilla name: an
 * Analog Level Emitter with stock and huge bounds, a Crafting Watchdog with a stuck job, and a
 * Rule Export Bus with every card and its priority bound on.
 */
final class FullPartsScenario implements ClientScenario {
	private static final long HUGE = 999_999_999_999_999_999L;

	@Override
	public String name() {
		return "parts_full";
	}

	@Override
	public void run(TestClient test) {
		test.onServer(server -> PartRig.build(server, EmitterContent.item));
		active(test);
		test.onServer(server -> {
			var part = (AnalogLevelEmitterPart) PartRig.part(server);
			part.getConfig().setStack(0, new GenericStack(longName(), 1));
			part.setBounds(0, HUGE);
			grid(server).getStorageService().getInventory().insert(longName(), 123_456, Actionable.MODULATE,
					IActionSource.empty());
		});
		open(test, AnalogLevelEmitterScreen.class);
		test.waitClient("the stock", () -> ((AnalogLevelEmitterScreen) test.minecraft.screen).getMenu().stock == 123_456);
		shoot(test, "analog_watching");

		stuckJob(test);
		open(test, CraftingWatchdogScreen.class);
		test.waitClient("a stuck job", () -> ((CraftingWatchdogScreen) test.minecraft.screen).getMenu().stuck);
		shoot(test, "watchdog_stuck");

		test.onServer(server -> PartRig.build(server, BusContent.exportBus));
		active(test);
		test.onServer(server -> {
			var upgrades = ((RuleExportBusPart) PartRig.part(server)).getUpgrades();
			upgrades.addItems(new ItemStack(FilterContent.item.get()));
			upgrades.addItems(new ItemStack(CardContent.regulator.get()));
			upgrades.addItems(AEItems.REDSTONE_CARD.stack());
		});
		open(test, RuleBusScreen.class);
		ScreenChecks.press(test, "gui.applied_synapse.rule_bus.bound_off");
		test.waitClient("the bound on", () -> ((RuleBusScreen) test.minecraft.screen).getMenu().boundState
				== com.fiw.synapse.bus.RuleBusMenu.BOUND_ON);
		shoot(test, "bus_all_cards");
	}

	/** One job whose machine never answers, watched by a Crafting Watchdog set to one second. */
	private static void stuckJob(TestClient test) {
		test.onServer(server -> {
			PartRig.build(server, WatchdogContent.item);
			var level = server.overworld();
			level.setBlockAndUpdate(PartRig.CABLE.east(), AEBlocks.CRAFTING_STORAGE_64K.block().defaultBlockState());
			var provider = PartRig.CABLE.north();
			level.setBlockAndUpdate(provider, AEBlocks.PATTERN_PROVIDER.block().defaultBlockState());
			level.setBlockAndUpdate(provider.above(), Blocks.CHEST.defaultBlockState());
			((PatternProviderBlockEntity) level.getBlockEntity(provider)).getLogic().getPatternInv()
					.addItems(PatternDetailsHelper.encodeProcessingPattern(
							stacks(new GenericStack(AEItemKey.of(Items.COBBLESTONE), 1)),
							stacks(new GenericStack(longName(), 1))));
		});
		active(test);
		test.waitServer("the pattern", server -> grid(server).getCraftingService().isCraftable(longName()));
		Future<?> planning = test.server(server -> {
			((CraftingWatchdogPart) PartRig.part(server)).setSeconds(1);
			// The stock of the last network would answer the request without a craft.
			grid(server).getStorageService().getInventory().extract(longName(), Long.MAX_VALUE, Actionable.MODULATE,
					IActionSource.empty());
			grid(server).getStorageService().getInventory().insert(AEItemKey.of(Items.COBBLESTONE), 10,
					Actionable.MODULATE, IActionSource.empty());
			IActionSource source = IActionSource.ofMachine((CraftingWatchdogPart) PartRig.part(server));
			return grid(server).getCraftingService().beginCraftingCalculation(server.overworld(), () -> source, longName(), 1,
					CalculationStrategy.REPORT_MISSING_ITEMS);
		});
		test.waitServer("the plan", server -> planning.isDone());
		test.onServer(server -> {
			var result = grid(server).getCraftingService().submitJob((ICraftingPlan) Futures.getUnchecked(planning), null, null,
					false, IActionSource.ofMachine((CraftingWatchdogPart) PartRig.part(server)));
			test.check(result.successful(), "job refused: " + result.errorCode());
		});
	}

	/** Not a constant: item keys can only be made once the game has loaded. */
	private static AEItemKey longName() {
		return AEItemKey.of(Items.WAXED_WEATHERED_CUT_COPPER_STAIRS);
	}

	private static void active(TestClient test) {
		test.waitServer("the part on the network", server -> PartRig.part(server).getGridNode() != null
				&& PartRig.part(server).getGridNode().isActive());
		test.waitTicks(10);
	}

	private static IGrid grid(MinecraftServer server) {
		return PartRig.part(server).getGridNode().getGrid();
	}

	private static void open(TestClient test, Class<? extends Screen> screen) {
		test.waitTicks(10);
		test.input.click(TestInput.RIGHT);
		test.waitClient(screen.getSimpleName(), () -> screen.isInstance(test.minecraft.screen));
		test.waitTicks(5);
	}

	private static void shoot(TestClient test, String name) {
		test.input.move(1, 1);
		test.screenshot(name);
		ScreenChecks.insideWindow(test);
		test.input.key(GLFW.GLFW_KEY_ESCAPE);
		test.waitClient("the screen to close", () -> test.minecraft.screen == null);
	}

	private static GenericStack[] stacks(GenericStack... stacks) {
		return stacks;
	}
}
