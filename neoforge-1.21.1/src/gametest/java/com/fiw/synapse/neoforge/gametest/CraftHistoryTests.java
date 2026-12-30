package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.CABLE;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.STATION;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.grid;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.player;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.station;

import java.util.List;
import java.util.concurrent.Future;

import com.fiw.synapse.core.security.LogEntry;
import com.fiw.synapse.security.SecurityStationBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEParts;
import appeng.parts.reporting.ItemTerminalPart;

/**
 * Crafting requests on a guarded network. A processing pattern sends cobblestone into a chest
 * that never gives stone back, so the job runs until it is cancelled.
 */
final class CraftHistoryTests {
	private static final AEItemKey COBBLE = AEItemKey.of(Items.COBBLESTONE);
	private static final AEItemKey STONE = AEItemKey.of(Items.STONE);

	private CraftHistoryTests() {
	}

	/** A player's request is logged when it starts and marked cancelled when it is cancelled. */
	static void playerCraftIsLogged(GameTestHelper helper) {
		playerCraftIsLogged(helper, AEBlocks.CRAFTING_STORAGE_64K.block());
	}

	/** The same for another mod's crafting CPU, one that is whole as a single block. */
	static void playerCraftIsLogged(GameTestHelper helper, Block cpuBlock) {
		ServerPlayer owner = player(helper, "Owner");
		ItemTerminalPart terminal = build(helper);
		helper.setBlock(CABLE.above(), cpuBlock);
		SecurityStationBlockEntity station = station(helper, STATION, owner);
		submit(helper, terminal, IActionSource.ofPlayer(owner, terminal))
				.thenWaitUntil(() -> check(helper, !station.log().lines().isEmpty(), "nothing logged"))
				.thenExecute(() -> {
					var line = station.log().lines().getFirst();
					check(helper, line.action() == LogEntry.Action.CRAFT && line.state() == LogEntry.CraftState.REQUESTED
							&& line.key().equals(STONE) && line.amount() == 1
							&& line.player().equals(owner.getUUID()), "logged " + line);
					grid(helper, terminal).getCraftingService().getCpus().forEach(cpu -> cpu.cancelJob());
				})
				.thenWaitUntil(() -> check(helper,
						station.log().lines().getFirst().state() == LogEntry.CraftState.CANCELLED,
						"state " + station.log().lines().getFirst().state()))
				.thenExecute(() -> check(helper, station.log().lines().size() == 1, "lines " + station.log().lines()))
				.thenSucceed();
	}

	/** The same job asked for by a machine is not part of the history. */
	static void machineCraftIsNotLogged(GameTestHelper helper) {
		ServerPlayer owner = player(helper, "Owner");
		ItemTerminalPart terminal = build(helper);
		SecurityStationBlockEntity station = station(helper, STATION, owner);
		submit(helper, terminal, IActionSource.ofMachine(terminal))
				.thenIdle(20)
				.thenExecute(() -> {
					check(helper, station.log().lines().isEmpty(), "logged " + station.log().lines());
					check(helper, grid(helper, terminal).getCraftingService().getCpus().stream()
							.anyMatch(cpu -> cpu.getJobStatus() != null), "the job did not run");
					grid(helper, terminal).getCraftingService().getCpus().forEach(cpu -> cpu.cancelJob());
				})
				.thenSucceed();
	}

	static ItemTerminalPart build(GameTestHelper helper) {
		ItemTerminalPart terminal = SecurityNetwork.build(helper, AEParts.TERMINAL.get());
		helper.setBlock(CABLE.above(), AEBlocks.CRAFTING_STORAGE_64K.block());
		BlockPos provider = CABLE.south();
		helper.setBlock(provider, AEBlocks.PATTERN_PROVIDER.block());
		helper.setBlock(provider.south(), Blocks.CHEST);
		PatternProviderBlockEntity.class.cast(helper.getBlockEntity(provider)).getLogic().getPatternInv()
				.addItems(PatternDetailsHelper.encodeProcessingPattern(List.of(new GenericStack(COBBLE, 1)),
						List.of(new GenericStack(STONE, 1))));
		return terminal;
	}

	static GameTestSequence submit(GameTestHelper helper,
			ItemTerminalPart terminal, IActionSource source) {
		Future<?>[] planning = new Future<?>[1];
		return helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					SecurityNetwork.insert(helper, terminal, COBBLE, 10);
					planning[0] = grid(helper, terminal).getCraftingService().beginCraftingCalculation(
							helper.getLevel(), () -> source, STONE, 1, CalculationStrategy.REPORT_MISSING_ITEMS);
				})
				.thenWaitUntil(() -> check(helper, planning[0].isDone(), "still planning"))
				.thenExecute(() -> {
					ICraftingPlan plan = (ICraftingPlan) planning[0].resultNow();
					check(helper, !plan.simulation(), "plan is missing items: " + plan.missingItems());
					var result = grid(helper, terminal).getCraftingService().submitJob(plan, null, null, false, source);
					check(helper, result.successful(), "job refused: " + result.errorCode());
				});
	}
}
