package com.fiw.synapse.gametest;

import static com.fiw.synapse.gametest.RingRig.BOOT_TICKS;
import static com.fiw.synapse.gametest.RingRig.card;
import static com.fiw.synapse.gametest.StockKeeperTests.check;

import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingActionPayload;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingLink;
import com.fiw.synapse.ring.RingStatus;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.misc.SecurityStationBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.block.IOwnerAwareBlockEntity;
import appeng.menu.SlotSemantics;
import appeng.menu.implementations.SecurityStationMenu;

/** The ring beside a real ME Security Terminal of AE2, which links it here and guards the network. */
final class RingTerminalLinkTests {
	private static final BlockPos TERMINAL = new BlockPos(1, 1, 2);

	/** Linked through the terminal's own screen; works for the owner; a stranger loses and takes nothing. */
	static void securityTerminal(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		Player owner = rig.wearer(ItemStack.EMPTY);
		helper.setBlock(TERMINAL, AEBlocks.SECURITY_STATION.block());
		IOwnerAwareBlockEntity.class.cast(TestCompat.at(helper, TERMINAL)).setOwner(owner);
		helper.startSequence().thenIdle(BOOT_TICKS).thenExecute(() -> {
			SecurityStationBlockEntity terminal = SecurityStationBlockEntity.class.cast(TestCompat.at(helper, TERMINAL));
			check(helper, terminal.isSecurityEnabled(), "the terminal does not guard");
			ItemStack ring = new ItemStack(RingContent.ring.get());
			((MeRingItem) ring.getItem()).injectAEPower(ring, Double.MAX_VALUE, Actionable.MODULATE);
			check(helper, MeRingItem.cards(ring).addItems(new ItemStack(card(RingCard.QUICK_DEPOSIT))).isEmpty(), "card refused");

			var menu = new SecurityStationMenu(1, owner.getInventory(), terminal);
			var in = menu.getSlots(SlotSemantics.MACHINE_INPUT).get(0);
			var out = menu.getSlots(SlotSemantics.MACHINE_OUTPUT).get(0);
			check(helper, in.mayPlace(ring), "the terminal does not take the ring");
			in.set(ring);
			ItemStack linked = out.getItem().copy();
			check(helper, linked.is(RingContent.ring.get()) && RingLink.isLinked(linked), "not linked: " + linked);
			out.set(ItemStack.EMPTY);

			RingContent.slot.set(owner, linked);
			check(helper, RingLink.check(owner, linked).status() == RingStatus.ONLINE,
					"the owner is " + RingLink.check(owner, linked).status());
			deposit(owner);
			check(helper, rig.stored(Items.COBBLESTONE) == 30 && owner.getInventory().getItem(20).isEmpty(),
					"the owner stored " + rig.stored(Items.COBBLESTONE));

			// AE2 lets everybody in until a blank card says what players without a card may do.
			long taken = terminal.getInventory().insert(AEItemKey.of(AEItems.BIOMETRIC_CARD), 1, Actionable.MODULATE,
					IActionSource.ofPlayer(owner));
			check(helper, taken == 1, "the terminal refused the blank card");
			Player stranger = rig.wearer(linked.copy());
			deposit(stranger);
			check(helper, rig.stored(Items.COBBLESTONE) == 30, "a stranger stored " + rig.stored(Items.COBBLESTONE));
			check(helper, stranger.getInventory().getItem(20).getCount() == 30,
					"a stranger lost items: " + stranger.getInventory().getItem(20));

			helper.setBlock(TERMINAL, Blocks.AIR);
			check(helper, RingLink.check(owner, linked).status() == RingStatus.NO_NETWORK,
					"with the terminal gone: " + RingLink.check(owner, linked).status());
		}).thenSucceed();
	}

	private static void deposit(Player player) {
		player.getInventory().setItem(20, new ItemStack(Items.COBBLESTONE, 30));
		RingActionPayload.of(RingActionPayload.Action.QUICK_DEPOSIT).apply(player);
	}

	private RingTerminalLinkTests() {
	}
}
