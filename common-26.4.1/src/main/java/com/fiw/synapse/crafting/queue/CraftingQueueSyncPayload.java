package com.fiw.synapse.crafting.queue;

import java.util.List;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.core.queue.CraftingQueueRules;
import com.fiw.synapse.machine.OpenMenu;
import com.fiw.synapse.machine.PlayerPayload;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;

import appeng.api.stacks.AEKey;

/** Server to client: live crafting queue snapshot, CPU counts and network craftables. */
public record CraftingQueueSyncPayload(
		int containerId,
		boolean online,
		int busyCpus,
		int totalCpus,
		Component lastStatus,
		boolean lastError,
		List<AEKey> craftables,
		List<QueuedCraft> queue) implements PlayerPayload {

	public static final Type<CraftingQueueSyncPayload> TYPE = new Type<>(AppliedSynapse.id("crafting_queue_sync"));
	public static final StreamCodec<RegistryFriendlyByteBuf, CraftingQueueSyncPayload> STREAM_CODEC = StreamCodec.of(
			CraftingQueueSyncPayload::write, CraftingQueueSyncPayload::read);

	private static final StreamCodec<RegistryFriendlyByteBuf, List<AEKey>> KEY_LIST = AEKey.STREAM_CODEC
			.apply(ByteBufCodecs.list(CraftingQueueRules.MAX_LISTED));
	private static final StreamCodec<RegistryFriendlyByteBuf, List<QueuedCraft>> JOB_LIST = QueuedCraft.STREAM_CODEC
			.apply(ByteBufCodecs.list(CraftingQueueRules.LONGEST_QUEUE));

	static CraftingQueueSyncPayload empty(int containerId) {
		return new CraftingQueueSyncPayload(containerId, false, 0, 0, Component.empty(), false, List.of(), List.of());
	}

	@Override
	public void apply(Player player) {
		CraftingQueueMenu menu = OpenMenu.shown(player, CraftingQueueMenu.class, containerId);
		if (menu != null) {
			menu.snapshot().receive(this);
		}
	}

	@Override
	public Type<CraftingQueueSyncPayload> type() {
		return TYPE;
	}

	private static void write(RegistryFriendlyByteBuf buf, CraftingQueueSyncPayload p) {
		buf.writeVarInt(p.containerId);
		buf.writeBoolean(p.online);
		buf.writeVarInt(p.busyCpus);
		buf.writeVarInt(p.totalCpus);
		ComponentSerialization.STREAM_CODEC.encode(buf, p.lastStatus);
		buf.writeBoolean(p.lastError);
		KEY_LIST.encode(buf, p.craftables);
		JOB_LIST.encode(buf, p.queue);
	}

	private static CraftingQueueSyncPayload read(RegistryFriendlyByteBuf buf) {
		int containerId = buf.readVarInt();
		boolean online = buf.readBoolean();
		int busyCpus = buf.readVarInt();
		int totalCpus = buf.readVarInt();
		Component lastStatus = ComponentSerialization.STREAM_CODEC.decode(buf);
		boolean lastError = buf.readBoolean();
		List<AEKey> craftables = KEY_LIST.decode(buf);
		List<QueuedCraft> queue = JOB_LIST.decode(buf);
		return new CraftingQueueSyncPayload(containerId, online, busyCpus, totalCpus, lastStatus, lastError,
				craftables, queue);
	}
}
