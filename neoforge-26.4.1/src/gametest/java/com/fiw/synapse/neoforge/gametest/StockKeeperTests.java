package com.fiw.synapse.neoforge.gametest;

import java.util.concurrent.Future;

import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.fiw.synapse.stock.StockKeeperMenu;
import com.fiw.synapse.stock.StockRulePayload;
import com.fiw.synapse.stock.StockStatus;
import com.fiw.synapse.stock.StoredContents;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.BlockEntity;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;

/** The ME Stock Keeper on a real network: compression, autocrafting, menu and breaking. */
final class StockKeeperTests {
	static final BlockPos KEEPER = new BlockPos(2, 1, 1);
	static final int BOOT_TICKS = 60;

	/** 300 ingots, keep 64 (plus 16 margin): 24 blocks. Then a job for 100 ingots unpacks 12. */
	static void compressesAndAutocraftsBack(GameTestHelper helper) {
		AEItemKey ingot = AEItemKey.of(Items.IRON_INGOT);
		AEItemKey block = AEItemKey.of(Items.IRON_BLOCK);
		StockKeeperBlockEntity keeper = buildNetwork(helper);
		IActionSource source = IActionSource.ofMachine(keeper);
		Future<?>[] planning = new Future<?>[1];

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					IGrid grid = grid(helper, keeper);
					long inserted = grid.getStorageService().getInventory()
							.insert(ingot, 300, Actionable.MODULATE, source);
					check(helper, inserted == 300, "inserted " + inserted);
					keeper.setRuleItem(0, ingot);
					keeper.runRules();
				})
				.thenWaitUntil(() -> check(helper, !keeper.crafterBusy() && stored(helper, keeper, block) == 24,
						"still compressing: " + stored(helper, keeper, block)))
				.thenExecute(() -> {
					check(helper, stored(helper, keeper, ingot) == 84, "loose " + stored(helper, keeper, ingot));
					check(helper, stored(helper, keeper, block) == 24, "blocks " + stored(helper, keeper, block));
					check(helper, keeper.getAvailablePatterns().size() == 1, "no pattern published");
					// Stop further compression so the job's result stays visible.
					keeper.setRuleTarget(0, 1_000_000);
					planning[0] = grid(helper, keeper).getCraftingService().beginCraftingCalculation(
							helper.getLevel(), () -> source, ingot, 100, CalculationStrategy.REPORT_MISSING_ITEMS);
				})
				.thenWaitUntil(() -> check(helper, planning[0].isDone(), "still planning"))
				.thenExecute(() -> {
					ICraftingPlan plan = (ICraftingPlan) planning[0].resultNow();
					check(helper, !plan.simulation(), "plan is missing items: " + plan.missingItems());
					var result = grid(helper, keeper).getCraftingService().submitJob(plan, null, null, false, source);
					check(helper, result.successful(), "job refused: " + result.errorCode());
				})
				.thenWaitUntil(() -> {
					long loose = stored(helper, keeper, ingot);
					long blocks = stored(helper, keeper, block);
					check(helper, loose == 192 && blocks == 12, "loose " + loose + ", blocks " + blocks);
				})
				.thenSucceed();
	}

	/** A click with an item sets a rule without taking it; breaking keeps the contents. */
	static void menuRulesAndKeptContents(GameTestHelper helper) {
		AEItemKey ingot = AEItemKey.of(Items.IRON_INGOT);
		StockKeeperBlockEntity keeper = buildNetwork(helper);

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					Player player = helper.makeMockPlayer(GameType.SURVIVAL);
					BlockPos near = keeper.getBlockPos().above();
					player.setPos(near.getX() + 0.5, near.getY(), near.getZ() + 0.5);
					var menu = (StockKeeperMenu) keeper.createMenu(1, player.getInventory(), player);
					menu.setCarried(new ItemStack(Items.IRON_INGOT, 5));
					menu.clicked(0, 0, ContainerInput.PICKUP, player);
					menu.clicked(1, 0, ContainerInput.PICKUP, player);
					check(helper, menu.getCarried().getCount() == 5, "the carried stack was used up");
					check(helper, ingot.equals(keeper.rules().item(0)), "no rule in row 0");
					check(helper, keeper.rules().item(1) == null, "the same item got a second rule");
					check(helper, menu.getSlot(9).getItem().is(Items.IRON_BLOCK), "no compressed form shown");
					menu.apply(0, StockRulePayload.Field.TARGET, 100_000);
					check(helper, menu.target(0) == 100_000, "target " + menu.target(0));
					check(helper, menu.status() == StockStatus.ONLINE, "status " + menu.status());
					keeper.setRuleTarget(0, 0);
					grid(helper, keeper).getStorageService().getInventory()
							.insert(ingot, 200, Actionable.MODULATE, IActionSource.ofMachine(keeper));
					keeper.runRules();
					check(helper, keeper.store().isEmpty(), "compressed on the spot");
				})
				.thenWaitUntil(() -> check(helper,
						!keeper.crafterBusy() && keeper.store().count(AEItemKey.of(Items.IRON_BLOCK)) == 20,
						"stored " + keeper.store().entries()))
				.thenExecute(() -> {
					Player player = helper.makeMockPlayer(GameType.SURVIVAL);
					var after = (StockKeeperMenu) keeper.createMenu(2, player.getInventory(), player);
					after.broadcastChanges();
					check(helper, keeper.store().count(AEItemKey.of(Items.IRON_BLOCK)) == 20, "nothing stored");
					checkSavedAndLoaded(helper, keeper);
					helper.getLevel().destroyBlock(helper.absolutePos(KEEPER), true);
				})
				.thenIdle(2)
				.thenExecute(() -> {
					var drops = helper.getEntities(EntityTypes.ITEM, KEEPER, 3).stream()
							.map(entity -> entity.getItem())
							.filter(stack -> stack.is(StockContent.block.get().asItem()))
							.toList();
					check(helper, drops.size() == 1, "drops: " + drops);
					StoredContents contents = drops.getFirst().get(StockContent.storedContents.get());
					check(helper, contents != null && contents.entries()
							.equals(java.util.List.of(new StoredContents.Entry(AEItemKey.of(Items.IRON_BLOCK), 20))),
							"contents: " + contents);
				})
				.thenSucceed();
	}

	/** What a world save writes comes back on load: rules and contents. */
	private static void checkSavedAndLoaded(GameTestHelper helper, StockKeeperBlockEntity keeper) {
		var registries = helper.getLevel().registryAccess();
		var loaded = (StockKeeperBlockEntity) BlockEntity.loadStatic(keeper.getBlockPos(), keeper.getBlockState(),
				keeper.saveWithFullMetadata(registries), registries);
		check(helper, loaded != null, "the block entity did not load");
		check(helper, keeper.rules().item(0).equals(loaded.rules().item(0))
				&& keeper.rules().target(0) == loaded.rules().target(0), "the rule was lost");
		check(helper, keeper.store().entries().equals(loaded.store().entries()),
				"stored " + loaded.store().entries());
	}

	/** Drive with one cell, creative power, one crafting CPU and the Stock Keeper in a row. */
	static StockKeeperBlockEntity buildNetwork(GameTestHelper helper) {
		helper.setBlock(new BlockPos(0, 1, 1), AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.setBlock(new BlockPos(1, 1, 1), AEBlocks.DRIVE.block());
		helper.setBlock(KEEPER, StockContent.block.get());
		helper.setBlock(new BlockPos(3, 1, 1), AEBlocks.CRAFTING_STORAGE_64K.block());
		helper.getBlockEntity(new BlockPos(1, 1, 1), DriveBlockEntity.class)
				.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		StockKeeperBlockEntity keeper = helper.getBlockEntity(KEEPER, StockKeeperBlockEntity.class);
		// Four Speed Cards: 4 ticks per craft, so the tests stay short.
		keeper.getUpgrades().addItems(AEItems.SPEED_CARD.stack(4));
		return keeper;
	}

	static IGrid grid(GameTestHelper helper, StockKeeperBlockEntity keeper) {
		IGrid grid = keeper.node().getGrid();
		check(helper, grid != null && keeper.node().isActive(), "the node is not active");
		return grid;
	}

	static long stored(GameTestHelper helper, StockKeeperBlockEntity keeper, AEItemKey key) {
		return grid(helper, keeper).getStorageService().getInventory().getAvailableStacks().get(key);
	}

	static void check(GameTestHelper helper, boolean condition, String message) {
		helper.assertTrue(condition, Component.literal(message));
	}

	private StockKeeperTests() {
	}
}
