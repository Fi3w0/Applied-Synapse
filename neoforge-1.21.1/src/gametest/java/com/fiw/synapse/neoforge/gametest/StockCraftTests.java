package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.KEEPER;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.buildNetwork;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.grid;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.stored;

import java.util.List;

import com.fiw.synapse.core.RuleOptions;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.fiw.synapse.stock.StoredContents;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;

import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;

/** The built-in crafter: real time, nothing lost when cut short, and AE2 first when it can. */
final class StockCraftTests {
	private static final AEItemKey INGOT = AEItemKey.of(Items.IRON_INGOT);
	private static final AEItemKey BLOCK = AEItemKey.of(Items.IRON_BLOCK);

	/** With no Speed Card one craft takes 20 ticks, and its ingredients leave the network first. */
	static void takesTimeAndEnergy(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = slowKeeper(helper);
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> start(helper, keeper))
				.thenIdle(10)
				.thenExecute(() -> {
					check(helper, keeper.crafterBusy() && keeper.store().isEmpty(), "made too soon");
					check(helper, stored(helper, keeper, INGOT) == 81, "loose " + stored(helper, keeper, INGOT));
					int percent = keeper.craftingPercent();
					check(helper, keeper.craftingRow() == 0 && percent > 0 && percent < 100, "progress " + percent);
				})
				.thenWaitUntil(() -> check(helper, keeper.store().count(BLOCK) == 1, "not made"))
				.thenSucceed();
	}

	static void reloadMidCraft(GameTestHelper helper) {
		reload(helper, false);
	}

	static void unloadMidCraft(GameTestHelper helper) {
		reload(helper, true);
	}

	/** Saved and loaded half way, as after a restart or a chunk unload: it finishes, once. */
	private static void reload(GameTestHelper helper, boolean unload) {
		StockKeeperBlockEntity keeper = slowKeeper(helper);
		StockKeeperBlockEntity[] loaded = new StockKeeperBlockEntity[1];
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> start(helper, keeper))
				.thenIdle(10)
				.thenExecute(() -> {
					check(helper, keeper.crafterBusy(), "not crafting");
					var level = helper.getLevel();
					var registries = level.registryAccess();
					BlockPos pos = keeper.getBlockPos();
					var saved = keeper.saveWithFullMetadata(registries);
					if (unload) {
						keeper.onChunkUnloaded();
					}
					level.removeBlockEntity(pos);
					loaded[0] = (StockKeeperBlockEntity) BlockEntity.loadStatic(pos, level.getBlockState(pos), saved,
							registries);
					level.setBlockEntity(loaded[0]);
					check(helper, loaded[0].crafterBusy(), "the craft was forgotten");
				})
				.thenWaitUntil(() -> check(helper, loaded[0].node().isActive() && !loaded[0].crafterBusy()
						&& loaded[0].store().count(BLOCK) == 1, "not finished after loading"))
				.thenIdle(40)
				.thenExecute(() -> {
					long total = stored(helper, loaded[0], INGOT) + 9 * stored(helper, loaded[0], BLOCK);
					check(helper, total == 90, "lost or duplicated: " + total);
				})
				.thenSucceed();
	}

	/** Broken half way: the ingredients travel on the block, the cards drop. */
	static void breakMidCraft(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = buildNetwork(helper);
		keeper.getUpgrades().clear();
		keeper.getUpgrades().addItems(AEItems.SPEED_CARD.stack());
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> start(helper, keeper))
				.thenIdle(4)
				.thenExecute(() -> {
					check(helper, keeper.crafterBusy(), "not crafting");
					helper.getLevel().destroyBlock(helper.absolutePos(KEEPER), true);
				})
				.thenIdle(2)
				.thenExecute(() -> {
					List<ItemStack> drops = helper.getEntities(EntityType.ITEM, KEEPER, 4).stream()
							.map(entity -> entity.getItem())
							.toList();
					var blocks = drops.stream()
							.filter(stack -> stack.is(StockContent.block.get().asItem()))
							.toList();
					check(helper, blocks.size() == 1, "drops " + drops);
					StoredContents contents = blocks.getFirst().get(StockContent.storedContents.get());
					check(helper, contents != null
							&& contents.entries().equals(List.of(new StoredContents.Entry(INGOT, 9))),
							"contents " + contents);
					int cards = drops.stream()
							.filter(stack -> stack.is(AEItems.SPEED_CARD.asItem()))
							.mapToInt(ItemStack::getCount).sum();
					check(helper, cards == 1, "speed cards dropped: " + cards);
					check(helper, drops.stream().noneMatch(stack -> stack.is(Items.IRON_BLOCK)), "made a block");
				})
				.thenSucceed();
	}

	/** A pattern for the block and a free CPU: AE2 crafts it, the block's crafter stays idle. */
	static void handsCraftToAe2(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = buildNetwork(helper);
		BlockPos provider = KEEPER.south();
		helper.setBlock(provider, AEBlocks.PATTERN_PROVIDER.block());
		helper.setBlock(provider.east(), AEBlocks.MOLECULAR_ASSEMBLER.block());
		var level = helper.getLevel();
		ItemStack[] grid = new ItemStack[9];
		java.util.Arrays.setAll(grid, i -> new ItemStack(Items.IRON_INGOT));
		var recipe = level.getRecipeManager()
				.getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(3, 3, List.of(grid)), level).orElseThrow();
		PatternProviderBlockEntity.class.cast(helper.getBlockEntity(provider)).getLogic().getPatternInv()
				.addItems(PatternDetailsHelper.encodeCraftingPattern(recipe, grid,
						new ItemStack(Items.IRON_BLOCK), false, false));

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> start(helper, keeper))
				.thenWaitUntil(() -> {
					check(helper, !keeper.crafterBusy(), "used its own crafter");
					keeper.runRules();
					check(helper, stored(helper, keeper, BLOCK) == 1, "AE2 has not made the block");
				})
				.thenExecute(() -> {
					check(helper, keeper.store().isEmpty(), "the block is in the keeper");
					check(helper, stored(helper, keeper, INGOT) == 81, "loose " + stored(helper, keeper, INGOT));
				})
				.thenSucceed();
	}

	/** Craft if short with no CPU at all: the block runs the network's crafting pattern itself. */
	static void craftsPatternWithoutACpu(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = buildNetwork(helper);
		helper.setBlock(new BlockPos(3, 1, 1), Blocks.AIR);
		BlockPos provider = KEEPER.south();
		helper.setBlock(provider, AEBlocks.PATTERN_PROVIDER.block());
		StockRuleTests.addNuggetPattern(helper, provider);

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					insert(helper, keeper, AEItemKey.of(Items.IRON_NUGGET), 90);
					keeper.setRuleItem(0, INGOT);
					keeper.setRuleTarget(0, 3);
					keeper.setRuleOptions(0, RuleOptions.NONE.withCraft(true));
					keeper.runRules();
					check(helper, keeper.crafterBusy(), "did not start");
				})
				.thenWaitUntil(() -> check(helper, !keeper.crafterBusy() && stored(helper, keeper, INGOT) == 3,
						"ingots " + stored(helper, keeper, INGOT)))
				.thenIdle(20)
				.thenExecute(() -> check(helper,
						stored(helper, keeper, AEItemKey.of(Items.IRON_NUGGET)) == 63, "wrong nugget count"))
				.thenSucceed();
	}

	static StockKeeperBlockEntity slowKeeper(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = buildNetwork(helper);
		keeper.getUpgrades().clear();
		return keeper;
	}

	/** 90 ingots and keep 64 (plus 16 margin): exactly one block can be made. */
	static void start(GameTestHelper helper, StockKeeperBlockEntity keeper) {
		insert(helper, keeper, INGOT, 90);
		keeper.setRuleItem(0, INGOT);
		keeper.runRules();
	}

	private static void insert(GameTestHelper helper, StockKeeperBlockEntity keeper, AEItemKey key, long amount) {
		grid(helper, keeper).getStorageService().getInventory()
				.insert(key, amount, Actionable.MODULATE, IActionSource.ofMachine(keeper));
	}

	private StockCraftTests() {
	}
}
