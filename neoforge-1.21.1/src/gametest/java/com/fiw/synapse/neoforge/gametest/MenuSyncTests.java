package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import com.fiw.synapse.crafting.queue.CraftingQueueBlockEntity;
import com.fiw.synapse.crafting.queue.CraftingQueueContent;
import com.fiw.synapse.crafting.queue.CraftingQueueMenu;
import com.fiw.synapse.crafting.queue.CraftingQueueSyncPayload;
import com.fiw.synapse.p2p.P2PContent;
import com.fiw.synapse.p2p.P2PListPayload;
import com.fiw.synapse.p2p.P2PManagerMenu;
import com.fiw.synapse.terminal.EmitterListPayload;
import com.fiw.synapse.terminal.EmitterTerminalMenu;
import com.fiw.synapse.terminal.EmitterTerminalPart;
import com.fiw.synapse.terminal.TerminalContent;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import appeng.api.parts.IPartItem;
import appeng.api.stacks.AEItemKey;

/** Screens with a list send it when it changes, not again and again while nothing happens. */
final class MenuSyncTests {
	private static final int TICKS = 100;

	static void craftingQueueSendsChanges(GameTestHelper helper) {
		BlockPos pos = new BlockPos(1, 1, 1);
		helper.setBlock(pos, CraftingQueueContent.block.get());
		CraftingQueueBlockEntity queue = CraftingQueueBlockEntity.class.cast(helper.getBlockEntity(pos));
		ServerPlayer player = SecurityNetwork.player(helper, "sync_queue");
		Counter counter = new Counter(player, CraftingQueueSyncPayload.TYPE);
		CraftingQueueMenu menu = new CraftingQueueMenu(1, player.getInventory(), queue);
		idle(helper, menu, counter, 1);
		menu.enqueue(AEItemKey.of(Items.BEDROCK), 1);
		menu.broadcastChanges();
		check(helper, counter.sent == 2, "the refused request was not reported: " + counter.sent);
		idle(helper, menu, counter, 2);
		helper.succeed();
	}

	@SuppressWarnings("unchecked")
	static void emitterTerminalSendsChanges(GameTestHelper helper) {
		EmitterTerminalPart terminal = AutomationNetwork.build(helper,
				(IPartItem<EmitterTerminalPart>) (IPartItem<?>) TerminalContent.emitterTerminal.get());
		helper.runAfterDelay(AutomationNetwork.BOOT_TICKS, () -> {
			ServerPlayer player = SecurityNetwork.player(helper, "sync_emitters");
			Counter counter = new Counter(player, EmitterListPayload.TYPE);
			EmitterTerminalMenu menu = new EmitterTerminalMenu(TerminalContent.emitterMenu.get(), 1,
					player.getInventory(), terminal);
			idle(helper, menu, counter, 1);
			helper.succeed();
		});
	}

	static void p2pManagerSendsChanges(GameTestHelper helper) {
		ServerPlayer player = SecurityNetwork.player(helper, "sync_p2p");
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(P2PContent.managerCard.get()));
		Counter counter = new Counter(player, P2PListPayload.TYPE);
		idle(helper, new P2PManagerMenu(1, player.getInventory()), counter, 1);
		helper.succeed();
	}

	private static void idle(GameTestHelper helper, AbstractContainerMenu menu, Counter counter, int expected) {
		for (int tick = 0; tick < TICKS; tick++) {
			menu.broadcastChanges();
		}
		check(helper, counter.sent == expected, "sent " + counter.sent + " times, expected " + expected);
	}

	/** Takes the player's connection and counts one kind of payload instead of sending anything. */
	private static final class Counter extends ServerGamePacketListenerImpl {
		private final CustomPacketPayload.Type<?> type;
		private int sent;

		private Counter(ServerPlayer player, CustomPacketPayload.Type<?> type) {
			super(player.level().getServer(), new Connection(PacketFlow.SERVERBOUND), player,
					CommonListenerCookie.createInitial(player.getGameProfile(), false));
			this.type = type;
		}

		@Override
		public void send(Packet<?> packet) {
			if (packet instanceof ClientboundCustomPayloadPacket custom && custom.payload().type().equals(type)) {
				sent++;
			}
		}
	}

	private MenuSyncTests() {
	}
}
