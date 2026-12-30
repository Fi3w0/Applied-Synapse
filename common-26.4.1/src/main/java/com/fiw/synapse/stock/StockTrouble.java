package com.fiw.synapse.stock;

/** Why a rule cannot do what its settings ask for. */
public enum StockTrouble {
	NONE,
	/** There is too much, and no inventory beside the block takes it. */
	NO_INVENTORY,
	/** There is too little, and the network has no pattern for the item. */
	NO_PATTERN,
	/** There is a pattern, but nothing to run it with right now. */
	CANNOT_CRAFT,
	/** Two storages show the same inventory, so nobody can tell how much there is. */
	COUNTED_TWICE
}
