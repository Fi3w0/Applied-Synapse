package com.fiw.synapse.forge;

import com.fiw.synapse.p2p.P2PActionPayload;
import com.fiw.synapse.p2p.P2PContent;
import com.fiw.synapse.p2p.P2PListPayload;
import com.fiw.synapse.p2p.P2PManagerCardItem;
import com.fiw.synapse.p2p.P2PManagerMenu;

import net.minecraftforge.eventbus.api.IEventBus;

/** Registry entries and network payloads for the P2P Manager Card. */
final class P2PRegistration {
	private static final String NAME = "p2p_manager_card";

	static void register(IEventBus bus) {
		P2PContent.managerCard = Registers.item(NAME, P2PManagerCardItem::new);
		P2PContent.managerMenu = Registers.menu(NAME, P2PManagerMenu::new);
		Payloads.toServer(P2PActionPayload.class, P2PActionPayload.STREAM_CODEC);
		Payloads.toClient(P2PListPayload.class, P2PListPayload.STREAM_CODEC);
	}

	private P2PRegistration() {
	}
}
