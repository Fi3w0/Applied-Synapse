package com.fiw.synapse.clienttest;

import com.fiw.synapse.clienttest.mixin.PanelAccess;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/** Where a machine's screen stands in the window. */
public final class Panel {
	public static int left(AbstractContainerScreen<?> screen) {
		return ((PanelAccess) screen).synapse$left();
	}

	public static int top(AbstractContainerScreen<?> screen) {
		return ((PanelAccess) screen).synapse$top();
	}

	public static int width(AbstractContainerScreen<?> screen) {
		return ((PanelAccess) screen).synapse$width();
	}

	public static int height(AbstractContainerScreen<?> screen) {
		return ((PanelAccess) screen).synapse$height();
	}

	private Panel() {
	}
}
