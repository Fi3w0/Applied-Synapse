package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;

import com.glodblock.github.extendedae.common.tileentities.TileWirelessConnector;
import com.glodblock.github.extendedae.common.tileentities.TileWirelessHub;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;

import appeng.core.definitions.AEParts;

/** ExtendedAE's wireless links beside a Security Station. */
final class ExtendedAeLinkTests {
	private static final long FREQUENCY = 4711;

	/** A friend's wireless block, cut off as a stranger's, is linked again once the owner trusts them. */
	static void trustedLinkJoins(GameTestHelper helper, String ownBlock) {
		BlockPos near = SecurityNetwork.CABLE.south();
		BlockPos far = near.south(3);
		var terminal = SecurityNetwork.build(helper, AEParts.TERMINAL.get());
		var friend = SecurityNetwork.player(helper, "Friend");
		var station = SecurityNetwork.station(helper, SecurityNetwork.STATION, SecurityNetwork.player(helper, "Owner"));
		// Each pair needs a frequency of its own: the tests of a suite share one world.
		long frequency = FREQUENCY + ownBlock.length();
		place(helper, near, ownBlock);
		place(helper, far, "wireless_connect");
		LinkRestoreTests.placedBy(helper, far, friend);
		helper.startSequence()
				.thenIdle(SecurityNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					tune(helper, near, frequency);
					tune(helper, far, frequency);
				})
				.thenIdle(10)
				.thenExecute(() -> {
					check(helper, !linked(helper, near, far), "the stranger's block joined");
					LinkRestoreTests.trust(station, friend);
				})
				.thenIdle(10)
				.thenExecute(() -> {
					check(helper, linked(helper, near, far), "the friend's block is still cut off");
					check(helper, LinkRestoreTests.node(helper, near).getGrid() == SecurityNetwork.grid(helper, terminal),
							"the block left the network");
					tune(helper, far, 0);
				})
				.thenIdle(10)
				.thenExecute(() -> check(helper, !linked(helper, near, far), "still linked on another frequency"))
				.thenSucceed();
	}

	private static void place(GameTestHelper helper, BlockPos pos, String id) {
		var block = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath("extendedae", id));
		check(helper, block.isPresent(), "ExtendedAE has no " + id);
		helper.setBlock(pos, block.get());
	}

	private static void tune(GameTestHelper helper, BlockPos pos, long frequency) {
		if (helper.getLevel().getBlockEntity(helper.absolutePos(pos)) instanceof TileWirelessHub hub) {
			hub.setFrequency(frequency, 0);
		} else {
			TileWirelessConnector.class.cast(helper.getBlockEntity(pos)).setFrequency(frequency);
		}
	}

	private static boolean linked(GameTestHelper helper, BlockPos a, BlockPos b) {
		return LinkRestoreTests.node(helper, a).getGrid() == LinkRestoreTests.node(helper, b).getGrid();
	}

	private ExtendedAeLinkTests() {
	}
}
