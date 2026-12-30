package com.fiw.synapse.gametest;

import static com.fiw.synapse.gametest.AutomationNetwork.check;

import java.util.function.Consumer;
import java.util.Map;
import java.util.List;
import java.util.concurrent.Future;

import com.fiw.synapse.ring.AimPayload;
import com.fiw.synapse.core.scanner.ProblemKind;
import com.fiw.synapse.crafting.CraftingWatchdogPart;
import com.fiw.synapse.crafting.WatchdogContent;
import com.fiw.synapse.crafting.queue.CraftingQueueBlockEntity;
import com.fiw.synapse.crafting.queue.QueueFallback;
import com.fiw.synapse.farming.FarmingContent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.pedroksl.advanced_ae.common.entities.AdvPatternProviderEntity;
import net.pedroksl.advanced_ae.common.helpers.AutoCraftingContainer;

import appeng.api.config.Actionable;
import appeng.api.stacks.KeyCounter;
import appeng.api.stacks.GenericStack;
import appeng.api.config.Settings;
import appeng.api.config.LockCraftingMode;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.security.IActionSource;
import appeng.api.networking.ticking.IGridTickable;
import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.util.AEColor;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.crafting.CraftingPlan;

/**
 * Tests next to Advanced AE. Its Quantum Computer is one multiblock that runs many jobs: AE2 sees
 * a CPU for each running job and one more with the storage that is left.
 */
final class AdvancedAeTests {
	private static final int BOOT_TICKS = 60;
	/** What the first job leaves free: too little for a second one. */
	private static final long LEFT = 4;
	private static final AEItemKey COBBLE = AEItemKey.of(Items.COBBLESTONE);
	private static final AEItemKey STONE = AEItemKey.of(Items.STONE);
	/** On top of the drive: a lone core is a whole computer, with a connection above and below only. */
	private static final BlockPos COMPUTER = new BlockPos(1, 2, 1);

	/** A job that fits the computer but not what is left of it waits, and starts when the first ends. */
	static void queueWaitsForSharedStorage(GameTestHelper helper) {
		CraftingQueueBlockEntity queue = build(helper);
		fillComputer(helper, queue)
				.thenExecute(() -> check(helper, queue.enqueue(STONE, 20), "the queue refused the job"))
				.thenIdle(60)
				.thenExecute(() -> {
					check(helper, queue.queue().size() == 1, "the job did not wait: " + queue.lastStatus().getString());
					grid(helper, queue).getCraftingService().getCpus().forEach(cpu -> cpu.cancelJob());
				})
				.thenWaitUntil(() -> check(helper, queue.queue().isEmpty() && queue.cpus().busy() == 1,
						"the job did not start once the computer was free"))
				.thenSucceed();
	}

	/** The queue counts the whole computer as room, so AE2's confirm screen may offer the queue. */
	static void everyJobSeesTheWholeComputer(GameTestHelper helper) {
		CraftingQueueBlockEntity queue = build(helper);
		long[] whole = new long[1];
		ICraftingPlan[] small = new ICraftingPlan[1];
		fillComputer(helper, queue, whole, small)
				.thenExecute(() -> {
					check(helper, queue.cpus().largestBytes() == whole[0], "sees " + queue.cpus().largestBytes()
							+ " bytes of " + whole[0]);
					check(helper, queue.cpus().largestFreeBytes() == LEFT, "free " + queue.cpus().largestFreeBytes());
					var player = TestCompat.player(helper, GameType.SURVIVAL);
					check(helper, QueueFallback.queueFor(grid(helper, queue), player, sized(small[0], whole[0])) == queue,
							"the queue was not offered for a job that fits the computer");
					check(helper, QueueFallback.queueFor(grid(helper, queue), player, sized(small[0], whole[0] + 1)) == null,
							"the queue was offered for a job that never fits");
				})
				.thenSucceed();
	}

