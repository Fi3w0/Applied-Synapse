package com.fiw.synapse.forge;

import net.minecraftforge.common.util.FakePlayerFactory;
import com.mojang.authlib.GameProfile;
import com.fiw.synapse.farming.MachinePlayer;
import com.fiw.synapse.machine.Near;
import com.fiw.synapse.Breath;
import appeng.menu.AEBaseMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.entity.player.Player;
import com.fiw.synapse.Reach;
import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.config.ConfigWrites;
import com.fiw.synapse.config.ServerConfig;
import com.fiw.synapse.PartAppearance;
import com.fiw.synapse.forge.client.AppliedSynapseForgeClient;
import com.fiw.synapse.forge.crafting.WatchdogRegistration;
import com.fiw.synapse.forge.emitter.EmitterRegistration;
import com.fiw.synapse.forge.integration.AddonAdapters;
import com.fiw.synapse.forge.ring.PylonRegistration;
import com.fiw.synapse.forge.ring.RingRegistration;
import com.fiw.synapse.forge.security.SecurityRegistration;
import com.fiw.synapse.machine.SynapseMenuBuilder;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.NetworkHooks;

/** Forge entry point. Registration and event wiring only: no game logic here. */
@Mod(AppliedSynapse.MOD_ID)
public final class AppliedSynapseForge {
	public AppliedSynapseForge() {
		IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
		AppliedSynapse.init();
		SynapseMenuBuilder.init(new SynapseMenuBuilder.MenuTypeFactory() {
			@Override
			public <M extends AEBaseMenu> MenuType<M> create(SynapseMenuBuilder.ClientFactory<M> factory) {
				return IForgeMenuType.create(factory::create);
			}
		}, NetworkHooks::openScreen);
		Near.arm = Player::getReachDistance;
		MachinePlayer.make = (level, owner) -> FakePlayerFactory.get(level, new GameProfile(owner, "[AE2]"));
		Reach.blocks = Player::getReachDistance;
		Breath.held = player -> player.canDrownInFluidType(player.getEyeInFluidType());
		PartAppearance.register();
		Payloads.init();
		modEventBus.addListener((ModConfigEvent.Loading event) -> ConfigWrites.guard(event.getConfig()));
		ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, ServerConfig.define());
		StockRegistration.register(modEventBus);
		FilterRegistration.register(modEventBus);
		BusRegistration.register(modEventBus);
		CardRegistration.register(modEventBus);
		EmitterRegistration.register();
		WatchdogRegistration.register();
		AnchorRegistration.register();
		WrenchRegistration.register();
		CensusRegistration.register();
		FarmingRegistration.register(modEventBus);
		SecurityRegistration.register(modEventBus);
		RingRegistration.register(modEventBus);
		PylonRegistration.register();
		TerminalRegistration.register(modEventBus);
		P2PRegistration.register(modEventBus);
		CraftingQueueRegistration.register(modEventBus);
		ScannerRegistration.register(modEventBus);
		HoloRegistration.register();
		PlushRegistration.register();
		AdminRegistration.register();
		WrenchEvents.register();
		AddonAdapters.register();
		Registers.register(modEventBus);
		DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> AppliedSynapseForgeClient.register(modEventBus));
	}
}
