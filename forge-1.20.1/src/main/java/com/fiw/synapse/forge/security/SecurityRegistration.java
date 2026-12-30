package com.fiw.synapse.forge.security;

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
import com.fiw.synapse.forge.Payloads;
import com.fiw.synapse.forge.Registers;
import com.fiw.synapse.forge.SynapseTab;
import com.fiw.synapse.machine.MachineBlock;
import com.fiw.synapse.security.NetworkGuard;
import com.fiw.synapse.security.NetworkGuardService;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.security.SecurityStationBlock;
import com.fiw.synapse.security.SecurityStationBlockEntity;
import com.fiw.synapse.security.StationMenu;
import com.fiw.synapse.security.StationPayloads;

import net.minecraft.world.item.crafting.RecipeSerializer;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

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
	private static final DeferredRegister<RecipeSerializer<?>> RECIPES = DeferredRegister
			.create(ForgeRegistries.RECIPE_SERIALIZERS, AppliedSynapse.MOD_ID);

	public static void register(IEventBus bus) {
		var station = Registers.machine(STATION, SecurityStationBlock::new, SecurityStationBlockEntity::new,
				STATION_RESISTANCE, MachineBlock::light);
		SecurityContent.block = station.block();
		SecurityContent.blockEntity = station.entity();
		SecurityContent.menu = Registers.menu(STATION, StationMenu::new);
		SecurityContent.isMachinePlacer = player -> player instanceof FakePlayer;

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
		RECIPES.register("encrypt_cell", () -> EncryptCellRecipe.SERIALIZER);
		RECIPES.register(bus);
		GridServices.register(NetworkGuard.class, NetworkGuardService.class);
		Payloads.toClient(StationPayloads.View.class, StationPayloads.View.STREAM_CODEC);
		Payloads.toServer(StationPayloads.Change.class, StationPayloads.Change.STREAM_CODEC);
		Payloads.toServer(StationPayloads.SetLockdown.class, StationPayloads.SetLockdown.STREAM_CODEC);
		bus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() -> StorageCells.addCellHandler(EncryptedCellHandler.INSTANCE)));
		SecurityEvents.register(MinecraftForge.EVENT_BUS);
	}

	private SecurityRegistration() {
	}
}
