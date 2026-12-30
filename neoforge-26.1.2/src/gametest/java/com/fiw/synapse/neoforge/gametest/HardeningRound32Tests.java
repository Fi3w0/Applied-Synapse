package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.List;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleStorageBusPart;
import com.fiw.synapse.core.admin.FeatureId;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleFilter;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.crafting.queue.CraftingQueueBlockEntity;
import com.fiw.synapse.filter.FilterContent;
import com.fiw.synapse.filter.RuleFilterItem;
import com.fiw.synapse.grid.GridLink;
import com.fiw.synapse.integration.NetworkMapCollector;
import com.fiw.synapse.p2p.P2PContent;
import com.fiw.synapse.p2p.P2PManagerCardItem;
import com.fiw.synapse.p2p.P2PManagerMenu;
import com.fiw.synapse.ring.AimPayload;
import com.fiw.synapse.ring.AimReader;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.stock.DecompressionData;
import com.fiw.synapse.stock.DecompressionPattern;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.fiw.synapse.tooltip.StockKeeperTooltipProvider;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.ids.AEComponents;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.api.util.AEColor;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;

/**
 * Hardening round 32 (documentation gaps): Stock Keeper value-equal decompression pattern progress,
 * P2P Manager Card non-sneak binding preservation, Crafting Queue prerequisite wait while all CPUs
 * are busy, and live admin toggles for ME Ring tooltips and Rule Storage Bus mounts.
 */
