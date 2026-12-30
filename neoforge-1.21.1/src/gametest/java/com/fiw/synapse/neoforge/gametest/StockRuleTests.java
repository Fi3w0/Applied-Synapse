package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.KEEPER;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.buildNetwork;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.grid;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.stored;

import java.util.List;

import com.fiw.synapse.core.RuleOptions;
import com.fiw.synapse.stock.StockKeeperBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.core.definitions.AEBlocks;

/** The per-rule settings: maximum, refill and craft if short. */
final class StockRuleTests {
	private static final AEItemKey INGOT = AEItemKey.of(Items.IRON_INGOT);
	private static final AEItemKey BLOCK = AEItemKey.of(Items.IRON_BLOCK);

	/** 1000 ingots, keep 64, maximum 500: the extra goes into the chest, then is deleted. */
	static void maximumExportsThenVoids(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = buildNetwork(helper);
		BlockPos chest = KEEPER.above();
		helper.setBlock(chest, Blocks.CHEST);

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					insert(helper, keeper, INGOT, 1000);
					keeper.setRuleItem(0, INGOT);
					keeper.setRuleOptions(0, RuleOptions.NONE.withMax(500));
					keeper.runRules();
				})
				.thenWaitUntil(() -> check(helper,
						!keeper.crafterBusy() && stored(helper, keeper, INGOT) < 89, "still compressing"))
				.thenExecute(() -> {
					int exported = ChestBlockEntity.class.cast(helper.getBlockEntity(chest)).countItem(Items.IRON_INGOT);
					check(helper, exported == 500, "exported " + exported);
					long total = stored(helper, keeper, INGOT) + 9 * stored(helper, keeper, BLOCK);
					check(helper, total == 500, "left " + total);
					keeper.setRuleOptions(0, RuleOptions.NONE.withMax(100).withVoidExtra(true));
					keeper.runRules();
				})
				.thenWaitUntil(() -> check(helper, !keeper.crafterBusy(), "still crafting"))
				.thenExecute(() -> {
					long total = stored(helper, keeper, INGOT) + 9 * stored(helper, keeper, BLOCK);
					check(helper, total >= 100 && total < 109, "left after voiding " + total);
					keeper.setRuleItem(0, AEItemKey.of(Items.GOLD_INGOT));
					check(helper, keeper.rules().options(0).equals(RuleOptions.NONE),
							"settings carried over to another item");
				})
				.thenSucceed();
	}

	/** Loose is empty and 20 blocks are stored: with refill on, the target comes back. */
	static void refillTopsUp(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = buildNetwork(helper);

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					insert(helper, keeper, BLOCK, 20);
					keeper.setRuleItem(0, INGOT);
					keeper.runRules();
					check(helper, keeper.store().isEmpty(), "unpacked or stored without refill");
				})
				.thenIdle(2)
				.thenExecute(() -> {
					check(helper, stored(helper, keeper, INGOT) == 0, "unpacked without refill");
					keeper.setRuleOptions(0, RuleOptions.NONE.withRefill(true));
					keeper.runRules();
				})
				.thenWaitUntil(() -> check(helper,
						!keeper.crafterBusy() && stored(helper, keeper, INGOT) == 72,
						"loose " + stored(helper, keeper, INGOT)))
				.thenExecute(() -> {
					check(helper, stored(helper, keeper, INGOT) == 72, "loose " + stored(helper, keeper, INGOT));
					check(helper, stored(helper, keeper, BLOCK) == 12, "blocks " + stored(helper, keeper, BLOCK));
				})
				.thenSucceed();
	}

	/** No ingots and no blocks, but nuggets and a pattern: the keeper orders the ingots. */
	static void craftsWhatIsShort(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = buildNetwork(helper);
		BlockPos provider = KEEPER.south();
		helper.setBlock(provider, AEBlocks.PATTERN_PROVIDER.block());
		helper.setBlock(provider.east(), AEBlocks.MOLECULAR_ASSEMBLER.block());
		addNuggetPattern(helper, provider);

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					insert(helper, keeper, AEItemKey.of(Items.IRON_NUGGET), 900);
					keeper.setRuleItem(0, INGOT);
					keeper.setRuleTarget(0, 20);
					keeper.setRuleOptions(0, RuleOptions.NONE.withCraft(true));
				})
				.thenWaitUntil(() -> {
					keeper.runRules();
					long made = stored(helper, keeper, INGOT);
					check(helper, made == 20, "ingots " + made);
				})
				.thenIdle(100)
				.thenExecute(() -> check(helper, stored(helper, keeper, INGOT) == 20,
						"crafted again: " + stored(helper, keeper, INGOT)))
				.thenSucceed();
	}

	private static void insert(GameTestHelper helper, StockKeeperBlockEntity keeper, AEItemKey key, long amount) {
		long inserted = grid(helper, keeper).getStorageService().getInventory()
				.insert(key, amount, Actionable.MODULATE, IActionSource.ofMachine(keeper));
		check(helper, inserted == amount, "inserted " + inserted);
	}

	static void addNuggetPattern(GameTestHelper helper, BlockPos provider) {
		var level = helper.getLevel();
		ItemStack[] grid = new ItemStack[9];
		java.util.Arrays.setAll(grid, i -> new ItemStack(Items.IRON_NUGGET));
		var recipe = level.getRecipeManager()
				.getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(3, 3, List.of(grid)), level).orElseThrow();
		PatternProviderBlockEntity.class.cast(helper.getBlockEntity(provider)).getLogic().getPatternInv()
				.addItems(PatternDetailsHelper.encodeCraftingPattern(recipe, grid,
						new ItemStack(Items.IRON_INGOT), false, false));
	}

	private StockRuleTests() {
	}
}