	/** The watchdog names the item a job in the Quantum Computer waits for. */
	@SuppressWarnings("unchecked")
	static void watchdogKnowsWhatIsMissing(GameTestHelper helper) {
		CraftingQueueBlockEntity queue = build(helper);
		BlockPos cable = helper.absolutePos(new BlockPos(0, 1, 3));
		PartHelper.setPart(helper.getLevel(), cable, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		CraftingWatchdogPart watchdog = PartHelper.setPart(helper.getLevel(), cable, Direction.SOUTH, null,
				(IPartItem<CraftingWatchdogPart>) WatchdogContent.item.get());
		check(helper, watchdog != null, "the watchdog was not placed");
		watchdog.setSeconds(1);
		fillComputer(helper, queue)
				.thenWaitUntil(() -> check(helper, watchdog.isStuck(), "the watchdog did not fire"))
				.thenExecute(() -> check(helper, STONE.equals(watchdog.report().waitingFor()),
						"waiting for " + watchdog.report().waitingFor()))
				.thenSucceed();
	}

	/** The Network Scanner reads the patterns in an Advanced Pattern Provider too. */
	static void brokenPatternInTheAdvancedProvider(GameTestHelper helper) {
		BlockPos cable = ScannerTests.buildRow(helper, 0);
		BlockPos provider = new BlockPos(1, 1, 1);
		helper.setBlock(provider, block("adv_pattern_provider"));
		var patterns = AdvPatternProviderEntity.class.cast(TestCompat.at(helper, provider)).getLogic().getPatternInv();
		patterns.addItems(ScannerTests.nuggetPattern(helper));
		patterns.addItems(ScannerTests.stalePattern(helper));
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					var problems = ScannerTests.scan(helper, ScannerTests.link(helper, cable), cable);
					check(helper, ScannerTests.count(problems, ProblemKind.BROKEN_PATTERN) == 1, "got " + problems);
				})
				.thenSucceed();
	}

	/** A Quantum Crafter is no pattern provider to AE2, but its patterns break the same way. */
	static void brokenPatternInTheQuantumCrafter(GameTestHelper helper) {
		BlockPos cable = ScannerTests.buildRow(helper, 0);
		BlockPos pos = new BlockPos(1, 1, 1);
		helper.setBlock(pos, block("quantum_crafter"));
		var patterns = crafter(helper, pos).getTerminalPatternInventory();
		patterns.setItemDirect(0, ScannerTests.nuggetPattern(helper));
		patterns.setItemDirect(1, ScannerTests.stalePattern(helper));
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					var problems = ScannerTests.scan(helper, ScannerTests.link(helper, cable), cable);
					check(helper, ScannerTests.count(problems, ProblemKind.BROKEN_PATTERN) == 1, "got " + problems);
				})
				.thenSucceed();
	}

	/** It crafts on its own, without a job AE2 could refuse: not an item an admin switched off. */
	static void crafterStopsWithTheSwitch(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		BlockPos pos = RingRig.DRIVE.east();
		helper.setBlock(pos, block("quantum_crafter"));
		AutoCraftingContainer crafter = crafter(helper, pos);
		crafter.getTerminalPatternInventory().setItemDirect(0, FeatureSwitchTests.rangeCardPattern(helper));
		if (!crafter.getEnabledPatternSlots().get(0)) {
			crafter.toggleEnablePattern(0);
		}
		AEItemKey made = AEItemKey.of(FarmingContent.rangeCard.get());
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> SwitchedOff.during("range_card", () -> {
					rig.insert(AEItems.ADVANCED_CARD.asItem(), 4);
					rig.insert(AEItems.WIRELESS_BOOSTER.asItem(), 4);
					rig.insert(Items.ENDER_PEARL, 4);
					for (int i = 0; i < 5; i++) {
						((IGridTickable) crafter).tickingRequest(((IActionHost) crafter).getActionableNode(), 1);
					}
					check(helper, rig.stored(made) == 0 && rig.stored(Items.ENDER_PEARL) == 4,
							"it made " + rig.stored(made) + " of a disabled item");
				}))
				.thenWaitUntil(() -> check(helper, rig.stored(made) == 4, "it did not go on: " + rig.stored(made)))
				.thenSucceed();
	}

	/** The Network Scanner reports an Advanced Pattern Provider that waits for a result too long. */
	static void waitingAdvancedProvider(GameTestHelper helper) {
		BlockPos cable = ScannerTests.buildRow(helper, 0);
		BlockPos provider = new BlockPos(1, 1, 1);
		helper.setBlock(provider, block("adv_pattern_provider"));
		// The chest takes the cobblestone and never gives stone back.
		helper.setBlock(provider.above(), Blocks.CHEST);
		var logic = AdvPatternProviderEntity.class.cast(TestCompat.at(helper, provider)).getLogic();
		logic.getPatternInv().addItems(TestCompat.processing(
				List.of(new GenericStack(COBBLE, 1)), List.of(new GenericStack(STONE, 1))));
		logic.getConfigManager().putSetting(Settings.LOCK_CRAFTING_MODE, LockCraftingMode.LOCK_UNTIL_RESULT);
		var link = ScannerTests.link(helper, cable);
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					KeyCounter input = new KeyCounter();
					input.add(COBBLE, 1);
					check(helper, logic.pushPattern(logic.getAvailablePatterns().get(0), new KeyCounter[] { input }),
							"the provider did not push");
					var problems = ScannerStuckTests.scan(helper, cable, link);
					check(helper, ScannerTests.count(problems, ProblemKind.PROVIDER_WAITING) == 0, "too early: " + problems);
				})
				.thenWaitUntil(() -> {
					var problems = ScannerStuckTests.scan(helper, cable, link);
					check(helper, ScannerTests.count(problems, ProblemKind.PROVIDER_WAITING) == 1, "got " + problems);
				})
				.thenSucceed();
	}

	/** The ring's crosshair tells a Quantum Computer that runs a job from an idle one. */
	static void aimKnowsABusyComputer(GameTestHelper helper) {
		CraftingQueueBlockEntity queue = build(helper);
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> RingAimTests.expect(helper, COMPUTER, null, AimPayload.Kind.ONLINE));
		fillComputer(helper, queue)
				.thenExecute(() -> RingAimTests.expect(helper, COMPUTER, null, AimPayload.Kind.CRAFTING))
				.thenExecute(() -> RingAimTests.expect(helper, queue.getBlockPos().subtract(helper.absolutePos(BlockPos.ZERO)),
						null, AimPayload.Kind.ONLINE))
				.thenSucceed();
	}

	/** Through its interface: the block entity itself needs a library that is not there to compile against. */
	private static AutoCraftingContainer crafter(GameTestHelper helper, BlockPos pos) {
		return (AutoCraftingContainer) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
	}

	/** The queue's test network with a Quantum Computer as its only crafting CPU. */
	private static CraftingQueueBlockEntity build(GameTestHelper helper) {
		CraftingQueueBlockEntity queue = CraftingQueueTests.buildNetwork(helper);
		helper.setBlock(new BlockPos(2, 1, 1), Blocks.AIR);
		helper.setBlock(COMPUTER, block("quantum_core"));
		return queue;
	}

	private static GameTestSequence fillComputer(GameTestHelper helper, CraftingQueueBlockEntity queue) {
		return fillComputer(helper, queue, new long[1], new ICraftingPlan[1]);
	}

	/** Runs a job that never ends and takes all of the computer but {@link #LEFT} bytes. */
	private static GameTestSequence fillComputer(GameTestHelper helper, CraftingQueueBlockEntity queue, long[] whole,
			ICraftingPlan[] plan) {
		Future<?>[] planning = new Future<?>[1];
		IActionSource source = IActionSource.ofMachine(queue);
		return helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					IGrid grid = grid(helper, queue);
					grid.getStorageService().getInventory().insert(COBBLE, 200, Actionable.MODULATE, source);
					planning[0] = grid.getCraftingService().beginCraftingCalculation(helper.getLevel(), () -> source,
							STONE, 1, CalculationStrategy.REPORT_MISSING_ITEMS);
				})
				.thenWaitUntil(() -> check(helper, planning[0].isDone(), "still planning"))
				.thenExecute(() -> {
					var cpus = List.copyOf(grid(helper, queue).getCraftingService().getCpus());
					check(helper, cpus.size() == 1, "expected one idle computer, got " + cpus.size());
					whole[0] = cpus.get(0).getAvailableStorage();
					plan[0] = (ICraftingPlan) TestCompat.now(planning[0]);
					var result = grid(helper, queue).getCraftingService().submitJob(sized(plan[0], whole[0] - LEFT),
							null, null, false, source);
					check(helper, result.successful(), "job refused: " + result.errorCode());
				})
				.thenIdle(5);
	}

	private static ICraftingPlan sized(ICraftingPlan plan, long bytes) {
		return new CraftingPlan(plan.finalOutput(), bytes, plan.simulation(), plan.multiplePaths(), plan.usedItems(),
				plan.emittedItems(), plan.missingItems(), plan.patternTimes());
	}

	private static IGrid grid(GameTestHelper helper, CraftingQueueBlockEntity queue) {
		return CraftingQueueTests.activeGrid(helper, queue);
	}

	static void all(Map<String, Consumer<GameTestHelper>> tests) {
		tests.put("addon_quantum_queue", AdvancedAeTests::queueWaitsForSharedStorage);
		tests.put("addon_quantum_capacity", AdvancedAeTests::everyJobSeesTheWholeComputer);
		tests.put("addon_quantum_watchdog", AdvancedAeTests::watchdogKnowsWhatIsMissing);
		tests.put("addon_quantum_history",
				helper -> CraftHistoryTests.playerCraftIsLogged(helper, AdvancedAeTests.block("quantum_core")));
		tests.put("addon_adv_provider_patterns", AdvancedAeTests::brokenPatternInTheAdvancedProvider);
		tests.put("addon_adv_provider_waiting", AdvancedAeTests::waitingAdvancedProvider);
		tests.put("addon_quantum_crafter_patterns", AdvancedAeTests::brokenPatternInTheQuantumCrafter);
		tests.put("addon_quantum_crafter_switch", AdvancedAeTests::crafterStopsWithTheSwitch);
		tests.put("addon_import_export_bus_refused", AdvancedAeBusTests::importExportBusRefused);
		tests.put("addon_advanced_bus_refused", AdvancedAeBusTests::advancedBusRefused);
		tests.put("addon_import_export_bus_filter", AdvancedAeBusTests::filteredItemsStay);
		tests.put("addon_advanced_bus_surplus", AdvancedAeBusTests::surplusRefused);
		tests.put("addon_quantum_aim", AdvancedAeTests::aimKnowsABusyComputer);
	}

	private AdvancedAeTests() {
	}

	/** By name: the add-on's own list needs a library the compiler does not see. */
	static net.minecraft.world.level.block.Block block(String name) {
		return net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(
				new net.minecraft.resources.ResourceLocation("advanced_ae", name));
	}
}
