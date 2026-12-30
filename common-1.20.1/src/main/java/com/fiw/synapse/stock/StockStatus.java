package com.fiw.synapse.stock;

/** What the screen says about the block and its network. */
public enum StockStatus {
	ONLINE, OFFLINE, NO_CHANNEL,
	/** Made or unpacked items wait in the block: the network has no room for them. */
	STORAGE_FULL
}
