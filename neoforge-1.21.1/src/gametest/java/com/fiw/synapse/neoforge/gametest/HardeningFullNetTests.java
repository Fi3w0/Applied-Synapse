package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.List;

import com.fiw.synapse.core.RuleOptions;
import com.fiw.synapse.ring.RingActionPayload;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingService;
import com.fiw.synapse.stock.DecompressionData;
import com.fiw.synapse.stock.DecompressionPattern;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.fiw.synapse.stock.StoredContents;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.StorageCells;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEItems;

/** Hardening round 2: Stock Keeper full-net/break-mid-outbox and ME Ring full-net/offline invariants. */
final class HardeningFullNetTests {
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);
	private static final AEItemKey IRON_BLOCK = AEItemKey.of(Items.IRON_BLOCK);
	private static final AEItemKey COBBLE = AEItemKey.of(Items.COBBLESTONE);

	/**
	 * Stock Keeper on a completely full drive (0 free space) facing an extract-only Furnace bottom:
	 * compress, refill and cap-export all conserve 100% of items. Breaking the keeper while its
	 * decompression outbox is non-empty and placing the dropped block back down loses/dupes nothing.
	 */
	static void stockKeeperFullNetAndBreakMidOutbox(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = StockKeeperTests.buildNetwork(helper);
		helper.setBlock(StockKeeperTests.KEEPER.above(), Blocks.FURNACE);
		ItemStack fullCell = AEItems.ITEM_CELL_1K.stack();
		var cellInv = StorageCells.getCellInventory(fullCell, null);
		int types = 0;
		for (Item item : BuiltInRegistries.ITEM) {
			if (item == Items.AIR || item == Items.IRON_INGOT || item == Items.IRON_BLOCK) {
				continue;
			}
			if (cellInv.insert(AEItemKey.of(item), 1, Actionable.MODULATE, IActionSource.empty()) == 1) {
				types++;
				if (types == 62) {
					break;
				}
			}
		}
		long maxIron = cellInv.insert(IRON, 100_000, Actionable.SIMULATE, IActionSource.empty());
		cellInv.insert(IRON, maxIron, Actionable.MODULATE, IActionSource.empty());
		DriveBlockEntity.class.cast(helper.getBlockEntity(new BlockPos(1, 1, 1)))
				.getInternalInventory().setItemDirect(0, fullCell);

		ItemStack[] droppedKeeper = new ItemStack[1];
		long[] expectedTotal = { maxIron };

		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					keeper.setRuleItem(0, IRON);
					keeper.setRuleTarget(0, 64);
					keeper.setRuleOptions(0, RuleOptions.NONE.withMax(100).withRefill(true));
					keeper.runRules();
				})
				.thenWaitUntil(() -> check(helper, keeper.store().count(IRON_BLOCK) >= 2, "still compressing"))
				.thenExecute(() -> {
					// Stop compressing and let the running craft end.
					keeper.setRuleOptions(0, RuleOptions.NONE);
					keeper.setRuleTarget(0, 9_999_999);
				})
				.thenWaitUntil(() -> check(helper, !keeper.crafterBusy(), "still crafting"))
				.thenExecute(() -> {
					long loose1 = StockKeeperTests.stored(helper, keeper, IRON);
					long blocks1 = StockKeeperTests.stored(helper, keeper, IRON_BLOCK);
					check(helper, blocks1 > 0 && loose1 + 9 * blocks1 == expectedTotal[0],
							"full-net compress/export mismatch: loose=" + loose1 + " blocks=" + blocks1
									+ " expected=" + expectedTotal[0]);

					// Push a decompression pattern, then break in the middle of the craft.
					long removedBlock = keeper.store().remove(IRON_BLOCK, 1, Actionable.MODULATE);
					check(helper, removedBlock == 1, "no block in store to decompress");
					boolean pushed = keeper.pushPattern(
							DecompressionPattern.of(new DecompressionData(IRON, IRON_BLOCK, 9)),
							new KeyCounter[] { new KeyCounter() });
					check(helper, pushed, "pushPattern refused");
					expectedTotal[0] = keeper.store().count(IRON) + 9 * keeper.store().count(IRON_BLOCK) + 9;
					helper.getLevel().destroyBlock(helper.absolutePos(StockKeeperTests.KEEPER), true);
				})
				.thenIdle(2)
				.thenExecute(() -> {
					List<ItemStack> drops = helper.getEntities(EntityType.ITEM, StockKeeperTests.KEEPER, 3).stream()
							.map(entity -> entity.getItem())
							.filter(stack -> stack.is(StockContent.block.get().asItem()))
							.toList();
					check(helper, drops.size() == 1, "expected 1 dropped keeper, got " + drops);
					droppedKeeper[0] = drops.getFirst().copy();
					StoredContents contents = droppedKeeper[0].get(StockContent.storedContents.get());
					check(helper, contents != null, "dropped keeper missing stored_contents");
					helper.setBlock(StockKeeperTests.KEEPER, StockContent.block.get());
					StockKeeperBlockEntity placed = StockKeeperBlockEntity.class.cast(helper.getBlockEntity(StockKeeperTests.KEEPER));
					placed.applyComponentsFromItemStack(droppedKeeper[0]);
					long restored = placed.store().count(IRON) + 9 * placed.store().count(IRON_BLOCK);
					check(helper, restored == expectedTotal[0],
							"break/replace mid-outbox lost or duped items: restored=" + restored
									+ " expected=" + expectedTotal[0]);
				})
				.thenSucceed();
	}

	/**
	 * ME Ring on a nearly-full cell, full player inventory, and unpowered access point: Quick
	 * Deposit transfers only what fits, Auto-Feed drops leftover bowls when both network and
	 * inventory are full, Arrow Supply returns arrows via Leftovers, and offline moves nothing.
	 */
	static void ringFullNetworkAndOfflineConservesItems(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		ItemStack cell = AEItems.ITEM_CELL_1K.stack();
		var cellInv = StorageCells.getCellInventory(cell, null);
		int types = 0;
		for (Item item : BuiltInRegistries.ITEM) {
			if (item == Items.AIR || item == Items.COBBLESTONE || item == Items.ARROW
					|| item == Items.MUSHROOM_STEW || item == Items.BOWL) {
				continue;
			}
			if (cellInv.insert(AEItemKey.of(item), 1, Actionable.MODULATE, IActionSource.empty()) == 1) {
				types++;
				if (types == 60) {
					break;
				}
			}
		}
		// Keep 2 arrows and 2 mushroom stew so extracting 1 of either keeps all 63/63 type slots full.
		cellInv.insert(AEItemKey.of(Items.ARROW), 2, Actionable.MODULATE, IActionSource.empty());
		cellInv.insert(AEItemKey.of(Items.MUSHROOM_STEW), 2, Actionable.MODULATE, IActionSource.empty());
		long maxCobble = cellInv.insert(COBBLE, 100_000, Actionable.SIMULATE, IActionSource.empty());
		check(helper, maxCobble > 20, "cell room too small: " + maxCobble);
		cellInv.insert(COBBLE, maxCobble - 10, Actionable.MODULATE, IActionSource.empty());
		DriveBlockEntity.class.cast(helper.getBlockEntity(RingRig.DRIVE))
				.getInternalInventory().setItemDirect(0, cell);

		helper.startSequence()
				.thenIdle(RingRig.BOOT_TICKS)
				.thenExecute(() -> {
					Player player = rig.wearer(rig.ring(
							RingRig.card(RingCard.QUICK_DEPOSIT),
							RingRig.card(RingCard.AUTO_FEED),
							RingRig.card(RingCard.ARROW_SUPPLY)));
					player.getInventory().setItem(20, new ItemStack(Items.COBBLESTONE, 30));
					RingActionPayload.of(RingActionPayload.Action.QUICK_DEPOSIT).apply(player);
					int leftInSlot = player.getInventory().getItem(20).getCount();
					long storedCobble = rig.stored(Items.COBBLESTONE);
					check(helper, leftInSlot == 20 && storedCobble == maxCobble,
							"partial quick deposit mismatch: slot=" + leftInSlot + " net=" + storedCobble);

					ItemStack bow = new ItemStack(Items.BOW);
					player.setItemInHand(InteractionHand.MAIN_HAND, bow);
					for (int i = 1; i < 36; i++) {
						if (player.getInventory().getItem(i).isEmpty()) {
							player.getInventory().setItem(i, new ItemStack(Items.STICK, 64));
						}
					}
					player.getFoodData().setFoodLevel(6);
					RingService.update(player);
					check(helper, player.getFoodData().getFoodLevel() == 12,
							"did not eat mushroom stew: food=" + player.getFoodData().getFoodLevel());
					int bowls = player.getInventory().countItem(Items.BOWL) + (int) rig.stored(Items.BOWL)
							+ helper.getEntities(EntityType.ITEM, new BlockPos(3, 1, 3), 4).stream()
									.map(e -> e.getItem()).filter(s -> s.is(Items.BOWL))
									.mapToInt(ItemStack::getCount).sum();
					check(helper, bowls == 1, "mushroom stew bowl lost on full network + full inv: bowls=" + bowls);

					player.getProjectile(bow);
					long arrowsAfter = rig.stored(Items.ARROW) + player.getInventory().countItem(Items.ARROW)
							+ helper.getEntities(EntityType.ITEM, new BlockPos(3, 1, 3), 4).stream()
									.map(e -> e.getItem()).filter(s -> s.is(Items.ARROW))
									.mapToInt(ItemStack::getCount).sum();
					check(helper, arrowsAfter == 2, "arrow lost with full inventory: total=" + arrowsAfter);

					helper.setBlock(RingRig.CELL, Blocks.AIR);
				})
				.thenIdle(5)
				.thenExecute(() -> {
					Player player = rig.wearer(rig.ring(RingRig.card(RingCard.QUICK_DEPOSIT)));
					player.getInventory().setItem(15, new ItemStack(Items.DIRT, 16));
					RingActionPayload.of(RingActionPayload.Action.QUICK_DEPOSIT).apply(player);
					check(helper, player.getInventory().getItem(15).getCount() == 16,
							"offline ring quick deposit lost dirt");
				})
				.thenSucceed();
	}

	private HardeningFullNetTests() {
	}
}
