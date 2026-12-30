package com.fiw.synapse.security;

import org.jetbrains.annotations.Nullable;

import appeng.api.networking.IGridNode;

/**
 * A menu of this mod that is not built on AE2's menus but belongs to a network device, such as
 * the Stock Keeper. {@link MenuGuard} treats it like an AE2 screen: it follows the trust list
 * and lockdown, and is closed when its viewer loses access.
 */
public interface GuardedMenu {
	/** The node of the device behind the menu, or null on the client or when it has none. */
	@Nullable
	IGridNode guardNode();
}
