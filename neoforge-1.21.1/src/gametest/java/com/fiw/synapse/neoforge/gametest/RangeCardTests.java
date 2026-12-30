package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;

import com.fiw.synapse.ring.RingLink;
import com.fiw.synapse.ring.RingStatus;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import appeng.blockentity.networking.WirelessAccessPointBlockEntity;

/** Tests next to AE Infinity Booster, whose cards stretch the range of an access point for terminals. */
final class RangeCardTests {
	/** A ring reaches as far as a terminal does with the card, and no further without it. */
	static void ringReachesAsFarAsATerminal(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.startSequence()
				.thenIdle(RingRig.BOOT_TICKS)
				.thenExecute(() -> {
					ItemStack ring = rig.ring();
					var player = rig.wearer(ring);
					check(helper, RingLink.check(player, ring).online(), "offline beside the access point");
					player.setPos(player.getX() + 1000, player.getY(), player.getZ());
					check(helper, RingLink.check(player, ring).status() == RingStatus.OUT_OF_RANGE, "online without a card");
					install(helper, "infinity_card");
					check(helper, RingLink.check(player, ring).online(), "the infinity card does nothing for the ring");
					var nether = SecurityNetwork.player(helper, "NetherRing");
					nether.setServerLevel(helper.getLevel().getServer().getLevel(Level.NETHER));
					check(helper, !RingLink.check(nether, ring).online(), "the infinity card reaches another dimension");
					install(helper, "dimension_card");
					check(helper, RingLink.check(nether, ring).online(), "the dimension card does nothing for the ring");
				})
				.thenSucceed();
	}

	private static void install(GameTestHelper helper, String card) {
		var item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath("aeinfinitybooster", card));
		check(helper, item.isPresent(), "there is no " + card);
		WirelessAccessPointBlockEntity.class.cast(helper.getBlockEntity(RingRig.ACCESS_POINT)).getInternalInventory()
				.setItemDirect(0, new ItemStack(item.get()));
	}

	private RangeCardTests() {
	}
}
