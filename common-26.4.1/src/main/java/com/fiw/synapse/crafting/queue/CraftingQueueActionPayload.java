package com.fiw.synapse.crafting.queue;

import java.util.Optional;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.codec.EnumCodecs;
import com.fiw.synapse.machine.OpenMenu;
import com.fiw.synapse.machine.PlayerPayload;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;

import appeng.api.stacks.AEKey;

/** Client to server: enqueue, reorder, cancel, clear or refresh the Crafting Queue. */
public record CraftingQueueActionPayload(
		int containerId,
		Op op,
		Optional<AEKey> key,
		long idOrAmount) implements PlayerPayload {

	public static final Type<CraftingQueueActionPayload> TYPE = new Type<>(AppliedSynapse.id("crafting_queue_action"));
	public static final StreamCodec<RegistryFriendlyByteBuf, CraftingQueueActionPayload> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, CraftingQueueActionPayload::containerId,
			EnumCodecs.of(Op.class), CraftingQueueActionPayload::op,
			ByteBufCodecs.optional(AEKey.STREAM_CODEC), CraftingQueueActionPayload::key,
			ByteBufCodecs.VAR_LONG, CraftingQueueActionPayload::idOrAmount,
			CraftingQueueActionPayload::new);

	public enum Op {
		ENQUEUE, CANCEL, MOVE_UP, MOVE_DOWN, CLEAR, REFRESH
	}

	public static CraftingQueueActionPayload enqueue(int containerId, AEKey key, long amount) {
		return new CraftingQueueActionPayload(containerId, Op.ENQUEUE, Optional.of(key), amount);
	}

	public static CraftingQueueActionPayload cancel(int containerId, long jobId) {
		return new CraftingQueueActionPayload(containerId, Op.CANCEL, Optional.empty(), jobId);
	}

	public static CraftingQueueActionPayload moveUp(int containerId, long jobId) {
		return new CraftingQueueActionPayload(containerId, Op.MOVE_UP, Optional.empty(), jobId);
	}

	public static CraftingQueueActionPayload moveDown(int containerId, long jobId) {
		return new CraftingQueueActionPayload(containerId, Op.MOVE_DOWN, Optional.empty(), jobId);
	}

	public static CraftingQueueActionPayload clear(int containerId) {
		return new CraftingQueueActionPayload(containerId, Op.CLEAR, Optional.empty(), 0L);
	}

	public static CraftingQueueActionPayload refresh(int containerId) {
		return new CraftingQueueActionPayload(containerId, Op.REFRESH, Optional.empty(), 0L);
	}

	@Override
	public Type<CraftingQueueActionPayload> type() {
		return TYPE;
	}

	@Override
	public void apply(Player player) {
		CraftingQueueMenu menu = OpenMenu.of(player, CraftingQueueMenu.class, containerId);
		if (menu == null) {
			return;
		}
		switch (op) {
			case ENQUEUE -> key.ifPresent(k -> menu.enqueue(k, idOrAmount));
			case CANCEL -> menu.cancel(idOrAmount);
			case MOVE_UP -> menu.move(idOrAmount, -1);
			case MOVE_DOWN -> menu.move(idOrAmount, 1);
			case CLEAR -> menu.clearQueue();
			case REFRESH -> menu.snapshot().refresh();
		}
	}
}
