package com.fiw.synapse.neoforge.gametest;

import net.minecraft.network.chat.Component;

import appeng.api.networking.IGrid;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;

/** Empty storage that counts how often AE2 lists the network it is mounted on. */
final class Listings implements MEStorage {
	int count;

	static Listings on(IGrid grid) {
		Listings listings = new Listings();
		grid.getStorageService().addGlobalStorageProvider(mounts -> mounts.mount(listings));
		return listings;
	}

	@Override
	public void getAvailableStacks(KeyCounter out) {
		count++;
	}

	@Override
	public Component getDescription() {
		return Component.literal("counting storage");
	}
}
