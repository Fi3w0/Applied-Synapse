package com.fiw.synapse.fabric.security;

import java.util.List;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.community.CommunityLogMenu;
import com.fiw.synapse.community.CommunitySettingsMenu;
import com.fiw.synapse.community.CommunityTerminalMenu;
import com.fiw.synapse.community.CommunityTerminalPart;
import com.fiw.synapse.encrypted.EncryptCellRecipe;
import com.fiw.synapse.encrypted.EncryptedCellHandler;
import com.fiw.synapse.encrypted.EncryptedCellItem;
import com.fiw.synapse.encrypted.EncryptedContent;
import com.fiw.synapse.fabric.Payloads;
import com.fiw.synapse.fabric.Registers;
import com.fiw.synapse.fabric.SynapseTab;
import com.fiw.synapse.machine.MachineBlock;
import com.fiw.synapse.security.NetworkGuard;
import com.fiw.synapse.security.NetworkGuardService;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.security.SecurityStationBlock;
import com.fiw.synapse.security.SecurityStationBlockEntity;
import com.fiw.synapse.security.StationMenu;
import com.fiw.synapse.security.StationPayloads;


import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.Registry;
import net.minecraft.world.item.crafting.RecipeSerializer;

import appeng.api.networking.GridServices;
import appeng.api.storage.StorageCells;
import appeng.core.definitions.AEItems;

/** Registry entries, packets and events of the Security Station, Community Terminal and Encrypted Storage Cell. */
public final class SecurityRegistration {
	private static final String STATION = "me_security_station";
	private static final String TERMINAL = "community_terminal";
	private static final String CELL = "encrypted_cell";
	/** Hard to blow up, so a guard cannot be removed with TNT. */
	private static final float STATION_RESISTANCE = 1200;
	public static void register() {
		var station = Registers.machine(STATION, SecurityStationBlock::new, SecurityStationBlockEntity::new,
				STATION_RESISTANCE, MachineBlock::light);
		SecurityContent.block = station.block();
		SecurityContent.blockEntity = station.entity();
		SecurityContent.menu = Registers.menu(STATION, StationMenu::new);
		SecurityContent.isMachinePlacer = SecurityRegistration::isMachine;

		CommunityContent.item = Registers.part(TERMINAL, CommunityTerminalPart.class, CommunityTerminalPart::new)::get;
		CommunityContent.menu = Registers.MENUS.register(TERMINAL,
				() -> CommunityTerminalMenu.buildType(AppliedSynapse.id(TERMINAL)));
		CommunityContent.settingsMenu = Registers.MENUS.register(TERMINAL + "_settings",
				() -> CommunitySettingsMenu.buildType(AppliedSynapse.id(TERMINAL + "_settings")));
		CommunityContent.logMenu = Registers.MENUS.register(TERMINAL + "_log",
				() -> CommunityLogMenu.buildType(AppliedSynapse.id(TERMINAL + "_log")));

		var cell = Registers.item(CELL, EncryptedCellItem::new);
		EncryptedContent.item = cell::get;
		SynapseTab.show(cell, () -> List.of(EncryptedCellItem.seal(AEItems.ITEM_CELL_1K.stack())));
		Registry.register(Registry.RECIPE_SERIALIZER, AppliedSynapse.id("encrypt_cell"), EncryptCellRecipe.SERIALIZER);
		GridServices.register(NetworkGuard.class, NetworkGuardService.class);
		Payloads.toClient(StationPayloads.View.class, StationPayloads.View.STREAM_CODEC);
		Payloads.toServer(StationPayloads.Change.class, StationPayloads.Change.STREAM_CODEC);
		Payloads.toServer(StationPayloads.SetLockdown.class, StationPayloads.SetLockdown.STREAM_CODEC);
		StorageCells.addCellHandler(EncryptedCellHandler.INSTANCE);
		SecurityEvents.register();
	}

	/** Machines place blocks as players nobody plays: a class of their own, and not on the server's list. */
	private static boolean isMachine(Player player) {
		return player instanceof ServerPlayer placer && placer.getClass() != ServerPlayer.class
				&& placer.server.getPlayerList().getPlayer(placer.getUUID()) != placer;
	}

	private SecurityRegistration() {
	}
}
