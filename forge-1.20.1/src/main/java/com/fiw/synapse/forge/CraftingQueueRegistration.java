package com.fiw.synapse.forge;

import com.fiw.synapse.crafting.queue.CraftingQueueActionPayload;
import com.fiw.synapse.crafting.queue.CraftingQueueBlock;
import com.fiw.synapse.crafting.queue.CraftingQueueBlockEntity;
import com.fiw.synapse.crafting.queue.CraftingQueueContent;
import com.fiw.synapse.crafting.queue.CraftingQueueMenu;
import com.fiw.synapse.crafting.queue.CraftingQueueSyncPayload;

import net.minecraftforge.eventbus.api.IEventBus;

/** Registry entries and packets for the ME Crafting Queue block. */
final class CraftingQueueRegistration {
	private static final String NAME = "me_crafting_queue";

	static void register(IEventBus bus) {
		var machine = Registers.machine(NAME, CraftingQueueBlock::new, CraftingQueueBlockEntity::new);
		CraftingQueueContent.block = machine.block();
		CraftingQueueContent.blockEntity = machine.entity();
		CraftingQueueContent.menu = Registers.menu(NAME, CraftingQueueMenu::new);
		Payloads.toServer(CraftingQueueActionPayload.class, CraftingQueueActionPayload.STREAM_CODEC);
		Payloads.toClient(CraftingQueueSyncPayload.class, CraftingQueueSyncPayload.STREAM_CODEC);
	}

	private CraftingQueueRegistration() {
	}
}
