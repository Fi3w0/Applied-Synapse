package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.KEEPER;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import com.fiw.synapse.core.RuleOptions;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.fiw.synapse.stock.StoredContents;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEItems;
import appeng.me.storage.NetworkStorage;

/**
 * Hardening round 34: a Stock Keeper broken by one of its own moves. It has dropped with what it
 * held, so nothing of that may also be delivered, and what it was moving must not vanish with it.
 */
final class HardeningRound34KeeperTests {
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);
	private static final AEItemKey GOLD = AEItemKey.of(Items.GOLD_INGOT);
	private static final AEItemKey IRON_BLOCK = AEItemKey.of(Items.IRON_BLOCK);

	/** The keeper's only storage: gives one iron block, takes four of anything when told to, breaks the keeper on cue. */
	private static final class Breaker implements MEStorage {
		final GameTestHelper helper;
		long blocks = 1;
		final KeyCounter accepted = new KeyCounter();
		boolean breakOnInsert;
		boolean breakOnExtract;

		Breaker(GameTestHelper helper) {
			this.helper = helper;
		}

		void breakKeeper() {
			helper.getLevel().destroyBlock(helper.absolutePos(KEEPER), true);
		}

		@Override
		public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
			if (!breakOnInsert) {
				return 0;
			}
			long taken = Math.min(amount, 4);
			if (mode == Actionable.MODULATE) {
				accepted.add(what, taken);
				if (accepted.size() == 1) {
					breakKeeper();
				}
			}
			return taken;
		}

		@Override
		public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
			long taken = IRON_BLOCK.equals(what) ? Math.min(amount, blocks) : 0;
			if (mode == Actionable.MODULATE && taken > 0) {
				blocks -= taken;
				if (breakOnExtract) {
					breakKeeper();
				}
			}
			return taken;
		}

		@Override
		public void getAvailableStacks(KeyCounter out) {
			out.add(IRON_BLOCK, blocks);
		}

		@Override
		public Component getDescription() {
			return Component.literal("keeper-breaker");
		}
	}

	private HardeningRound34KeeperTests() {
	}

	/** Replaces the drive's cell with the breaker and asks the keeper to unpack the one block. */
	private static void unpackFrom(GameTestHelper helper, StockKeeperBlockEntity keeper, Breaker breaker) {
		DriveBlockEntity.class.cast(helper.getBlockEntity(new BlockPos(1, 1, 1))).getInternalInventory()
				.setItemDirect(0, ItemStack.EMPTY);
		((NetworkStorage) StockKeeperTests.grid(helper, keeper).getStorageService().getInventory()).mount(10, breaker);
		keeper.setRuleItem(0, IRON);
		keeper.setRuleTarget(0, 9);
		keeper.setRuleOptions(0, RuleOptions.NONE.withRefill(true));
		keeper.runRules();
	}

	/** The keeper's own crafter, not a crafting CPU, does the work. */
	private static StockKeeperBlockEntity build(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = StockKeeperTests.buildNetwork(helper);
		helper.setBlock(new BlockPos(3, 1, 1), Blocks.AIR);
		return keeper;
	}

	/**
	 * Nine iron and nine gold ingots wait to leave while another block is one tick from unpacked. The
	 * network takes four and the keeper breaks: the rest drops, once, and nothing more is delivered.
	 */
	static void brokenWhileDelivering(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = build(helper);
		Breaker breaker = new Breaker(helper);
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					unpackFrom(helper, keeper, breaker);
					check(helper, keeper.crafterBusy(), "the keeper did not start to unpack");
				})
				.thenWaitUntil(() -> check(helper, !keeper.crafterBusy(), "still unpacking"))
				.thenExecute(() -> {
					keeper.setRuleItem(1, GOLD);
					push(helper, keeper, GOLD);
				})
				.thenWaitUntil(() -> check(helper, !keeper.crafterBusy(), "still unpacking gold"))
				.thenExecute(() -> {
					push(helper, keeper, IRON);
					var node = keeper.node().getNode();
					int ticks = StockContent.settings.get().craftTime(
							keeper.getUpgrades().getInstalledUpgrades(AEItems.SPEED_CARD));
					while (keeper.crafterBusy() && keeper.craftingPercent() < 100 * (ticks - 1) / ticks) {
						keeper.tickingRequest(node, 1);
					}
					check(helper, keeper.crafterBusy(), "the second craft is already done");
					breaker.breakOnInsert = true;
					keeper.tickingRequest(node, 100);
					check(helper, keeper.isRemoved(), "the keeper was not broken");
				})
				.thenIdle(2)
				.thenExecute(() -> {
					long delivered = breaker.accepted.get(IRON) + breaker.accepted.get(GOLD);
					long iron = breaker.accepted.get(IRON) + dropped(helper, IRON);
					long gold = breaker.accepted.get(GOLD) + dropped(helper, GOLD);
					long blocks = dropped(helper, IRON_BLOCK);
					check(helper, delivered == 4 && iron == 9 && gold == 9 && blocks == 1, "delivered " + delivered
							+ ", in all " + iron + " iron, " + gold + " gold, " + blocks + " blocks");
				})
				.thenSucceed();
	}

	/** Asks for one unpacking as a crafting CPU does, which has already taken the block out of the network. */
	private static void push(GameTestHelper helper, StockKeeperBlockEntity keeper, AEItemKey ingot) {
		var pattern = keeper.getAvailablePatterns().stream()
				.filter(each -> each.getPrimaryOutput().what().equals(ingot))
				.findFirst()
				.orElseThrow();
		check(helper, keeper.pushPattern(pattern, new KeyCounter[0]), "the keeper refused to unpack " + ingot);
	}

	/** The block leaves the network, then the keeper is gone before it could start: the block must drop. */
	static void brokenWhileTaking(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = build(helper);
		Breaker breaker = new Breaker(helper);
		breaker.breakOnExtract = true;
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					unpackFrom(helper, keeper, breaker);
					check(helper, keeper.isRemoved() && breaker.blocks == 0, "the keeper did not take the block");
				})
				.thenIdle(2)
				.thenExecute(() -> check(helper, dropped(helper, IRON_BLOCK) == 1,
						"dropped " + dropped(helper, IRON_BLOCK) + " blocks"))
				.thenSucceed();
	}

	/** On the ground around the keeper, loose or inside its dropped block. */
	private static long dropped(GameTestHelper helper, AEItemKey key) {
		return helper.getEntities(EntityType.ITEM, KEEPER, 4).stream()
				.map(entity -> entity.getItem())
				.mapToLong(stack -> {
					StoredContents contents = stack.get(StockContent.storedContents.get());
					long inside = contents == null ? 0 : contents.entries().stream()
							.filter(entry -> entry.key().equals(key))
							.mapToLong(StoredContents.Entry::amount)
							.sum();
					return inside * stack.getCount() + (key.matches(stack) ? stack.getCount() : 0);
				})
				.sum();
	}
}
