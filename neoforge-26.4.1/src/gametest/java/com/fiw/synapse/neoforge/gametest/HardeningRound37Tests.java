package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.List;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.core.RuleOptions;
import com.fiw.synapse.stock.StockKeeperBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.networking.ticking.IGridTickable;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.MEStorage;
import appeng.me.storage.NetworkStorage;

/** Hardening round 37: counts that wrap below zero where a part acts on them, not only shows them. */
final class HardeningRound37Tests {
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);
	private static final AEItemKey IRON_BLOCK = AEItemKey.of(Items.IRON_BLOCK);

	/**
	 * Bottomless iron of another mod: asked what it could give, it names the largest long whatever was
	 * asked. After the 10 ingots of the drive AE2's sum wraps below zero.
	 */
	private static final class Bottomless implements MEStorage {
		@Override
		public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
			if (!IRON.equals(what)) {
				return 0;
			}
			return mode == Actionable.SIMULATE ? Long.MAX_VALUE : amount;
		}

		@Override
		public Component getDescription() {
			return Component.literal("bottomless iron");
		}
	}

	private HardeningRound37Tests() {
	}

	/** The rule deletes above 64: on such a count it took the ingots of the drive too. */
	static void wrappedCountDeletesNothing(GameTestHelper helper) {
		runOnWrappedCount(helper, RuleOptions.NONE.withMax(64).withVoidExtra(true));
	}

	/** A rule that only compresses stopped the server on such a count. */
	static void wrappedCountCompressesNothing(GameTestHelper helper) {
		runOnWrappedCount(helper, RuleOptions.NONE);
	}

	private static void runOnWrappedCount(GameTestHelper helper, RuleOptions options) {
		StockKeeperBlockEntity keeper = StockKeeperTests.buildNetwork(helper);
		// Without a crafting CPU the keeper's own crafter would show any craft at once.
		helper.setBlock(new BlockPos(3, 1, 1), Blocks.AIR);
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					var network = (NetworkStorage) StockKeeperTests.grid(helper, keeper).getStorageService()
							.getInventory();
					network.insert(IRON, 10, Actionable.MODULATE, IActionSource.empty());
					network.insert(IRON_BLOCK, 5, Actionable.MODULATE, IActionSource.empty());
					MEStorage bottomless = new Bottomless();
					// AE2 takes from the lowest priority first.
					network.mount(10, bottomless);
					try {
						long counted = network.extract(IRON, Long.MAX_VALUE, Actionable.SIMULATE, IActionSource.empty());
						check(helper, counted < 0, "the count did not wrap: " + counted);
						keeper.setRuleItem(0, IRON);
						keeper.setRuleOptions(0, options);
						keeper.runRules();
					} catch (IllegalArgumentException e) {
						helper.fail("the pass over the rules threw " + e);
					} finally {
						network.unmount(bottomless);
						keeper.setRuleItem(0, null);
					}
					long loose = StockKeeperTests.stored(helper, keeper, IRON);
					long blocks = StockKeeperTests.stored(helper, keeper, IRON_BLOCK);
					check(helper, loose == 10 && blocks == 5 && !keeper.crafterBusy(), loose + " of 10 ingots and "
							+ blocks + " of 5 blocks left, crafting: " + keeper.crafterBusy());
				})
				.thenSucceed();
	}

	/** A save that lists one item twice with huge amounts: the bus holds the largest long, and still works. */
	static void hugeHeldBackAmounts(GameTestHelper helper) {
		RuleImportBusPart bus = BusNetwork.build(helper, BusContent.importBus.get());
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					var registries = helper.getLevel().registryAccess();
					var saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
					bus.writeToNBT(saved);
					var huge = new GenericStack(IRON, Long.MAX_VALUE);
					saved.store("held_back", GenericStack.FAULT_TOLERANT_LIST_CODEC, List.of(huge, huge));
					bus.readFromNBT(TagValueInput.create(ProblemReporter.DISCARDING, registries, saved.buildResult()));
					long held = bus.heldBackAmount();
					try {
						((IGridTickable) bus).tickingRequest(bus.getGridNode(), 20);
					} catch (RuntimeException e) {
						helper.fail("holding " + held + ", the bus threw " + e);
					} finally {
						bus.clearContent();
					}
					check(helper, held == Long.MAX_VALUE, "the bus holds " + held);
					check(helper, BusNetwork.stored(helper, bus, IRON) > 0, "nothing was delivered");
				})
				.thenSucceed();
	}
}
