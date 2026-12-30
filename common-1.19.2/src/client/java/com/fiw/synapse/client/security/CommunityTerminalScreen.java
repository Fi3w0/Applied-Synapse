package com.fiw.synapse.client.security;

import net.minecraft.client.Minecraft;
import com.fiw.synapse.community.CommunityTerminalMenu;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import appeng.client.gui.me.common.MEStorageScreen;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.TabButton;
import appeng.client.gui.Icon;

/** AE2's terminal screen with two extra tabs: the log for everyone, the settings for managers. */
public class CommunityTerminalScreen extends MEStorageScreen<CommunityTerminalMenu> {
	private final TabButton settings;

	public CommunityTerminalScreen(CommunityTerminalMenu menu, Inventory inventory, Component title,
			ScreenStyle style) {
		super(menu, inventory, title, style);
		widgets.add("communityLog", new TabButton(new ItemStack(Items.WRITABLE_BOOK),
				Component.translatable("gui.applied_synapse.community_terminal.log"),
				Minecraft.getInstance().getItemRenderer(), btn -> menu.openLog()));
		settings = new TabButton(Icon.WRENCH, Component.translatable("gui.applied_synapse.community_terminal.settings"),
				Minecraft.getInstance().getItemRenderer(), btn -> menu.openSettings());
		widgets.add("communitySettings", settings);
	}

	@Override
	protected void updateBeforeRender() {
		super.updateBeforeRender();
		settings.visible = menu.mayManage;
	}
}
