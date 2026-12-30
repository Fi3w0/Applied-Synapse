package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.CABLE;
import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;
import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.grid;
import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.insert;

import java.util.List;
import java.util.concurrent.Future;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.core.scanner.ProblemBox;
import com.fiw.synapse.core.scanner.ProblemKind;
import com.fiw.synapse.core.scanner.ScannerSettings;
import com.fiw.synapse.crafting.CraftingWatchdogPart;
import com.fiw.synapse.crafting.WatchdogContent;
import com.fiw.synapse.crafting.queue.CraftingQueueBlockEntity;
import com.fiw.synapse.crafting.queue.CraftingQueueContent;
import com.fiw.synapse.grid.GridLink;
import com.fiw.synapse.grid.GridLookup;
import com.fiw.synapse.scanner.Problem;
import com.fiw.synapse.scanner.ProblemCollector;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import appeng.api.config.LockCraftingMode;
import appeng.api.config.Settings;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.IPart;
import appeng.api.parts.IPartItem;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.core.definitions.AEBlocks;

/**
 * Network Scanner checks that need time to pass: a crafting job whose machine never answers, and
 * a pattern provider locked until that result comes back. Both show only after the stuck time.
 */
final class ScannerStuckTests {
	private static final AEItemKey COBBLE = AEItemKey.of(Items.COBBLESTONE);
	private static final AEItemKey STONE = AEItemKey.of(Items.STONE);
	private static final BlockPos CPU = CABLE.east();
	private static final BlockPos PROVIDER = CABLE.south();
	private static final BlockPos QUEUE = PROVIDER.east();
	/** Two seconds stuck time instead of thirty, so the test stays short. */
	private static final ScannerSettings SETTINGS = new ScannerSettings(ScannerSettings.DEFAULT_SCAN_TICKS,
			ScannerSettings.DEFAULT_RANGE, ScannerSettings.DEFAULT_MAX_OUTLINES, 2,
			ScannerSettings.DEFAULT_ENERGY_PER_SCAN, ScannerSettings.DEFAULT_CAPACITY,
			ScannerSettings.DEFAULT_MEMORY_LIMIT, true);

	/** Scans the network of a cable with the short stuck time. */
	static List<Problem> scan(GameTestHelper helper, BlockPos cable, GridLink link) {
		IGrid grid = GridLookup.find(helper.getLevel(), helper.absolutePos(cable));
		check(helper, grid != null, "no grid at the cable");
		return ProblemCollector.scan(helper.getLevel().getServer(), link, grid, SETTINGS).problems();
	}

	private ScannerStuckTests() {
	}

