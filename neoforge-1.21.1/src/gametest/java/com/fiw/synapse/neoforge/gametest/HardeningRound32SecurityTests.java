package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.CABLE;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.DRIVE;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.STATION;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.grid;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.player;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.station;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.stored;

import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.community.CommunityTerminalPart;
import com.fiw.synapse.core.security.LogEntry;
import com.fiw.synapse.encrypted.CellBinder;
import com.fiw.synapse.security.NetworkGuard;
import com.fiw.synapse.security.SecurityStationBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import appeng.api.networking.IGridNode;
import appeng.api.parts.IPart;
import appeng.api.parts.IPartItem;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.cells.CellState;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEParts;
import appeng.parts.reporting.ItemTerminalPart;

/**
 * Hardening round 32 (documentation gaps): Community Terminal shift-click deposits of non-public
 * items, standby Security Station promotion cutting stranger devices, and Encrypted Storage Cell
 * Drive LED + cached inventory sync on unlock and station removal.
 */
final class HardeningRound32SecurityTests {
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);
	private static final AEItemKey DIAMOND = AEItemKey.of(Items.DIAMOND);

	private HardeningRound32SecurityTests() {
	}

	/** DOCUMENTATION.md: anyone can put any item into a Community Terminal, including by shift-click. */
	@SuppressWarnings("unchecked")
	static void communityShiftClickDepositsNonPublic(GameTestHelper helper) {
		ServerPlayer owner = player(helper, "CommOwner");
		ServerPlayer visitor = player(helper, "CommVisitor");
		CommunityTerminalPart terminal = SecurityNetwork.build(helper,
				(IPartItem<CommunityTerminalPart>) CommunityContent.item.get(), owner);
		SecurityStationBlockEntity guardStation = station(helper, STATION, owner);
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					terminal.publicConfig().setStack(0, new GenericStack(IRON, 1));
					visitor.getInventory().setItem(9, new ItemStack(Items.DIAMOND, 12));
					var menu = new CommunityTests.TestMenu(visitor, terminal);
					int diamondSlot = findSlot(menu, Items.DIAMOND);
					check(helper, diamondSlot >= 0, "visitor diamond slot not found in menu");
					menu.quickMoveStack(visitor, diamondSlot);
					check(helper, stored(helper, terminal, DIAMOND) == 12,
							"shift-clicking non-public diamond deposited " + stored(helper, terminal, DIAMOND));
					check(helper, visitor.getInventory().countItem(Items.DIAMOND) == 0,
							"visitor still kept " + visitor.getInventory().countItem(Items.DIAMOND) + " diamonds");
					var lines = terminal.logLines();
					check(helper, lines.size() == 1 && lines.getFirst().action() == LogEntry.Action.INSERT
							&& lines.getFirst().amount() == 12 && lines.getFirst().key().equals(DIAMOND),
							"shift-click deposit not logged: " + lines);

					// During lockdown, shift-clicking must be refused.
					guardStation.setLockdown(true);
					visitor.getInventory().setItem(9, new ItemStack(Items.DIAMOND, 4));
					menu.quickMoveStack(visitor, diamondSlot);
					check(helper, stored(helper, terminal, DIAMOND) == 12,
							"locked-down Community Terminal accepted shift-click deposit");
					check(helper, visitor.getInventory().countItem(Items.DIAMOND) == 4,
							"locked-down deposit lost visitor diamonds");
				})
				.thenSucceed();
	}

	/**
	 * DOCUMENTATION.md: with two Security Stations, the first guards and the second stands by.
	 * When the first is removed, the standby station must cut the next stranger's device instead
	 * of admitting it.
	 */
	static void standbyStationPromotionCutsStranger(GameTestHelper helper) {
		ItemTerminalPart terminal = SecurityNetwork.build(helper, AEParts.TERMINAL.get());
		ServerPlayer owner = player(helper, "StandbyOwner");
		ServerPlayer stranger = player(helper, "StandbyStranger");
		BlockPos standbyPos = CABLE.above();
		SecurityStationBlockEntity primary = station(helper, STATION, owner);
		SecurityStationBlockEntity[] standby = new SecurityStationBlockEntity[1];
		IPart[] strangerCable = new IPart[1];

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					standby[0] = station(helper, standbyPos, owner);
				})
				.thenIdle(5)
				.thenExecute(() -> {
					NetworkGuard guard = NetworkGuard.of(grid(helper, terminal));
					check(helper, guard.station() == primary, "primary station not guarding");
					check(helper, standby[0].status() == SecurityStationBlockEntity.Status.STANDBY,
							"second station not in STANDBY: " + standby[0].status());
					helper.setBlock(STATION, Blocks.AIR);
				})
				.thenIdle(5)
				.thenExecute(() -> {
					NetworkGuard guard = NetworkGuard.of(grid(helper, terminal));
					check(helper, guard.station() == standby[0], "standby station did not take over");
					strangerCable[0] = SecurityNetwork.cable(helper, CABLE.south(), stranger);
				})
				.thenIdle(5)
				.thenExecute(() -> {
					IGridNode node = strangerCable[0].getGridNode();
					check(helper, node != null && node.getGrid() != grid(helper, terminal),
							"promoted standby station admitted stranger's cable");
					check(helper, node.getConnections().isEmpty(),
							"stranger's cable kept connection to promoted network");
				})
				.thenSucceed();
	}

	/**
	 * Encrypted Storage Cell in a Drive must update AE2's cached inventory and Drive LED state
	 * both when it binds/unlocks on a guarded network and when the Security Station is removed.
	 */
	static void encryptedCellCacheAndStatusSync(GameTestHelper helper) {
		ServerPlayer owner = player(helper, "CellOwner");
		ItemTerminalPart terminal = SecurityNetwork.build(helper, AEParts.TERMINAL.get());
		station(helper, STATION, owner);
		DriveBlockEntity drive = DriveBlockEntity.class.cast(helper.getBlockEntity(DRIVE));

		long[] updatesBefore = new long[1];

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					updatesBefore[0] = CellBinder.displayUpdates();
					drive.getInternalInventory().setItemDirect(1, EncryptedCellTests.sealedWithIron(100));
				})
				.thenIdle(5)
				.thenExecute(() -> {
					long cached = grid(helper, terminal).getStorageService().getCachedInventory().get(IRON);
					check(helper, cached == 100,
							"cached network inventory after encrypted cell bind was " + cached + " (expected 100)");
					check(helper, drive.getCellStatus(1) == CellState.NOT_EMPTY,
							"drive LED after unlock was " + drive.getCellStatus(1));
					check(helper, CellBinder.displayUpdates() > updatesBefore[0],
							"drive display/storage was not refreshed after encrypted cell unlocked");
					updatesBefore[0] = CellBinder.displayUpdates();
					helper.setBlock(STATION, Blocks.AIR);
				})
				.thenIdle(5)
				.thenExecute(() -> {
					long cached = grid(helper, terminal).getStorageService().getCachedInventory().get(IRON);
					check(helper, cached == 0,
							"cached network inventory still showed " + cached + " ghost iron after station break");
					check(helper, drive.getCellStatus(1) == CellState.FULL,
							"drive LED stayed " + drive.getCellStatus(1) + " after station break");
					check(helper, CellBinder.displayUpdates() > updatesBefore[0],
							"drive display/storage was not refreshed after Security Station broke");
				})
				.thenSucceed();
	}

	private static int findSlot(CommunityTests.TestMenu menu, net.minecraft.world.item.Item item) {
		for (int i = 0; i < menu.slots.size(); i++) {
			Slot slot = menu.slots.get(i);
			if (slot.getItem().is(item)) {
				return i;
			}
		}
		return -1;
	}
}
