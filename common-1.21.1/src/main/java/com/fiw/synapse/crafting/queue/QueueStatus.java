package com.fiw.synapse.crafting.queue;

import net.minecraft.network.chat.Component;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.AmountFormat;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;

/** The status lines of the Crafting Queue, built on the server and translated by the client. */
final class QueueStatus {
	private static final String KEY = "gui.applied_synapse.crafting_queue.status.";

	private QueueStatus() {
	}

	static Component of(String name, Object... args) {
		return Component.translatable(KEY + name, args);
	}

	/** The reason of a job that lacks ingredients: the one it lacks most of, and how many other kinds. */
	static Component missing(KeyCounter missing) {
		GenericStack most = null;
		for (var entry : missing) {
			if (most == null || units(entry.getKey(), entry.getLongValue()) > units(most.what(), most.amount())) {
				most = new GenericStack(entry.getKey(), entry.getLongValue());
			}
		}
		return most == null ? of("reason.missing") : missing(most, missing.size() - 1);
	}

	static Component missing(GenericStack most, int others) {
		String amount = most.what().formatAmount(most.amount(), AmountFormat.FULL);
		return others == 0 ? of("reason.missing_one", amount, most.what().getDisplayName())
				: of("reason.missing_more", amount, most.what().getDisplayName(), others);
	}

	private static long units(AEKey key, long amount) {
		return amount / Math.max(1, key.getAmountPerUnit());
	}

	/** A line about one job: the item name, the amount, then {@code args}. */
	static Component job(String name, QueuedCraft job, Object... args) {
		Object[] all = new Object[args.length + 2];
		all[0] = job.what().getDisplayName();
		all[1] = job.what().formatAmount(job.amount(), AmountFormat.FULL);
		System.arraycopy(args, 0, all, 2, args.length);
		return of(name, all);
	}
}
