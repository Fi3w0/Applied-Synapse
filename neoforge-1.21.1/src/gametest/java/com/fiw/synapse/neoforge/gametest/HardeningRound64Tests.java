package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.RingRig.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import com.fiw.synapse.ring.RingActionPayload;
import com.fiw.synapse.ring.RingActionPayload.Action;
import com.fiw.synapse.ring.RingService;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;

import appeng.api.networking.IGrid;
import appeng.api.parts.PartHelper;
import appeng.api.util.AEColor;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEParts;

/** Game tests of round 64: what DOCUMENTATION.md promises and the code did only in part. */
final class HardeningRound64Tests {
	private static final BlockPos LINK = new BlockPos(1, 1, 2);

	private HardeningRound64Tests() {
	}

	/**
	 * A team mark lasts five minutes, also when the network is joined to a larger one or cut from it. AE2
	 * then goes on with another grid, which happens each time a far part of a base loads or unloads.
	 */
	static void marksOutliveRewiring(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		// More devices than the rig has, so that the rig joins this network and not the other way round.
		helper.setBlock(new BlockPos(2, 1, 5), AEBlocks.CREATIVE_ENERGY_CELL.block());
		for (int z = 3; z <= 6; z++) {
			cable(helper, new BlockPos(1, 1, z));
			cable(helper, new BlockPos(0, 1, z));
		}
		Player[] players = new Player[2];
		IGrid[] before = new IGrid[2];
		helper.startSequence().thenIdle(BOOT_TICKS).thenExecute(() -> {
			players[0] = rig.wearer(rig.ring());
			players[1] = rig.wearer(rig.ring());
			before[0] = rig.grid();
			RingActionPayload.of(Action.MARK).apply(players[0]);
			seen(helper, players, 1, "at first");
			cable(helper, LINK);
		}).thenIdle(BOOT_TICKS).thenExecute(() -> {
			before[1] = rig.grid();
			check(helper, before[1] != before[0], "the rig kept its grid, so joining was not tested");
			seen(helper, players, 1, "after joining a larger network");
			helper.destroyBlock(LINK);
		}).thenIdle(BOOT_TICKS).thenExecute(() -> {
			check(helper, rig.grid() != before[1], "the rig kept its grid, so cutting was not tested");
			seen(helper, players, 1, "after being cut off again");
			// Still the same mark: its owner takes it away with the same key.
			RingActionPayload.of(Action.MARK).apply(players[0]);
			seen(helper, players, 0, "after its owner removed it");
			RingService.forget(players[0]);
			RingService.forget(players[1]);
		}).thenSucceed();
	}

	private static void seen(GameTestHelper helper, Player[] players, int expected, String when) {
		for (Player player : players) {
			int marks = RingService.refresh(player).marks().size();
			check(helper, marks == expected, marks + " marks instead of " + expected + " " + when);
		}
	}

	private static void cable(GameTestHelper helper, BlockPos pos) {
		PartHelper.setPart(helper.getLevel(), helper.absolutePos(pos), null, null,
				AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
	}
}
