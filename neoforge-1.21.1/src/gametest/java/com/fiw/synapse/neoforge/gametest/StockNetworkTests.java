package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.KEEPER;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.buildNetwork;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.grid;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.stored;

import java.util.concurrent.Future;

import com.fiw.synapse.core.RuleOptions;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.fiw.synapse.stock.StockKeeperMenu;
import com.fiw.synapse.stock.StockRulePayload;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.BlockEntity;

import appeng.api.config.Actionable;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;

/** Shared networks, a reload mid job, an item with no way back and a player with no access. */
final class StockNetworkTests {
	private static final AEItemKey INGOT = AEItemKey.of(Items.IRON_INGOT);
	private static final AEItemKey BLOCK = AEItemKey.of(Items.IRON_BLOCK);

	/** Both have the same rule: nothing is made or lost, and they do not fight afterwards. */
	static void twoKeepersShareOneNetwork(GameTestHelper helper) {
		StockKeeperBlockEntity first = buildNetwork(helper);
		BlockPos beside = KEEPER.south();
		helper.setBlock(beside, StockContent.block.get());
		StockKeeperBlockEntity second = StockKeeperBlockEntity.class.cast(helper.getBlockEntity(beside));
		long[] blocks = new long[1];

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					check(helper, grid(helper, first) == grid(helper, second), "two separate networks");
					insert(helper, first, INGOT, 300);
					first.setRuleItem(0, INGOT);
					second.setRuleItem(0, INGOT);
					first.runRules();
					second.runRules();
				})
				.thenWaitUntil(() -> check(helper, !first.crafterBusy() && !second.crafterBusy()
						&& stored(helper, first, INGOT) < 64 + 16 + 9, "still compressing"))
				.thenExecute(() -> {
					blocks[0] = stored(helper, first, BLOCK);
					long loose = stored(helper, first, INGOT);
					check(helper, loose + 9 * blocks[0] == 300, "loose " + loose + ", blocks " + blocks[0]);
					check(helper, loose >= 64 && loose < 64 + 16 + 9, "loose " + loose);
					check(helper, first.store().count(BLOCK) + second.store().count(BLOCK) == blocks[0],
							"the keepers hold " + first.store().count(BLOCK) + " and " + second.store().count(BLOCK));
					first.runRules();
					second.runRules();
				})
				.thenIdle(5)
				.thenExecute(() -> check(helper, stored(helper, first, BLOCK) == blocks[0],
						"a second pass changed the stock"))
				.thenSucceed();
	}

	/**
	 * The keeper is saved and loaded again (as on a chunk reload) while a crafting CPU is in
	 * the middle of a job that unpacks its blocks. The job still finishes and nothing is lost.
	 */
	static void reloadDuringAJob(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = buildNetwork(helper);
		IActionSource source = IActionSource.ofMachine(keeper);
		Future<?>[] planning = new Future<?>[1];
		StockKeeperBlockEntity[] loaded = new StockKeeperBlockEntity[1];

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					insert(helper, keeper, INGOT, 300);
					keeper.setRuleItem(0, INGOT);
					keeper.runRules();
				})
				.thenWaitUntil(() -> check(helper, !keeper.crafterBusy() && stored(helper, keeper, BLOCK) == 24,
						"still compressing"))
				.thenExecute(() -> {
					keeper.setRuleTarget(0, 1_000_000);
					planning[0] = grid(helper, keeper).getCraftingService().beginCraftingCalculation(
							helper.getLevel(), () -> source, INGOT, 100, CalculationStrategy.REPORT_MISSING_ITEMS);
				})
				.thenWaitUntil(() -> check(helper, planning[0].isDone(), "still planning"))
				.thenExecute(() -> {
					var service = grid(helper, keeper).getCraftingService();
					var result = service.submitJob((ICraftingPlan) planning[0].resultNow(), null, null, false,
							source);
					check(helper, result.successful(), "job refused: " + result.errorCode());
				})
				.thenWaitUntil(() -> check(helper, stored(helper, keeper, BLOCK) < 24, "nothing unpacked yet"))
				.thenExecute(() -> {
					check(helper, busy(helper, keeper), "the job was already over");
					loaded[0] = reload(helper, keeper);
				})
				.thenWaitUntil(() -> {
					check(helper, loaded[0].node().isActive(), "the loaded keeper is not on the network");
					check(helper, !busy(helper, loaded[0]), "the job has not finished");
					long loose = stored(helper, loaded[0], INGOT);
					long blocks = stored(helper, loaded[0], BLOCK);
					check(helper, loose + 9 * blocks == 300 && blocks == 12, "loose " + loose + ", blocks " + blocks);
				})
				.thenSucceed();
	}

	/** Four quartz make a block, but the block gives nothing back: it is left alone. */
	static void oneWayRecipesStayLoose(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = buildNetwork(helper);
		AEItemKey quartz = AEItemKey.of(Items.QUARTZ);

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					insert(helper, keeper, quartz, 500);
					keeper.setRuleItem(0, quartz);
					keeper.setRuleOptions(0, RuleOptions.NONE.withRefill(true));
					keeper.runRules();
				})
				.thenIdle(5)
				.thenExecute(() -> {
					check(helper, keeper.form(0) == null, "a compressed form was found: " + keeper.form(0));
					check(helper, keeper.getAvailablePatterns().isEmpty(), "a pattern was published");
					check(helper, keeper.store().isEmpty(), "something was stored");
					check(helper, stored(helper, keeper, quartz) == 500, "quartz " + stored(helper, keeper, quartz));
				})
				.thenSucceed();
	}

	/** Out of reach, or naming another menu, a player changes nothing. */
	static void noAccessNoChanges(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = buildNetwork(helper);
		keeper.setRuleItem(0, INGOT);
		int target = keeper.rules().target(0);
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		var menu = (StockKeeperMenu) keeper.createMenu(1, player.getInventory(), player);
		player.containerMenu = menu;
		BlockPos near = helper.absolutePos(KEEPER.above());
		BlockPos far = near.offset(40, 0, 0);

		player.setPos(far.getX(), far.getY(), far.getZ());
		check(helper, !menu.stillValid(player), "the menu is valid from 40 blocks away");
		new StockRulePayload(1, 0, StockRulePayload.Field.TARGET, 7, INGOT).apply(player);
		check(helper, keeper.rules().target(0) == target, "changed from too far away");

		player.setPos(near.getX(), near.getY(), near.getZ());
		check(helper, menu.stillValid(player), "the menu is not valid from next to the block");
		new StockRulePayload(2, 0, StockRulePayload.Field.TARGET, 7, INGOT).apply(player);
		new StockRulePayload(1, 99, StockRulePayload.Field.TARGET, 7, INGOT).apply(player);
		check(helper, keeper.rules().target(0) == target, "a bad packet changed the rule");
		new StockRulePayload(1, 0, StockRulePayload.Field.TARGET, 7, INGOT).apply(player);
		check(helper, keeper.rules().target(0) == 7, "a good packet was refused");
		helper.succeed();
	}

	/** Swaps the block entity for one loaded from its own saved data. */
	private static StockKeeperBlockEntity reload(GameTestHelper helper, StockKeeperBlockEntity keeper) {
		var level = helper.getLevel();
		var registries = level.registryAccess();
		BlockPos pos = keeper.getBlockPos();
		var saved = keeper.saveWithFullMetadata(registries);
		level.removeBlockEntity(pos);
		var loaded = (StockKeeperBlockEntity) BlockEntity.loadStatic(pos, level.getBlockState(pos), saved, registries);
		level.setBlockEntity(loaded);
		return loaded;
	}

	private static boolean busy(GameTestHelper helper, StockKeeperBlockEntity keeper) {
		return grid(helper, keeper).getCraftingService().getCpus().stream().anyMatch(ICraftingCPU::isBusy);
	}

	private static void insert(GameTestHelper helper, StockKeeperBlockEntity keeper, AEItemKey key, long amount) {
		long inserted = grid(helper, keeper).getStorageService().getInventory()
				.insert(key, amount, Actionable.MODULATE, IActionSource.ofMachine(keeper));
		check(helper, inserted == amount, "inserted " + inserted);
	}

	private StockNetworkTests() {
	}
}
