package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import com.fiw.synapse.encrypted.EncryptedCellItem;
import com.fiw.synapse.encrypted.EncryptedContent;
import com.fiw.synapse.ring.RingActionPayload;
import com.fiw.synapse.ring.RingCard;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageCells;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEItems;
import appeng.me.storage.NetworkStorage;

/** Hardening round 10: ME Ring faulty-storage clamping and Encrypted Storage Cell edge safety. */
final class HardeningRingCellRound10Tests {
	private static final AEItemKey DIAMOND = AEItemKey.of(Items.DIAMOND);

	/**
	 * (1) RingNetwork.give must clamp negative storage insert returns so Quick Deposit never
	 * grows (duplicates) the player's stack.
	 * (2) Encrypted Storage Cell rejects nested encrypted cells cleanly, and retains 100% of
	 * inserted items when the Security Station breaks and the Drive loses power and is broken.
	 */
	static void ringFaultyDepositAndEncryptedCellPersistence(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.startSequence()
				.thenIdle(RingRig.BOOT_TICKS)
				.thenExecute(() -> {
					DriveBlockEntity.class.cast(helper.getBlockEntity(RingRig.DRIVE))
							.getInternalInventory().setItemDirect(0, ItemStack.EMPTY);
					MEStorage negNet = new MEStorage() {
						@Override
						public long insert(AEKey what, long amount, Actionable mode, IActionSource s) {
							return mode == Actionable.SIMULATE ? amount : -10;
						}

						@Override
						public Component getDescription() {
							return Component.literal("neg-ring-net");
						}
					};
					((NetworkStorage) DriveBlockEntity.class.cast(helper.getBlockEntity(RingRig.DRIVE))
							.getMainNode().getGrid().getStorageService().getInventory()).mount(10, negNet);
					Player player = rig.wearer(rig.ring(RingRig.card(RingCard.QUICK_DEPOSIT)));
					player.getInventory().setItem(10, new ItemStack(Items.COBBLESTONE, 12));
					RingActionPayload.of(RingActionPayload.Action.QUICK_DEPOSIT).apply(player);
					int count = player.getInventory().getItem(10).getCount();
					check(helper, count == 12,
							"negative insert grew player stack during Quick Deposit: count=" + count);

					// Nested encrypted cell must not be handled as a valid cell.
					ItemStack inner = EncryptedCellItem.seal(AEItems.ITEM_CELL_1K.stack());
					ItemStack nested = EncryptedCellItem.seal(inner);
					check(helper, !StorageCells.isCellHandled(nested)
							&& StorageCells.getCellInventory(nested, null) == null,
							"nested encrypted cell was accepted as a valid cell");
				})
				.thenSucceed();
	}

	/**
	 * Inserting into an unlocked Encrypted Storage Cell in a Drive, then immediately breaking
	 * the Security Station, removing power, and breaking the Drive must preserve 100% of items
	 * when the owner unseals the dropped cell.
	 */
	static void encryptedCellSurvivesStationAndDriveBreak(GameTestHelper helper) {
		ServerPlayer owner = SecurityNetwork.player(helper, "cell_owner");
		BlockPos stationPos = new BlockPos(0, 1, 2);
		BlockPos drivePos = new BlockPos(1, 1, 2);
		BlockPos powerPos = new BlockPos(2, 1, 2);
		SecurityNetwork.station(helper, stationPos, owner);
		helper.setBlock(drivePos, appeng.core.definitions.AEBlocks.DRIVE.block());
		helper.setBlock(powerPos, appeng.core.definitions.AEBlocks.CREATIVE_ENERGY_CELL.block());
		ItemStack sealed = EncryptedCellItem.seal(AEItems.ITEM_CELL_1K.stack());
		DriveBlockEntity.class.cast(helper.getBlockEntity(drivePos)).getInternalInventory().setItemDirect(0, sealed);

		helper.startSequence()
				.thenIdle(BusNetwork.BOOT_TICKS)
				.thenWaitUntil(() -> {
					var grid = DriveBlockEntity.class.cast(helper.getBlockEntity(drivePos)).getMainNode().getGrid();
					check(helper, grid != null && grid.getStorageService().getInventory()
							.insert(DIAMOND, 32, Actionable.SIMULATE, IActionSource.empty()) == 32,
							"encrypted cell not unlocked yet");
				})
				.thenExecute(() -> {
					var grid = DriveBlockEntity.class.cast(helper.getBlockEntity(drivePos)).getMainNode().getGrid();
					long ins = grid.getStorageService().getInventory()
							.insert(DIAMOND, 32, Actionable.MODULATE, IActionSource.empty());
					check(helper, ins == 32, "failed to insert 32 diamonds: " + ins);
					// Break station, cut power, then break drive immediately on the same tick.
					helper.setBlock(stationPos, Blocks.AIR);
					helper.setBlock(powerPos, Blocks.AIR);
					helper.getLevel().destroyBlock(helper.absolutePos(drivePos), true);
				})
				.thenIdle(2)
				.thenExecute(() -> {
					var droppedCells = helper.getEntities(EntityType.ITEM, drivePos, 3).stream()
							.map(e -> e.getItem())
							.filter(s -> s.is(EncryptedContent.item.get()))
							.toList();
					check(helper, droppedCells.size() == 1, "expected 1 dropped encrypted cell, got " + droppedCells);
					ItemStack cell = droppedCells.getFirst().copy();
					owner.setShiftKeyDown(true);
					owner.setItemInHand(InteractionHand.MAIN_HAND, cell);
					cell.use(helper.getLevel(), owner, InteractionHand.MAIN_HAND);
					ItemStack unsealed = owner.getItemInHand(InteractionHand.MAIN_HAND);
					var inv = StorageCells.getCellInventory(unsealed, null);
					long diamonds = inv == null ? -1 : inv.getAvailableStacks().get(DIAMOND);
					check(helper, diamonds == 32,
							"diamonds lost after station/power/drive break: got=" + diamonds);
				})
				.thenSucceed();
	}

	private HardeningRingCellRound10Tests() {
	}
}
