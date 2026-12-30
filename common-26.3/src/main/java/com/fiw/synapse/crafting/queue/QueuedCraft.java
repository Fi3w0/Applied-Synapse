package com.fiw.synapse.crafting.queue;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.fiw.synapse.codec.SavedKeys;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;

/**
 * One waiting crafting request held by the ME Crafting Queue block.
 *
 * @param player who asked for it, for the craft history; the screen is not told
 */
public record QueuedCraft(long id, GenericStack stack, long estimatedBytes, Optional<UUID> player) {
	public static final Codec<QueuedCraft> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.LONG.fieldOf("id").forGetter(QueuedCraft::id),
			SavedKeys.STACK.fieldOf("stack").forGetter(QueuedCraft::stack),
			Codec.LONG.optionalFieldOf("bytes", 0L).forGetter(QueuedCraft::estimatedBytes),
			UUIDUtil.CODEC.optionalFieldOf("player").forGetter(QueuedCraft::player))
			.apply(instance, QueuedCraft::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, QueuedCraft> STREAM_CODEC = StreamCodec.of(
			(buf, job) -> {
				buf.writeVarLong(job.id);
				GenericStack.writeBuffer(job.stack, buf);
				buf.writeVarLong(job.estimatedBytes);
			},
			buf -> new QueuedCraft(buf.readVarLong(), GenericStack.readBuffer(buf), buf.readVarLong(), Optional.empty()));

	public AEKey what() {
		return stack.what();
	}

	public long amount() {
		return stack.amount();
	}

	public QueuedCraft withEstimatedBytes(long bytes) {
		return new QueuedCraft(id, stack, Math.max(0L, bytes), player);
	}

	public QueuedCraft withId(long newId) {
		return new QueuedCraft(newId, stack, estimatedBytes, player);
	}

	/** Where the job is in the queue, or -1. */
	static int indexOf(List<QueuedCraft> queue, long id) {
		for (int i = 0; i < queue.size(); i++) {
			if (queue.get(i).id == id) {
				return i;
			}
		}
		return -1;
	}
}
