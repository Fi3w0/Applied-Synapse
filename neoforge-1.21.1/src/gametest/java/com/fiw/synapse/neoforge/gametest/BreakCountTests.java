package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;

import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.community.CommunityTerminalPart;
import com.fiw.synapse.holo.HoloContent;
import com.fiw.synapse.holo.HoloTerminalBlockEntity;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingNetwork;
import com.fiw.synapse.ring.RingSupply;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;

import appeng.api.parts.IPartItem;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;

/** Two bottomless storages on one network: AE2's sum of them wraps below zero, which is not "nothing stored". */
final class BreakCountTests {
	private static final AEItemKey COBBLE = AEItemKey.of(Items.COBBLESTONE);
	private static final AEItemKey ARROW = AEItemKey.of(Items.ARROW);

	static void emitter(GameTestHelper helper) {
		var emitter = EmitterTests.place(helper);
		emitter.getConfig().setStack(0, new GenericStack(COBBLE, 1));
		helper.startSequence()
				.thenIdle(AutomationNetwork.BOOT_TICKS)
				.thenExecute(() -> ListedStorage.mount(AutomationNetwork.grid(helper, emitter), COBBLE,
						Long.MAX_VALUE, Long.MAX_VALUE))
				.thenIdle(5)
				.thenExecute(() -> check(helper, AutomationNetwork.dust(helper) == 15,
						"strength " + AutomationNetwork.dust(helper) + " with bottomless stock"))
				.thenSucceed();
	}

	@SuppressWarnings("unchecked")
	static void communityTerminal(GameTestHelper helper) {
		var owner = SecurityNetwork.player(helper, "Owner");
		CommunityTerminalPart terminal = SecurityNetwork.build(helper,
				(IPartItem<CommunityTerminalPart>) CommunityContent.item.get(), owner);
		helper.startSequence()
				.thenIdle(SecurityNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					terminal.publicConfig().setStack(0, new GenericStack(COBBLE, 1));
					ListedStorage.mount(SecurityNetwork.grid(helper, terminal), COBBLE, Long.MAX_VALUE, Long.MAX_VALUE);
				})
				.thenIdle(5)
				.thenExecute(() -> {
					KeyCounter listed = new KeyCounter();
					terminal.getInventory().getAvailableStacks(listed);
					check(helper, listed.get(COBBLE) == Long.MAX_VALUE, "visitors see " + listed.get(COBBLE));
				})
				.thenSucceed();
	}

	static void ringAndHolo(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		BlockPos pedestal = new BlockPos(0, 1, 1);
		helper.setBlock(pedestal, HoloContent.block.get());
		helper.startSequence().thenIdle(RingRig.BOOT_TICKS)
				.thenExecute(() -> ListedStorage.mount(rig.grid(), ARROW, Long.MAX_VALUE, Long.MAX_VALUE))
				.thenIdle(45)
				.thenExecute(() -> {
					var player = rig.wearer(rig.ring(RingRig.card(RingCard.ARROW_SUPPLY)));
					RingNetwork network = RingNetwork.connect(player);
					check(helper, network.available(ARROW) == Long.MAX_VALUE, "for a bow: " + network.available(ARROW));
					long arrows = RingSupply.scan(network, false).arrows();
					check(helper, arrows == Long.MAX_VALUE, "the ring counts " + arrows + " arrows");
					var holo = HoloTerminalBlockEntity.class.cast(helper.getBlockEntity(pedestal));
					check(helper, holo.preview().contains(ARROW), "the hologram shows " + holo.preview());
				}).thenSucceed();
	}

	private BreakCountTests() {
	}
}