	/** Stuck job and waiting provider appear after the stuck time, not before, and clear on cancel. */
	static void stuckJobAndWaitingProvider(GameTestHelper helper) {
		CraftingWatchdogPart part = AutomationNetwork.build(helper,
				(IPartItem<CraftingWatchdogPart>) WatchdogContent.item.get());
		helper.setBlock(CPU, AEBlocks.CRAFTING_STORAGE_64K.block());
		helper.setBlock(PROVIDER, AEBlocks.PATTERN_PROVIDER.block());
		helper.setBlock(QUEUE, CraftingQueueContent.block.get());
		// The chest takes the cobblestone and never gives stone back: the job waits forever.
		helper.setBlock(PROVIDER.above(), Blocks.CHEST);
		var logic = PatternProviderBlockEntity.class.cast(helper.getBlockEntity(PROVIDER)).getLogic();
		logic.getPatternInv().addItems(PatternDetailsHelper.encodeProcessingPattern(
				List.of(new GenericStack(COBBLE, 1)), List.of(new GenericStack(STONE, 1))));
		logic.getConfigManager().putSetting(Settings.LOCK_CRAFTING_MODE, LockCraftingMode.LOCK_UNTIL_RESULT);
		GridLink link = new GridLink(helper.getLevel().dimension(), helper.absolutePos(CABLE));
		IActionSource source = IActionSource.ofMachine(part);
		@SuppressWarnings("unchecked")
		Future<ICraftingPlan>[] plan = new Future[1];

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					insert(helper, part, COBBLE, 4);
					plan[0] = grid(helper, part).getCraftingService().beginCraftingCalculation(helper.getLevel(),
							() -> source, STONE, 1, CalculationStrategy.REPORT_MISSING_ITEMS);
				})
				.thenWaitUntil(() -> check(helper, plan[0].isDone(), "planning stone"))
				.thenExecute(() -> {
					var result = grid(helper, part).getCraftingService().submitJob(plan[0].resultNow(), null, null,
							false, source);
					check(helper, result.successful(), "job refused: " + result.errorCode());
				})
				.thenIdle(10)
				.thenExecute(() -> {
					// Negative: half a second in, nothing is stuck yet.
					var problems = scan(helper, part, link);
					check(helper, find(problems, ProblemKind.CRAFTING_STUCK) == null
							&& find(problems, ProblemKind.PROVIDER_WAITING) == null,
							"reported stuck before the stuck time: " + problems);
					check(helper, logic.getCraftingLockedReason() == LockCraftingMode.LOCK_UNTIL_RESULT,
							"the provider did not push and lock: " + logic.getCraftingLockedReason());
				})
				.thenWaitUntil(() -> {
					var problems = scan(helper, part, link);
					check(helper, find(problems, ProblemKind.CRAFTING_STUCK) != null
							&& find(problems, ProblemKind.PROVIDER_WAITING) != null,
							"stuck job or waiting provider not reported: " + problems);
				})
				.thenExecute(() -> {
					var problems = scan(helper, part, link);
					check(helper, covers(find(problems, ProblemKind.CRAFTING_STUCK).box(), helper.absolutePos(CPU)),
							"stuck job outline is not on the crafting CPU");
					Problem waiting = find(problems, ProblemKind.PROVIDER_WAITING);
					check(helper, covers(waiting.box(), helper.absolutePos(PROVIDER)),
							"waiting outline is not on the provider");
					check(helper, waiting.detail().getString().contains(STONE.getDisplayName().getString()),
							"waiting detail does not name stone: " + waiting.detail().getString());
					check(helper, find(notable(helper, part, link), ProblemKind.CRAFTING_STUCK) != null,
							"the HUD does not tell about a stuck job with nothing queued");
					var queue = CraftingQueueBlockEntity.class.cast(helper.getBlockEntity(QUEUE));
					check(helper, queue.enqueue(STONE, 1), "the queue refused the job");
					check(helper, find(scan(helper, part, link), ProblemKind.CRAFTING_STUCK) != null,
							"the scanner hides a stuck job while another is queued");
					check(helper, find(notable(helper, part, link), ProblemKind.CRAFTING_STUCK) == null,
							"the HUD warns about the CPU while a job is queued");
					check(helper, find(notable(helper, part, link), ProblemKind.PROVIDER_WAITING) != null,
							"a queued job hides other problems too");
					queue.clearQueue();
					grid(helper, part).getCraftingService().getCpus().forEach(ICraftingCPU::cancelJob);
				})
				.thenWaitUntil(() -> check(helper,
						find(scan(helper, part, link), ProblemKind.CRAFTING_STUCK) == null,
						"cancelled job still reported stuck"))
				.thenSucceed();
	}

	/**
	 * A Rule Import Bus holds items it may not store anywhere (priority bound above every drive):
	 * reported stuck after the stuck time, not before, and cleared once the items can go.
	 */
	static void stuckRuleBus(GameTestHelper helper) {
		RuleImportBusPart bus = BusNetwork.build(helper, BusContent.importBus.get());
		GridLink link = new GridLink(helper.getLevel().dimension(), helper.absolutePos(BusNetwork.BUS));
		AEItemKey iron = AEItemKey.of(Items.IRON_INGOT);
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					bus.setPriority(5);
					bus.setBoundEnabled(true);
					bus.holdBack(iron, 54);
				})
				.thenIdle(10)
				.thenExecute(() -> {
					var problems = scan(helper, bus, link);
					check(helper, bus.isHoldingBack(), "the bus delivered past its priority bound");
					check(helper, find(problems, ProblemKind.BUS_STUCK) == null,
							"bus reported stuck before the stuck time: " + problems);
				})
				.thenWaitUntil(() -> {
					Problem stuck = find(scan(helper, bus, link), ProblemKind.BUS_STUCK);
					check(helper, stuck != null && covers(stuck.box(), helper.absolutePos(BusNetwork.BUS)),
							"holding bus not reported stuck on its block");
				})
				.thenExecute(() -> bus.setBoundEnabled(false))
				.thenWaitUntil(() -> check(helper, !bus.isHoldingBack()
						&& find(scan(helper, bus, link), ProblemKind.BUS_STUCK) == null,
						"bus still reported stuck after it delivered"))
				.thenSucceed();
	}

	private static List<Problem> scan(GameTestHelper helper, IPart part, GridLink link) {
		return ProblemCollector.scan(helper.getLevel().getServer(), link, BusNetwork.grid(helper, part), SETTINGS)
				.problems();
	}

	/** What the HUD and the map get from the same scan. */
	private static List<Problem> notable(GameTestHelper helper, IPart part, GridLink link) {
		IGrid grid = BusNetwork.grid(helper, part);
		return ProblemCollector.notable(grid,
				ProblemCollector.scan(helper.getLevel().getServer(), link, grid, SETTINGS));
	}

	private static Problem find(List<Problem> problems, ProblemKind kind) {
		return problems.stream().filter(p -> p.box().kind() == kind).findFirst().orElse(null);
	}

	private static boolean covers(ProblemBox box, BlockPos pos) {
		return box.minX() <= pos.getX() && pos.getX() <= box.maxX() && box.minY() <= pos.getY()
				&& pos.getY() <= box.maxY() && box.minZ() <= pos.getZ() && pos.getZ() <= box.maxZ();
	}
}
