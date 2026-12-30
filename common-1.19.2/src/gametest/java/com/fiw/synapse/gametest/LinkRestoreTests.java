package com.fiw.synapse.gametest;

import static com.fiw.synapse.gametest.AutomationNetwork.check;
import static com.fiw.synapse.gametest.SecurityNetwork.BOOT_TICKS;
import static com.fiw.synapse.gametest.SecurityNetwork.CABLE;
import static com.fiw.synapse.gametest.SecurityNetwork.STATION;
import static com.fiw.synapse.gametest.SecurityNetwork.grid;
import static com.fiw.synapse.gametest.SecurityNetwork.player;
import static com.fiw.synapse.gametest.SecurityNetwork.station;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.core.admin.FeatureId;
import com.fiw.synapse.security.SecurityStationBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

import appeng.api.inventories.InternalInventory;
import appeng.api.networking.IGridNode;
import appeng.api.parts.IPart;
import appeng.api.parts.PartHelper;
import appeng.blockentity.qnb.QuantumBridgeBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.me.helpers.IGridConnectedBlockEntity;

/** A link the Security Station cut is back once nothing is against it any more. */
final class LinkRestoreTests {
	private static final int SETTLE_TICKS = 5;

	/** A friend's cable joins when the owner trusts them, another stranger's beside it stays out. */
	static void trustedCableJoins(GameTestHelper helper) {
		var terminal = SecurityNetwork.build(helper, AEParts.TERMINAL.asItem());
		var friend = player(helper, "Friend");
		var stranger = player(helper, "Stranger");
		SecurityStationBlockEntity station = station(helper, STATION, player(helper, "Owner"));
		IPart[] placed = new IPart[2];
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					placed[0] = SecurityNetwork.cable(helper, CABLE.south(), friend);
					placed[1] = SecurityNetwork.cable(helper, CABLE.above(), stranger);
				})
				.thenIdle(SETTLE_TICKS)
				.thenExecute(() -> {
					check(helper, !together(placed[0], terminal), "the cable joined before it was trusted");
					trust(station, friend);
				})
				.thenIdle(SETTLE_TICKS)
				.thenExecute(() -> {
					check(helper, together(placed[0], terminal), "the friend's cable is still cut off");
					check(helper, !together(placed[1], terminal), "the stranger's cable joined too");
				})
				.thenSucceed();
	}

	/** A part of a friend on a cable of the network hangs on a link of another kind. */
	static void trustedPartJoins(GameTestHelper helper) {
		var terminal = SecurityNetwork.build(helper, AEParts.TERMINAL.asItem());
		var friend = player(helper, "Friend");
		SecurityStationBlockEntity station = station(helper, STATION, player(helper, "Owner"));
		IPart[] placed = new IPart[1];
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> placed[0] = PartHelper.setPart(helper.getLevel(), helper.absolutePos(CABLE),
						Direction.UP, friend, AEParts.TERMINAL.asItem()))
				.thenIdle(SETTLE_TICKS)
				.thenExecute(() -> {
					check(helper, !together(placed[0], terminal), "the part joined before it was trusted");
					trust(station, friend);
				})
				.thenIdle(SETTLE_TICKS)
				.thenExecute(() -> check(helper, together(placed[0], terminal), "the friend's part is still cut off"))
				.thenSucceed();
	}

	/** Without its station the network is open again, for what stood beside it too. */
	static void brokenStationLetsCablesJoin(GameTestHelper helper) {
		var terminal = SecurityNetwork.build(helper, AEParts.TERMINAL.asItem());
		station(helper, STATION, player(helper, "Owner"));
		IPart[] placed = new IPart[1];
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> placed[0] = SecurityNetwork.cable(helper, CABLE.south(), player(helper, "Stranger")))
				.thenIdle(SETTLE_TICKS)
				.thenExecute(() -> {
					check(helper, !together(placed[0], terminal), "the stranger's cable joined");
					helper.setBlock(STATION, Blocks.AIR);
				})
				.thenIdle(SETTLE_TICKS)
				.thenExecute(() -> check(helper, together(placed[0], terminal), "still cut without a station"))
				.thenSucceed();
	}

	/** The same when an admin switches the station off. Runs in a suite of its own, since switches are global. */
	static void switchedOffStationLetsCablesJoin(GameTestHelper helper) {
		var terminal = SecurityNetwork.build(helper, AEParts.TERMINAL.asItem());
		station(helper, STATION, player(helper, "Owner"));
		String station = FeatureId.ME_SECURITY_STATION.id();
		IPart[] placed = new IPart[1];
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> placed[0] = SecurityNetwork.cable(helper, CABLE.south(), player(helper, "Stranger")))
				.thenIdle(SETTLE_TICKS)
				.thenExecute(() -> {
					check(helper, !together(placed[0], terminal), "the stranger's cable joined");
					FeatureToggleManager.setEnabled(station, false);
				})
				.thenIdle(SETTLE_TICKS)
				.thenExecute(() -> {
					boolean joined = together(placed[0], terminal);
					FeatureToggleManager.setEnabled(station, true);
					check(helper, joined, "still cut by a station that is switched off");
				})
				.thenIdle(SETTLE_TICKS)
				.thenExecute(() -> check(helper, !together(placed[0], terminal), "not cut by the station switched on again"))
				.thenSucceed();
	}

	/** Trust goes one way: the friend's own guarded network stays apart until its owner agrees. */
	static void bothStationsHaveToAgree(GameTestHelper helper) {
		var terminal = SecurityNetwork.build(helper, AEParts.TERMINAL.asItem());
		var owner = player(helper, "Owner");
		var friend = player(helper, "Friend");
		SecurityStationBlockEntity station = station(helper, STATION, owner);
		SecurityStationBlockEntity[] other = new SecurityStationBlockEntity[1];
		IPart[] placed = new IPart[2];
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					// Placed by the owner, so that the friend's station has something to refuse.
					placed[1] = SecurityNetwork.cable(helper, CABLE.above(), owner);
					BlockPos far = CABLE.above(3);
					placed[0] = SecurityNetwork.cable(helper, far, friend);
					other[0] = station(helper, far.above(), friend);
				})
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> SecurityNetwork.cable(helper, CABLE.above(2), friend))
				.thenIdle(SETTLE_TICKS)
				.thenExecute(() -> {
					check(helper, !together(placed[0], terminal), "the two networks joined");
					trust(station, friend);
				})
				.thenIdle(SETTLE_TICKS)
				.thenExecute(() -> {
					check(helper, !together(placed[0], terminal), "the friend's network was opened without asking");
					trust(other[0], owner);
				})
				.thenIdle(SETTLE_TICKS)
				.thenExecute(() -> check(helper, together(placed[0], terminal), "still apart though both agree"))
				.thenSucceed();
	}

	/** AE2's Quantum Bridge goes on believing in the link that was cut. */
	static void trustedQuantumBridgeJoins(GameTestHelper helper) {
		BlockPos near = new BlockPos(2, 2, 3);
		BlockPos far = new BlockPos(2, 2, 6);
		var terminal = SecurityNetwork.build(helper, AEParts.TERMINAL.asItem());
		var friend = player(helper, "Friend");
		SecurityStationBlockEntity station = station(helper, STATION, player(helper, "Owner"));
		// Below the bridge's middle, where its ring takes a cable.
		SecurityNetwork.cable(helper, new BlockPos(2, 1, 2), null);
		bridge(helper, near, null);
		bridge(helper, far, friend);
		// AE2 12 links two bridges only when both have power of their own.
		BlockPos cell = far.offset(0, -1, 1);
		helper.setBlock(cell, AEBlocks.CREATIVE_ENERGY_CELL.block());
		placedBy(helper, cell, friend);
		ItemStack pair = AEItems.QUANTUM_ENTANGLED_SINGULARITY.stack(1);
		TestCompat.entangle(pair);
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					check(helper, node(helper, near).getGrid() == grid(helper, terminal), "the bridge is not on the network");
					link(helper, near).setItemDirect(0, pair.copy());
					link(helper, far).setItemDirect(0, pair.copy());
				})
				.thenIdle(SETTLE_TICKS)
				.thenExecute(() -> {
					check(helper, node(helper, far).getGrid() != grid(helper, terminal), "the stranger's bridge joined");
					trust(station, friend);
				})
				.thenIdle(SETTLE_TICKS)
				.thenExecute(() -> {
					check(helper, node(helper, far).getGrid() == grid(helper, terminal), "the friend's bridge is still cut off");
					link(helper, far).setItemDirect(0, ItemStack.EMPTY);
				})
				.thenIdle(SETTLE_TICKS)
				.thenExecute(() -> check(helper, node(helper, far).getGrid() != grid(helper, terminal),
						"the bridge stays linked without its singularity"))
				.thenSucceed();
	}

	/** Whether two parts are on one network. */
	static boolean together(IPart a, IPart b) {
		return a.getGridNode().getGrid() == b.getGridNode().getGrid();
	}

	static void trust(SecurityStationBlockEntity station, Player player) {
		station.addTrusted(player.getUUID(), player.getGameProfile().getName());
	}

	/** The network device in a block, placed by {@code placer} from here on. */
	static void placedBy(GameTestHelper helper, BlockPos pos, Player placer) {
		device(helper, pos).getMainNode().setOwningPlayer(placer);
	}

	static IGridNode node(GameTestHelper helper, BlockPos pos) {
		return device(helper, pos).getMainNode().getNode();
	}

	private static IGridConnectedBlockEntity device(GameTestHelper helper, BlockPos pos) {
		return (IGridConnectedBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
	}

	private static void bridge(GameTestHelper helper, BlockPos center, Player placer) {
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-1, -1, 0), center.offset(1, 1, 0))) {
			helper.setBlock(pos, pos.equals(center) ? AEBlocks.QUANTUM_LINK.block() : AEBlocks.QUANTUM_RING.block());
			if (placer != null) {
				placedBy(helper, pos, placer);
			}
		}
	}

	private static InternalInventory link(GameTestHelper helper, BlockPos center) {
		return QuantumBridgeBlockEntity.class.cast(TestCompat.at(helper, center)).getInternalInventory();
	}

	private LinkRestoreTests() {
	}
}
