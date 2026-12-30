package com.fiw.synapse.fabric;

import java.util.function.Consumer;

import com.fiw.synapse.machine.SynapseMenuBuilder;

import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;

import appeng.menu.AEBaseMenu;

/** Menus that send data along when they open. */
final class Menus {
	static <M extends AEBaseMenu> MenuType<M> type(SynapseMenuBuilder.ClientFactory<M> factory) {
		return new ExtendedScreenHandlerType<>(factory::create);
	}

	static void open(ServerPlayer player, MenuProvider provider, Consumer<FriendlyByteBuf> data) {
		player.openMenu(new ExtendedScreenHandlerFactory() {
			@Override
			public void writeScreenOpeningData(ServerPlayer viewer, FriendlyByteBuf buffer) {
				data.accept(buffer);
			}

			@Override
			public Component getDisplayName() {
				return provider.getDisplayName();
			}

			@Override
			public AbstractContainerMenu createMenu(int id, Inventory inventory, Player viewer) {
				return provider.createMenu(id, inventory, viewer);
			}
		});
	}

	private Menus() {
	}
}
