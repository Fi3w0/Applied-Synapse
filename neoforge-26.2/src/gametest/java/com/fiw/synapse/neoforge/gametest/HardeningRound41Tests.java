package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.ArrayList;
import java.util.List;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleExportBusPart;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.core.HarvestSettings;
import com.fiw.synapse.core.admin.FeatureId;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.core.scanner.ScannerSettings;
import com.fiw.synapse.crafting.CraftingWatchdogPart;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.scanner.ScannerAccess;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import appeng.api.config.Actionable;
import appeng.api.networking.IGridNode;
import appeng.api.networking.security.IActionSource;
import appeng.api.networking.ticking.IGridTickable;
import appeng.api.stacks.AEItemKey;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.parts.AEBasePart;

/** Hardening round 41: the admin switch of every item, part and card, and server settings nothing tried. */
final class HardeningRound41Tests {
	/** More than any cooldown, so a part asked to tick works at once. */
	private static final int LONG = 10_000;

	private HardeningRound41Tests() {
	}

	/** "It cannot be used or crafted": every item of the mod, one switch at a time, and only that one. */
	static void everySwitchStopsItsItem(GameTestHelper helper) {
		List<String> problems = new ArrayList<>();
		var level = helper.getLevel();
		BlockPos floor = new BlockPos(1, 1, 1);
		helper.setBlock(floor, Blocks.STONE);
		BlockPos at = helper.absolutePos(floor);
		var player = SecurityNetwork.player(helper, "Switcher");
		player.setPos(Vec3.atBottomCenterOf(at.south(2)));
		int items = 0;
		for (Item item : BuiltInRegistries.ITEM) {
			var id = BuiltInRegistries.ITEM.getKey(item);
			if (!id.getNamespace().equals(AppliedSynapse.MOD_ID) || !FeatureId.isKnown(id.getPath())) {
				continue;
			}
			items++;
			CraftingInput grid = grid(helper, item);
			if (grid != null && !crafts(helper, grid, item)) {
				problems.add(id.getPath() + " cannot be crafted while on");
			}
			SwitchedOff.during(id.getPath(), () -> {
				if (grid != null && crafts(helper, grid, item)) {
					problems.add(id.getPath() + " is still crafted");
				}
				player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
				player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
						new BlockHitResult(Vec3.atCenterOf(at).add(0, 0.5, 0), Direction.UP, at, false));
				if (!level.getBlockState(at.above()).isAir()) {
					problems.add(id.getPath() + " is still placed");
					level.removeBlock(at.above(), false);
				}
				if (player.getMainHandItem().getCount() != 1) {
					problems.add(id.getPath() + " was used up on a block");
				}
				var before = player.getMainHandItem().copy();
				player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
				if (!ItemStack.matches(before, player.getMainHandItem()) || player.containerMenu != player.inventoryMenu) {
					problems.add(id.getPath() + " is still used");
					player.closeContainer();
				}
			});
		}
		check(helper, items >= 35, "only " + items + " items tried");
		check(helper, problems.isEmpty(), String.join("; ", problems));
		helper.succeed();
	}

	/** One grid that makes the item, or null for the creative-only card. */
	private static CraftingInput grid(GameTestHelper helper, Item item) {
		var id = BuiltInRegistries.ITEM.getKey(item);
		if (id.getPath().equals("encrypted_cell")) {
			return CraftingInput.of(2, 1, List.of(AEItems.ITEM_CELL_1K.stack(), AEItems.ENGINEERING_PROCESSOR.stack()));
		}
		return helper.getLevel().getServer().getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, id))
				.map(found -> RecipeCraftTests.grids((CraftingRecipe) found.value()).getFirst()).orElse(null);
	}

	private static boolean crafts(GameTestHelper helper, CraftingInput grid, Item item) {
		var level = helper.getLevel();
		return level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level)
				.filter(found -> found.value().assemble(grid).is(item)).isPresent();
	}

	/** The plane and each of its modules and cards: off, each acts as if it were not there. */
	static void planeSwitches(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, new BlockPos(2, 3, 2), Direction.DOWN, true);
		BlockPos front = new BlockPos(2, 2, 2);
		BlockPos side = new BlockPos(1, 2, 2);
		rig.set(2, 1, 2, FarmingTestRig.farmland());
		rig.set(1, 1, 2, FarmingTestRig.farmland());
		// Wheat only takes root with light, which comes late on a busy computer.
		rig.set(3, 2, 2, Blocks.GLOWSTONE);
		helper.startSequence().thenIdle(StockKeeperTests.BOOT_TICKS).thenWaitUntil(() -> check(helper,
				helper.getLevel().getRawBrightness(helper.absolutePos(side), 0) >= 9, "no light")).thenExecute(() -> {
			rig.install(FarmingContent.cropHarvesterModule.get(), 1);
			rig.install(FarmingContent.replantModule.get(), 1);
			rig.install(FarmingContent.rangeCard.get(), 1);
			// Ripe wheat may drop no seed at all, and the replant needs one.
			rig.plane.getMainNode().getGrid().getStorageService().getInventory().insert(
					AEItemKey.of(Items.WHEAT_SEEDS), 8, Actionable.MODULATE, IActionSource.empty());
			for (String off : List.of("harvesting_plane", "crop_harvester_module")) {
				ripe(helper, front);
				SwitchedOff.during(off, () -> work(rig.plane, 3));
				check(helper, isRipe(helper, front), "harvested without " + off);
			}
			helper.setBlock(front, Blocks.AIR);
			ripe(helper, side);
			SwitchedOff.during("range_card", () -> work(rig.plane, 9));
			check(helper, isRipe(helper, side), "reached beside the front without its Range Card");
			SwitchedOff.during("replant_module", () -> work(rig.plane, 9));
			check(helper, helper.getBlockState(side).isAir(), "not taken, or planted again without the module");
			ripe(helper, side);
			work(rig.plane, 9);
			check(helper, helper.getBlockState(side).is(Blocks.WHEAT) && !isRipe(helper, side),
					"with everything on it is " + helper.getBlockState(side));
		}).thenSucceed();
	}

	/** Without the Tree Feller a tree stays; {@code break_leaves} off keeps its leaves; without {@code min_tree_leaves} a bare trunk falls. */
	static void treeSwitchAndSettings(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, new BlockPos(1, 2, 2), Direction.EAST, true);
		BlockPos foot = new BlockPos(2, 2, 2);
		BlockPos leaf = new BlockPos(3, 5, 2);
		var normal = FarmingContent.settings;
		HarvestSettings base = normal.get();
		helper.startSequence().thenIdle(StockKeeperTests.BOOT_TICKS).thenExecute(() -> {
			rig.install(FarmingContent.treeFellerModule.get(), 1);
			rig.oak(4);
			SwitchedOff.during("tree_feller_module", () -> work(rig.plane, 12));
			helper.assertBlockPresent(Blocks.OAK_LOG, foot);
			try {
				FarmingContent.settings = () -> new HarvestSettings(base.ticksPerOperation(), base.energyPerBlock(),
						base.radiusPerRangeCard(), base.maxTreeLogs(), base.minTreeLeaves(), false, 0);
				work(rig.plane, 12);
				helper.assertBlockPresent(Blocks.AIR, foot);
				helper.assertBlockPresent(Blocks.AIR, foot.above(3));
				helper.assertBlockPresent(Blocks.OAK_LEAVES, leaf);

				for (BlockPos pos : BlockPos.betweenClosed(1, 5, 1, 3, 5, 3)) {
					helper.setBlock(pos, Blocks.AIR);
				}
				helper.setBlock(foot, Blocks.OAK_LOG);
				FarmingContent.settings = normal;
				work(rig.plane, 3);
				helper.assertBlockPresent(Blocks.OAK_LOG, foot);
				FarmingContent.settings = () -> new HarvestSettings(base.ticksPerOperation(), base.energyPerBlock(),
						base.radiusPerRangeCard(), base.maxTreeLogs(), 0, base.breakLeaves(), 0);
				// Forgets the trunk it just turned down.
				rig.plane.upgradesChanged();
				work(rig.plane, 3);
				helper.assertBlockPresent(Blocks.AIR, foot);
			} finally {
				FarmingContent.settings = normal;
			}
		}).thenSucceed();
	}

	/** A switched-off Rule Import or Export Bus, or one whose Rule Filter is off, moves nothing. */
	static void importBusSwitches(GameTestHelper helper) {
		RuleImportBusPart bus = BusNetwork.build(helper, BusContent.importBus.get());
		helper.startSequence().thenIdle(BusNetwork.BOOT_TICKS).thenExecute(() -> {
			BusNetwork.chest(helper).setItem(0, new ItemStack(Items.IRON_INGOT, 20));
			bus.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.TAG, "#c:ingots", true)));
			for (String off : List.of("me_rule_import_bus", "rule_filter")) {
				SwitchedOff.during(off, () -> work(bus, 3));
				check(helper, BusNetwork.inChest(helper, Items.IRON_INGOT) == 20, "imported without " + off);
			}
			work(bus, 1);
			check(helper, BusNetwork.inChest(helper, Items.IRON_INGOT) < 20, "it does not import when on");
		}).thenSucceed();
	}

	static void exportBusSwitches(GameTestHelper helper) {
		RuleExportBusPart bus = BusNetwork.build(helper, BusContent.exportBus.get());
		helper.startSequence().thenIdle(BusNetwork.BOOT_TICKS).thenExecute(() -> {
			BusNetwork.insert(helper, bus, AEItemKey.of(Items.IRON_INGOT), 20);
			bus.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.TAG, "#c:ingots", true)));
			for (String off : List.of("me_rule_export_bus", "rule_filter")) {
				SwitchedOff.during(off, () -> work(bus, 3));
				check(helper, BusNetwork.inChest(helper, Items.IRON_INGOT) == 0, "exported without " + off);
			}
		}).thenWaitUntil(() -> check(helper, BusNetwork.inChest(helper, Items.IRON_INGOT) == 20,
				"it does not export when on again")).thenSucceed();
	}

	/** "The Crafting Watchdog goes dark" when switched off, and fires again when switched on. */
	static void watchdogSwitch(GameTestHelper helper) {
		CraftingWatchdogPart watchdog = WatchdogTests.build(helper);
		WatchdogTests.startJob(helper, watchdog, () -> watchdog.setSeconds(1))
				.thenWaitUntil(() -> check(helper, watchdog.isStuck(), "never fired"))
				.thenExecute(() -> {
					SwitchedOff.during("crafting_watchdog", () -> {
						watchdog.tickingRequest(watchdog.getGridNode(), 20);
						check(helper, watchdog.isProvidingWeakPower() == 0 && watchdog.report().job() == null,
								"still on: " + watchdog.report());
					});
				})
				.thenWaitUntil(() -> check(helper, watchdog.isProvidingWeakPower() == 15, "did not fire again"))
				.thenSucceed();
	}

	/** {@code owner_only} off lets anyone scan an open network, but never one guarded against them. */
	static void scannerOwnerOnly(GameTestHelper helper) {
		var terminal = SecurityNetwork.build(helper, AEParts.TERMINAL.get());
		var owner = SecurityNetwork.player(helper, "Owner");
		var stranger = SecurityNetwork.player(helper, "Stranger");
		var base = ScannerSettings.DEFAULTS;
		var open = new ScannerSettings(base.scanTicks(), base.range(), base.maxOutlines(), base.stuckSeconds(),
				base.energyPerScan(), base.capacity(), base.memoryLimit(), false);
		helper.startSequence().thenIdle(SecurityNetwork.BOOT_TICKS).thenExecute(() -> {
			var grid = SecurityNetwork.grid(helper, terminal);
			check(helper, !ScannerAccess.canView(stranger, grid, base), "a stranger scans with owner_only on");
			check(helper, ScannerAccess.canView(stranger, grid, open), "refused with owner_only off");
			SecurityNetwork.station(helper, SecurityNetwork.STATION, owner);
		}).thenIdle(5).thenExecute(() -> {
			var grid = SecurityNetwork.grid(helper, terminal);
			check(helper, !ScannerAccess.canView(stranger, grid, open), "a stranger scans a guarded network");
			check(helper, ScannerAccess.canView(owner, grid, open), "the owner cannot scan");
		}).thenSucceed();
	}

	/** Lets a part work this many times now, whatever its cooldown. */
	private static void work(AEBasePart part, int times) {
		IGridNode node = part.getGridNode();
		for (int i = 0; i < times; i++) {
			((IGridTickable) part).tickingRequest(node, LONG);
		}
	}

	private static void ripe(GameTestHelper helper, BlockPos pos) {
		helper.setBlock(pos, ((CropBlock) Blocks.WHEAT).getStateForAge(7));
	}

	private static boolean isRipe(GameTestHelper helper, BlockPos pos) {
		var state = helper.getBlockState(pos);
		return state.is(Blocks.WHEAT) && state.getValue(CropBlock.AGE) == 7;
	}
}
