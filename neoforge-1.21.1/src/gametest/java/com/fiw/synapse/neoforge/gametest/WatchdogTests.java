package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.CABLE;
import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;
import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.dust;
import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.grid;
import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.insert;

import java.util.List;
import java.util.concurrent.Future;

import com.fiw.synapse.crafting.CraftingWatchdogMenu;
import com.fiw.synapse.crafting.CraftingWatchdogPart;
import com.fiw.synapse.crafting.WatchdogContent;
import com.fiw.synapse.ring.AimPayload;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.IPartItem;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.core.definitions.AEBlocks;

/**
 * The Crafting Watchdog on a real network. A processing pattern sends cobblestone into a
 * chest that never gives stone back, so the job waits for stone forever.
 */
final class WatchdogTests {
	private static final AEItemKey COBBLE = AEItemKey.of(Items.COBBLESTONE);
	private static final AEItemKey STONE = AEItemKey.of(Items.STONE);

	/** Silent before the set time, then 15 and names stone; silent again once cancelled. */
	static void firesOnAStuckJob(GameTestHelper helper) {
		CraftingWatchdogPart watchdog = build(helper);
		long[] submitted = new long[1];

		startJob(helper, watchdog, () -> {
			watchdog.setSeconds(3);
			submitted[0] = helper.getTick();
		})
				.thenIdle(30)
				.thenExecute(() -> {
					check(helper, !watchdog.isStuck() && dust(helper) == 0, "fired before 3 s");
					check(helper, watchdog.report().running() == 1, "jobs " + watchdog.report().running());
					RingAimTests.expect(helper, CABLE.east(), null, AimPayload.Kind.CRAFTING);
				})
				.thenWaitUntil(() -> check(helper, dust(helper) == 15, "dust " + dust(helper)))
				.thenExecute(() -> {
					long waited = helper.getTick() - submitted[0];
					check(helper, waited >= 60, "fired after only " + waited + " ticks");
					var report = watchdog.report();
					check(helper, report.stuck() && STONE.equals(report.waitingFor()),
							"waiting for " + report.waitingFor());
					check(helper, report.job() != null && STONE.equals(report.job().what()), "job " + report.job());
					var player = helper.makeMockPlayer(GameType.SURVIVAL);
					var pos = watchdog.getBlockEntity().getBlockPos();
					player.setPos(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
					var menu = new CraftingWatchdogMenu(WatchdogContent.menu.get(), 1, player.getInventory(),
							watchdog);
					menu.broadcastChanges();
					check(helper, menu.stuck && menu.waitingFor != null && STONE.equals(menu.waitingFor.what()),
							"menu shows " + menu.waitingFor);
					menu.setSeconds(120);
					check(helper, watchdog.seconds() == 120, "menu did not set seconds");
					grid(helper, watchdog).getCraftingService().getCpus().forEach(cpu -> cpu.cancelJob());
				})
				.thenWaitUntil(() -> check(helper, dust(helper) == 0 && !watchdog.isStuck(), "still on"))
				.thenSucceed();
	}

	/** The same stuck job, but the filter watches glass: the watchdog never fires. */
	static void filterIgnoresOtherJobs(GameTestHelper helper) {
		CraftingWatchdogPart watchdog = build(helper);

		startJob(helper, watchdog, () -> {
			watchdog.setSeconds(1);
			watchdog.getConfig().addFilter(Items.GLASS);
		})
				.thenIdle(100)
				.thenExecute(() -> {
					check(helper, !watchdog.isStuck() && dust(helper) == 0, "fired for a filtered job");
					check(helper, watchdog.report().running() == 0, "watched " + watchdog.report().running());
					check(helper, !grid(helper, watchdog).getCraftingService().getCpus().stream()
							.allMatch(cpu -> cpu.getJobStatus() == null), "the job did not run");
				})
				.thenSucceed();
	}

	@SuppressWarnings("unchecked")
	static CraftingWatchdogPart build(GameTestHelper helper) {
		CraftingWatchdogPart watchdog = AutomationNetwork.build(helper,
				(IPartItem<CraftingWatchdogPart>) WatchdogContent.item.get());
		helper.setBlock(CABLE.east(), AEBlocks.CRAFTING_STORAGE_64K.block());
		BlockPos provider = CABLE.south();
		helper.setBlock(provider, AEBlocks.PATTERN_PROVIDER.block());
		helper.setBlock(provider.above(), Blocks.CHEST);
		PatternProviderBlockEntity.class.cast(helper.getBlockEntity(provider)).getLogic().getPatternInv()
				.addItems(PatternDetailsHelper.encodeProcessingPattern(List.of(new GenericStack(COBBLE, 1)),
						List.of(new GenericStack(STONE, 1))));
		return watchdog;
	}

	/** Boots, sets up the watchdog, then plans and submits a job for one stone. */
	static GameTestSequence startJob(GameTestHelper helper,
			CraftingWatchdogPart watchdog, Runnable setup) {
		IActionSource source = IActionSource.ofMachine(watchdog);
		Future<?>[] planning = new Future<?>[1];
		return helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					insert(helper, watchdog, COBBLE, 10);
					planning[0] = grid(helper, watchdog).getCraftingService().beginCraftingCalculation(
							helper.getLevel(), () -> source, STONE, 1, CalculationStrategy.REPORT_MISSING_ITEMS);
				})
				.thenWaitUntil(() -> check(helper, planning[0].isDone(), "still planning"))
				.thenExecute(() -> {
					ICraftingPlan plan = (ICraftingPlan) planning[0].resultNow();
					check(helper, !plan.simulation(), "plan is missing items: " + plan.missingItems());
					var result = grid(helper, watchdog).getCraftingService().submitJob(plan, null, null, false,
							source);
					check(helper, result.successful(), "job refused: " + result.errorCode());
					setup.run();
				});
	}

	private WatchdogTests() {
	}
}
