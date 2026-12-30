package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.KEEPER;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.buildNetwork;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.grid;

import java.util.List;

import com.fiw.synapse.core.RuleOptions;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.fiw.synapse.stock.StockKeeperMenu;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluids;

import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;

/** Fluid support in the ME Stock Keeper: bucket picking, saving, hard cap export/void, craft if short. */
final class StockFluidTests {
	private static final AEFluidKey WATER = AEFluidKey.of(Fluids.WATER);

	/** Right-click with bucket picks fluid; left-click picks bucket item; duplicate refused; save/load keeps fluid. */
	static void fluidMenuAndSave(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = buildFluidKeeper(helper);
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					Player player = helper.makeMockPlayer(GameType.SURVIVAL);
					BlockPos near = keeper.getBlockPos().above();
					player.setPos(near.getX() + 0.5, near.getY(), near.getZ() + 0.5);
					var menu = (StockKeeperMenu) keeper.createMenu(1, player.getInventory(), player);
					menu.setCarried(new ItemStack(Items.WATER_BUCKET));
					// Right-click (button 1) picks the contained fluid.
					menu.clicked(0, 1, ContainerInput.PICKUP, player);
					// Negative: duplicate fluid rule in row 1 is refused.
					menu.clicked(1, 1, ContainerInput.PICKUP, player);
					// Left-click (button 0) in row 1 picks the bucket item itself.
					menu.clicked(1, 0, ContainerInput.PICKUP, player);
					check(helper, menu.getCarried().is(Items.WATER_BUCKET), "carried bucket consumed");
					check(helper, WATER.equals(keeper.rules().key(0)), "row 0 not water: " + keeper.rules().key(0));
					check(helper, AEItemKey.of(Items.WATER_BUCKET).equals(keeper.rules().key(1)),
							"row 1 not water bucket");
					check(helper, keeper.form(0) == null, "fluid should have no compressed form");
					check(helper, WATER.equals(StockKeeperMenu.keyOf(menu.getSlot(0).getItem())),
							"ghost slot did not wrap water");
					keeper.setRuleTarget(0, 12);
					keeper.setRuleOptions(0, RuleOptions.NONE.withMax(30).withVoidExtra(true));

					var registries = helper.getLevel().registryAccess();
					var loaded = (StockKeeperBlockEntity) BlockEntity.loadStatic(keeper.getBlockPos(),
							keeper.getBlockState(), keeper.saveWithFullMetadata(registries), registries);
					check(helper, loaded != null && WATER.equals(loaded.rules().key(0)), "fluid rule lost on load");
					check(helper, loaded.rules().target(0) == 12 && loaded.rules().options(0).max() == 30
							&& loaded.rules().options(0).voidExtra(), "fluid rule settings lost on load");
				})
				.thenSucceed();
	}

	/** 40B water, target 10B (+16B margin = 26B floor), max 28B: exports 12B to tank, then voids down to 26B floor. */
	static void fluidMaximumExportsThenVoids(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = buildFluidKeeper(helper);
		BlockPos tankPos = KEEPER.above();
		helper.setBlock(tankPos, AEBlocks.SKY_STONE_TANK.block());

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					insert(helper, keeper, WATER, 40_000);
					keeper.setRuleKey(0, WATER);
					keeper.setRuleTarget(0, 10);
					keeper.setRuleOptions(0, RuleOptions.NONE.withMax(28));
					keeper.runRules();
				})
				.thenIdle(2)
				.thenExecute(() -> {
					int exported = FluidBusTests.tankAmount(helper, tankPos, Fluids.WATER);
					check(helper, exported == 12_000, "exported " + exported + " mB, expected 12000");
					long left = stored(helper, keeper, WATER);
					check(helper, left == 28_000, "network left " + left + " mB, expected 28000");
					// Negative / floor check: max 5B is below target (10B) + margin (16B) = 26B floor,
					// so voiding must stop at 26B and never drop below the floor.
					keeper.setRuleOptions(0, RuleOptions.NONE.withMax(5).withVoidExtra(true));
					keeper.runRules();
				})
				.thenIdle(2)
				.thenExecute(() -> {
					long afterVoid = stored(helper, keeper, WATER);
					check(helper, afterVoid == 26_000, "floor violated after void: " + afterVoid);
				})
				.thenSucceed();
	}

	/** Partial tank fill (5B room for 12B excess) must return the 7B remainder with zero fluid lost. */
	static void fluidPartialFillNeverLosesFluid(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = buildFluidKeeper(helper);
		BlockPos tankPos = KEEPER.above();
		helper.setBlock(tankPos, AEBlocks.SKY_STONE_TANK.block());

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					// Pre-fill 16B tank to 11.5B -> only 4.5B (4500 mB) room left for 12B excess.
					FluidBusTests.fillTank(helper, tankPos, Fluids.WATER, 11_500);
					insert(helper, keeper, WATER, 40_000);
					keeper.setRuleKey(0, WATER);
					keeper.setRuleTarget(0, 10);
					keeper.setRuleOptions(0, RuleOptions.NONE.withMax(28));
					keeper.runRules();
				})
				.thenIdle(2)
				.thenExecute(() -> {
					int tank = FluidBusTests.tankAmount(helper, tankPos, Fluids.WATER);
					long net = stored(helper, keeper, WATER);
					check(helper, tank == 16_000, "tank after partial fill " + tank + " mB, expected 16000");
					check(helper, net == 35_500, "network after partial fill " + net + " mB, expected 35500");
					check(helper, tank + net == 51_500, "fluid conservation broken: " + (tank + net));
					// Run again with tank completely full: nothing lost or duplicated.
					keeper.runRules();
				})
				.thenIdle(2)
				.thenExecute(() -> {
					int tank = FluidBusTests.tankAmount(helper, tankPos, Fluids.WATER);
					long net = stored(helper, keeper, WATER);
					check(helper, tank == 16_000 && net == 35_500, "full tank pass changed totals: " + tank + "/" + net);
				})
				.thenSucceed();
	}

	/** Craft if short orders the missing buckets of fluid; when stock meets target nothing is requested. */
	static void fluidCraftsWhenShort(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = buildFluidKeeper(helper);
		BlockPos providerPos = KEEPER.south();
		helper.setBlock(providerPos, AEBlocks.PATTERN_PROVIDER.block());
		helper.setBlock(providerPos.east(), Blocks.CHEST);
		ItemStack pattern = PatternDetailsHelper.encodeProcessingPattern(
				List.of(new GenericStack(AEItemKey.of(Items.ICE), 1)),
				List.of(new GenericStack(WATER, 1_000)));
		helper.getBlockEntity(providerPos, PatternProviderBlockEntity.class).getLogic().getPatternInv()
				.addItems(pattern);

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					insert(helper, keeper, AEItemKey.of(Items.ICE), 32);
					// Negative first: with 5B stored and target 5B, craft-if-short must NOT request anything.
					insert(helper, keeper, WATER, 5_000);
					keeper.setRuleKey(0, WATER);
					keeper.setRuleTarget(0, 5);
					keeper.setRuleOptions(0, RuleOptions.NONE.withCraft(true));
					keeper.runRules();
				})
				.thenIdle(5)
				.thenExecute(() -> {
					check(helper, !grid(helper, keeper).getCraftingService().isRequesting(WATER),
							"requested craft when fluid met target");
					// Raise target to 8B: 3B short -> should plan and submit a fluid crafting job for 3,000 mB.
					keeper.setRuleTarget(0, 8);
				})
				.thenWaitUntil(() -> {
					keeper.runRules();
					var service = grid(helper, keeper).getCraftingService();
					check(helper, service.isRequesting(WATER), "fluid craft not submitted");
				})
				.thenExecute(() -> {
					long total = grid(helper, keeper).getCraftingService().getCpus().stream()
							.map(cpu -> cpu.getJobStatus())
							.filter(status -> status != null && WATER.equals(status.crafting().what()))
							.mapToLong(status -> status.crafting().amount())
							.sum();
					check(helper, total == 3_000, "crafted job amount " + total + " mB, expected 3000");
				})
				.thenSucceed();
	}

	private static StockKeeperBlockEntity buildFluidKeeper(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = buildNetwork(helper);
		helper.getBlockEntity(new BlockPos(1, 1, 1), DriveBlockEntity.class)
				.getInternalInventory().setItemDirect(1, AEItems.FLUID_CELL_64K.stack());
		return keeper;
	}

	private static void insert(GameTestHelper helper, StockKeeperBlockEntity keeper, AEKey key, long amount) {
		long done = grid(helper, keeper).getStorageService().getInventory()
				.insert(key, amount, Actionable.MODULATE, IActionSource.ofMachine(keeper));
		check(helper, done == amount, "inserted " + done + " of " + key);
	}

	private static long stored(GameTestHelper helper, StockKeeperBlockEntity keeper, AEKey key) {
		return grid(helper, keeper).getStorageService().getInventory().getAvailableStacks().get(key);
	}

	private StockFluidTests() {
	}
}