final class HardeningRound32Tests {
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);
	private static final AEItemKey COBBLE = AEItemKey.of(Items.COBBLESTONE);
	private static final AEItemKey STONE = AEItemKey.of(Items.STONE);
	private static final AEItemKey SMOOTH_STONE = AEItemKey.of(Items.SMOOTH_STONE);

	private HardeningRound32Tests() {
	}

	/** Pushing a value-equal DecompressionPattern (distinct instance) must report its rule row. */
	static void stockKeeperBusyRowValueEquality(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = StockKeeperTests.buildNetwork(helper);

		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					keeper.setRuleItem(0, IRON);
					keeper.setRuleTarget(0, 64);
					DecompressionData form = keeper.form(0);
					check(helper, form != null, "iron compression form missing");
					// Distinct DecompressionData record instance with identical fields (e.g. after NBT reload).
					DecompressionData copy = new DecompressionData(form.loose(), form.compressed(), form.ratio());
					DecompressionPattern pattern = DecompressionPattern.of(copy);
					check(helper, keeper.pushPattern(pattern, new KeyCounter[0]),
							"keeper refused value-equal decompression pattern");
					check(helper, keeper.craftingRow() == 0,
							"expected craftingRow() == 0 for value-equal pattern, got " + keeper.craftingRow());
				})
				.thenSucceed();
	}

	/**
	 * DOCUMENTATION.md: "Sneak and right-click an ME network block to bind it, then right-click
	 * to open the tunnel list." Plain right-clicking another ME network must keep the current binding.
	 */
	static void p2pPlainClickKeepsExistingBinding(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		helper.setBlock(new BlockPos(0, 1, 1), AEBlocks.CREATIVE_ENERGY_CELL.block());
		BlockPos cableA = helper.absolutePos(new BlockPos(1, 1, 1));
		PartHelper.setPart(level, cableA, null, null, AEParts.GLASS_CABLE.item(AEColor.BLUE));

		helper.setBlock(new BlockPos(0, 1, 4), AEBlocks.CREATIVE_ENERGY_CELL.block());
		BlockPos cableB = helper.absolutePos(new BlockPos(1, 1, 4));
		PartHelper.setPart(level, cableB, null, null, AEParts.GLASS_CABLE.item(AEColor.RED));

		var player = new HardeningRound24SecurityP2PTests.MenuSpyPlayer(level, "P2PKeeper");
		player.setPos(Vec3.atCenterOf(cableB).add(0, 1, 0));

		helper.startSequence()
				.thenIdle(SecurityNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					ItemStack card = new ItemStack(P2PContent.managerCard.get());
					GridLink linkA = new GridLink(level.dimension(), cableA);
					GridLink linkB = new GridLink(level.dimension(), cableB);
					P2PManagerCardItem.setBinding(card, linkA);
					player.getInventory().setSelectedSlot(0);
					player.getInventory().setItem(0, card);

					// Plain right-click on Network B must open Network A without overwriting the binding.
					player.setShiftKeyDown(false);
					player.clearCaptured();
					card.getItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
							new BlockHitResult(Vec3.atCenterOf(cableB), Direction.UP, cableB, false)));
					check(helper, player.lastMenu instanceof P2PManagerMenu,
							"plain click on ME block did not open P2PManagerMenu");
					check(helper, linkA.equals(P2PManagerCardItem.binding(card)),
							"plain right-click silently overwrote binding from A to " + P2PManagerCardItem.binding(card));

					// Sneak-right-click on Network B rebinds to Network B.
					player.setShiftKeyDown(true);
					player.clearCaptured();
					card.getItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
							new BlockHitResult(Vec3.atCenterOf(cableB), Direction.UP, cableB, false)));
					check(helper, linkB.equals(P2PManagerCardItem.binding(card)),
							"sneak-right-click did not rebind to B: " + P2PManagerCardItem.binding(card));
				})
				.thenSucceed();
	}

	/**
	 * DOCUMENTATION.md: a waiting job holds no items and its plan is worked out again when a CPU
	 * frees up. When all CPUs are busy making Job 2's prerequisites, Job 2 must wait instead of
	 * failing immediately for missing items.
	 */
	static void queueWaitsForPrereqWhileCpuBusy(GameTestHelper helper) {
		CraftingQueueBlockEntity queue = CraftingQueueTests.buildNetwork(helper);
		// Add a second pattern: 1 stone -> 1 smooth stone (stone is 0 in ME while Job 1 crafts it).
		helper.getBlockEntity(new BlockPos(1, 1, 2), PatternProviderBlockEntity.class)
				.getLogic().getPatternInv()
				.addItems(PatternDetailsHelper.encodeProcessingPattern(
						List.of(new GenericStack(STONE, 1)),
						List.of(new GenericStack(SMOOTH_STONE, 1))));

		helper.startSequence()
				.thenIdle(60)
				.thenExecute(() -> {
					IGrid grid = CraftingQueueTests.activeGrid(helper, queue);
					grid.getStorageService().getInventory().insert(COBBLE, 1, Actionable.MODULATE,
							IActionSource.empty());
					check(helper, queue.enqueue(STONE, 1), "job 1 refused");
				})
				.thenWaitUntil(() -> check(helper, queue.queue().isEmpty() && queue.cpus().busy() == 1,
						"job 1 did not start"))
				.thenExecute(() -> {
					check(helper, queue.enqueue(SMOOTH_STONE, 1), "job 2 refused");
				})
				.thenIdle(30)
				.thenExecute(() -> {
					check(helper, queue.queue().size() == 1,
							"job 2 was dropped while CPU was busy making its prerequisite (status error="
									+ queue.lastError() + ")");
					// Complete Job 1 by returning its stone into ME: CPU frees and Job 2 can now start.
					CraftingQueueTests.activeGrid(helper, queue).getStorageService().getInventory()
							.insert(STONE, 1, Actionable.MODULATE, IActionSource.empty());
				})
				.thenWaitUntil(() -> check(helper, queue.queue().isEmpty() && queue.cpus().busy() == 1,
						"job 2 did not start once prerequisite arrived and CPU freed"))
				.thenSucceed();
	}

	/**
	 * Disabling me_ring hides ring-only Jade tooltip data; disabling rule_storage_bus or
	 * rule_filter immediately unmounts items from AE2's cached network inventory and re-enabling
	 * restores them.
	 */
	@SuppressWarnings("unchecked")
	static void toggleRingTooltipAndStorageBusRemount(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		helper.setBlock(new BlockPos(0, 1, 1), AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.setBlock(new BlockPos(1, 1, 1), StockContent.block.get());
		StockKeeperBlockEntity keeper = helper.getBlockEntity(new BlockPos(1, 1, 1), StockKeeperBlockEntity.class);
		helper.setBlock(new BlockPos(1, 1, 2), AEBlocks.DRIVE.block());
		helper.getBlockEntity(new BlockPos(1, 1, 2), DriveBlockEntity.class)
				.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_1K.stack());
		BlockPos cablePos = helper.absolutePos(new BlockPos(2, 1, 1));
		PartHelper.setPart(level, cablePos, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		RuleStorageBusPart bus = PartHelper.setPart(level, cablePos, Direction.EAST, null,
				(IPartItem<RuleStorageBusPart>) BusContent.storageBus.get());
		BlockPos chestRel = new BlockPos(3, 1, 1);
		helper.setBlock(chestRel, Blocks.CHEST);
		helper.getBlockEntity(chestRel, ChestBlockEntity.class).setItem(0, new ItemStack(Items.IRON_INGOT, 32));

		ItemStack filter = new ItemStack(FilterContent.item.get());
		RuleFilterItem.setFilter(filter, new RuleFilter(
				List.of(Rule.of(RuleKind.ITEM, "minecraft:iron_ingot", true)), false));
		bus.getUpgrades().addItems(filter);

		ServerPlayer wearer = SecurityNetwork.player(helper, "RingTooltipTester");
		RingContent.slot.set(wearer, new ItemStack(RingContent.ring.get()));
		StockKeeperTooltipProvider provider = new StockKeeperTooltipProvider();

		helper.startSequence()
				.thenIdle(50)
				.thenExecute(() -> {
					try {
						CompoundTag withRing = new CompoundTag();
						provider.provideServerData(wearer, keeper, withRing);
						check(helper, withRing.getBooleanOr("synapse_ring", false),
								"enabled ring did not unlock tooltip detail");

						FeatureToggleManager.setEnabled(FeatureId.ME_RING.id(), false);
						CompoundTag disabledRing = new CompoundTag();
						provider.provideServerData(wearer, keeper, disabledRing);
						check(helper, !disabledRing.getBooleanOr("synapse_ring", false),
								"disabled me_ring still unlocked ring-only tooltip detail");
					} finally {
						FeatureToggleManager.setEnabled(FeatureId.ME_RING.id(), true);
					}

					IGrid grid = bus.getMainNode().getGrid();
					check(helper, grid != null && grid.getStorageService().getCachedInventory().get(IRON) == 32,
							"storage bus did not list 32 iron initially");
					// Run all global toggle mutations inside one tick and restore in finally so parallel tests are untouched.
					try {
						FeatureToggleManager.setEnabled(FeatureId.ME_RULE_STORAGE_BUS.id(), false);
						long listedDisabled = grid.getStorageService().getCachedInventory().get(IRON);
						check(helper, listedDisabled == 0,
								"disabling rule_storage_bus left " + listedDisabled + " ghost iron in cached inventory");
						FeatureToggleManager.setEnabled(FeatureId.ME_RULE_STORAGE_BUS.id(), true);
						check(helper, grid.getStorageService().getCachedInventory().get(IRON) == 32,
								"re-enabling rule_storage_bus did not restore 32 iron");

						FeatureToggleManager.setEnabled(FeatureId.RULE_FILTER.id(), false);
						long listedFilterOff = grid.getStorageService().getCachedInventory().get(IRON);
						check(helper, listedFilterOff == 0,
								"disabling rule_filter left " + listedFilterOff + " ghost iron in cached inventory");
						FeatureToggleManager.setEnabled(FeatureId.RULE_FILTER.id(), true);
						check(helper, grid.getStorageService().getCachedInventory().get(IRON) == 32,
								"re-enabling rule_filter did not restore 32 iron");
					} finally {
						FeatureToggleManager.setEnabled(FeatureId.ME_RULE_STORAGE_BUS.id(), true);
						FeatureToggleManager.setEnabled(FeatureId.RULE_FILTER.id(), true);
					}
				})
				.thenSucceed();
	}

	/**
	 * Crosshair AimReader must report PROBLEM for a problem device on the ring's network even
	 * when the network_map admin toggle is disabled (markers empty).
	 */
	static void aimReaderProblemWithoutNetworkMap(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		helper.setBlock(new BlockPos(0, 1, 1), AEBlocks.CREATIVE_ENERGY_CELL.block());
		// 10 interfaces on an ad-hoc network (> 8 channels) guarantee at least one NO_CHANNEL problem.
		BlockPos[] interfaces = new BlockPos[10];
		for (int i = 0; i < 10; i++) {
			BlockPos rel = new BlockPos(1 + (i % 5), 1 + (i / 5), 1);
			helper.setBlock(rel, AEBlocks.INTERFACE.block());
			interfaces[i] = helper.absolutePos(rel);
		}
		ServerPlayer player = SecurityNetwork.player(helper, "AimProblemTester");
		ItemStack ring = new ItemStack(RingContent.ring.get());
		ring.set(AEComponents.WIRELESS_LINK_TARGET, GlobalPos.of(level.dimension(), interfaces[0]));

		helper.startSequence()
				.thenIdle(60)
				.thenExecute(() -> {
					IGrid grid = com.fiw.synapse.grid.GridLookup.find(level, interfaces[0]);
					check(helper, grid != null, "grid missing");
					try {
						FeatureToggleManager.setEnabled(FeatureId.NETWORK_MAP.id(), false);
						var map = NetworkMapCollector.collect(player, grid, ring);
						check(helper, map.markers().isEmpty() && map.problemCount() > 0,
								"expected problemCount>0 with empty markers when network_map off, got " + map);
						// Find an interface with NO_CHANNEL and aim directly at its center.
						BlockPos problemPos = null;
						for (BlockPos pos : interfaces) {
							var host = appeng.api.networking.GridHelper.getNodeHost(level, pos);
							var node = host == null ? null : host.getGridNode(Direction.UP);
							if (node != null && !node.meetsChannelRequirements()) {
								problemPos = pos;
								break;
							}
						}
						check(helper, problemPos != null, "no interface lacked a channel");
						player.absSnapTo(problemPos.getX() + 0.5, problemPos.getY() + 0.5 - player.getEyeHeight(),
								problemPos.getZ() + 2.5, 180F, 0F);
						player.setYHeadRot(180F);
						AimPayload aim = AimReader.read(player, grid);
						check(helper, aim.kind() == AimPayload.Kind.PROBLEM && aim.pos().equals(problemPos),
								"expected PROBLEM at " + problemPos + " with network_map off, got " + aim);
					} finally {
						FeatureToggleManager.setEnabled(FeatureId.NETWORK_MAP.id(), true);
					}
				})
				.thenSucceed();
	}
}
