package com.fiw.synapse.neoforge.gametest;

import net.minecraft.network.chat.Component;

import appeng.api.networking.IGrid;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;

/**
 * Storage that lists an amount and gives nothing out, as an AE2 Storage Bus set to show items it
 * cannot extract does.
 */
final class ListedStorage implements MEStorage {
	private final AEKey key;
	private final long amount;

	private ListedStorage(AEKey key, long amount) {
		this.key = key;
		this.amount = amount;
	}

	/** Adds storages like this one to a network. */
	static void mount(IGrid grid, AEKey key, long... amounts) {
		grid.getStorageService().addGlobalStorageProvider(mounts -> {
			for (long amount : amounts) {
				mounts.mount(new ListedStorage(key, amount));
			}
		});
	}

	@Override
	public void getAvailableStacks(KeyCounter out) {
		out.add(key, amount);
	}

	@Override
	public Component getDescription() {
		return Component.literal("Listed only");
	}
}
