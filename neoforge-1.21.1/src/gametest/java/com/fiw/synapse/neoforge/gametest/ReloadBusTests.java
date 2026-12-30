package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleExportBusPart;
import com.fiw.synapse.bus.RuleStorageBusPart;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;

import appeng.api.parts.IPartHost;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEItems;

/** Rule buses across a chunk reload: what they hold and how they are set up comes back unchanged. */
final class ReloadBusTests {
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);

	/**
	 * An Export Bus holding 54 iron it could not put anywhere, with a priority bound, a Rule
	 * Filter and a Regulator Card, next to a Storage Bus with priority 9. After a reload the bus
	 * still holds exactly 54, keeps its settings and cards, and delivers once there is room:
	 * 54 iron in the end, never 0 or 108.
	 */
	static void heldBackAndSettings(GameTestHelper helper) {
		RuleExportBusPart bus = BusNetwork.build(helper, BusContent.exportBus.get());
		DriveBlockEntity.class.cast(helper.getBlockEntity(new BlockPos(1, 1, 1)))
				.getInternalInventory().setItemDirect(0, ItemStack.EMPTY);
		RuleStorageBusPart storage = PartHelper.setPart(helper.getLevel(), helper.absolutePos(BusNetwork.BUS),
				Direction.UP, null, BusContent.storageBus.get());
		RuleExportBusPart[] loaded = new RuleExportBusPart[1];
		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					bus.getUpgrades().addItems(BusNetwork.filterCard(false, Rule.of(RuleKind.ITEM, "minecraft:iron_ingot", true)));
					bus.getUpgrades().addItems(RegulatorTests.regulator(12));
					bus.setPriority(7);
					bus.setBoundEnabled(true);
					storage.setPriority(9);
					bus.holdBack(IRON, 54);
				})
				.thenIdle(20)
				.thenExecute(() -> {
					check(helper, bus.heldBackAmount() == 54, "held back before reload: " + bus.heldBackAmount());
					IPartHost host = (IPartHost) reload(helper, BusNetwork.BUS);
					loaded[0] = (RuleExportBusPart) host.getPart(Direction.EAST);
					RuleStorageBusPart storageAfter = (RuleStorageBusPart) host.getPart(Direction.UP);
					check(helper, loaded[0] != null && storageAfter != null, "a bus is missing after reload");
					check(helper, IRON.equals(loaded[0].heldBackKey()) && loaded[0].heldBackAmount() == 54,
							"held back after reload: " + loaded[0].heldBackKey() + " x" + loaded[0].heldBackAmount());
					check(helper, loaded[0].boundEnabled() && loaded[0].getPriority() == 7,
							"bound after reload: " + loaded[0].boundEnabled() + " " + loaded[0].getPriority());
					check(helper, loaded[0].installedFilter() != null && loaded[0].regulatorLimit() == 12,
							"cards after reload: filter " + loaded[0].installedFilter() + ", N "
									+ loaded[0].regulatorLimit());
					check(helper, storageAfter.getPriority() == 9, "storage bus priority " + storageAfter.getPriority());
				})
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					check(helper, loaded[0].heldBackAmount() == 54, "held back while there is no room: "
							+ loaded[0].heldBackAmount());
					check(helper, loaded[0].getMainNode().isActive(), "the bus is not online after reload");
					loaded[0].setBoundEnabled(false);
					DriveBlockEntity.class.cast(helper.getBlockEntity(new BlockPos(1, 1, 1)))
							.getInternalInventory().insertItem(0, AEItems.ITEM_CELL_64K.stack(), false);
				})
				.thenWaitUntil(() -> check(helper, !loaded[0].isHoldingBack(), "never delivered after reload"))
				.thenIdle(20)
				.thenExecute(() -> check(helper, BusNetwork.stored(helper, loaded[0], IRON) == 54,
						"iron after delivery: " + BusNetwork.stored(helper, loaded[0], IRON)))
				.thenSucceed();
	}

	/** What a chunk unload and load does to a block entity: save, drop, load a new one in its place. */
	static BlockEntity reload(GameTestHelper helper, BlockPos relative) {
		var level = helper.getLevel();
		var registries = level.registryAccess();
		BlockPos pos = helper.absolutePos(relative);
		CompoundTag saved = level.getBlockEntity(pos).saveWithFullMetadata(registries);
		level.removeBlockEntity(pos);
		BlockEntity loaded = BlockEntity.loadStatic(pos, level.getBlockState(pos), saved, registries);
		check(helper, loaded != null, "the block entity at " + relative + " did not load");
		level.setBlockEntity(loaded);
		return loaded;
	}

	private ReloadBusTests() {
	}
}
