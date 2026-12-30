package com.fiw.synapse.neoforge;

import com.fiw.synapse.grid.GridLink;
import com.fiw.synapse.p2p.P2PActionPayload;
import com.fiw.synapse.p2p.P2PContent;
import com.fiw.synapse.p2p.P2PListPayload;
import com.fiw.synapse.p2p.P2PManagerCardItem;
import com.fiw.synapse.p2p.P2PManagerMenu;

import net.neoforged.bus.api.IEventBus;

/** Registry entries and network payloads for the P2P Manager Card. */
final class P2PRegistration {
	private static final String NAME = "p2p_manager_card";

	static void register(IEventBus bus) {
		P2PContent.managerCard = Registers.ITEMS.registerItem(NAME, P2PManagerCardItem::new);
		P2PContent.managerMenu = Registers.menu(NAME, P2PManagerMenu::new);
		P2PContent.binding = Registers.component("p2p_binding", GridLink.CODEC, GridLink.STREAM_CODEC,
				GridLink.NOWHERE);
		Payloads.toServer(bus, P2PActionPayload.TYPE, P2PActionPayload.STREAM_CODEC);
		Payloads.toClient(bus, P2PListPayload.TYPE, P2PListPayload.STREAM_CODEC);
	}

	private P2PRegistration() {
	}
}
