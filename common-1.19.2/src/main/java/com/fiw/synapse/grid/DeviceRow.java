package com.fiw.synapse.grid;

import net.minecraft.world.item.Item;

/** One device in a list that a screen shows: a cable part that players can find and rename. */
public interface DeviceRow {
	PartTarget target();

	Item item();

	/** The name a player gave it, or empty. */
	String customName();

	/** Whether the row has what was typed in the search box. */
	boolean matches(String query);

	/** The name of the device's item, in the language of whoever asks: the player on the client. */
	default String defaultName() {
		return item().getDefaultInstance().getHoverName().getString();
	}

	default String displayName() {
		return customName().isEmpty() ? defaultName() : customName();
	}
}
