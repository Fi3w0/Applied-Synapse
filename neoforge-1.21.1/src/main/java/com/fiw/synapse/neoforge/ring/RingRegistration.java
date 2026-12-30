package com.fiw.synapse.neoforge.ring;

import java.util.List;
import java.util.function.Consumer;

import com.fiw.synapse.card.DescribedCard;
import com.fiw.synapse.codec.LenientCodecs;
import com.fiw.synapse.integration.NetworkMapPayload;
import com.fiw.synapse.neoforge.Payloads;
import com.fiw.synapse.neoforge.Registers;
import com.fiw.synapse.neoforge.SynapseTab;
import com.fiw.synapse.ring.AimPayload;
import com.fiw.synapse.ring.CraftDonePayload;
import com.fiw.synapse.ring.LoadoutSlot;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingActionPayload;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingMenu;
import com.fiw.synapse.ring.RingOptions;
import com.fiw.synapse.ring.RingStatusPayload;
import com.fiw.synapse.ring.Waypoint;
import com.fiw.synapse.ring.feed.FeedCardItem;
import com.fiw.synapse.ring.feed.FeedMenu;
import com.fiw.synapse.ring.feed.FeedPayload;
import com.fiw.synapse.ring.feed.FeedSettings;
import com.fiw.synapse.ring.terminal.RingTerminalKeys;

import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.Rarity;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import appeng.api.config.Actionable;
import appeng.api.features.GridLinkables;
import appeng.api.features.IGridLinkableHandler;
import appeng.api.ids.AEComponents;
import appeng.api.upgrades.Upgrades;
import appeng.core.definitions.AEItems;
import appeng.items.tools.powered.powersink.PoweredItemCapabilities;

/** Registry entries, upgrades, packets and events of the ME Ring and its cards. */
public final class RingRegistration {
	/** Set by the client entry point: shows a status packet from the server. */
	public static Consumer<RingStatusPayload> clientStatus = payload -> {
	};
	/** Set by the client entry point: receives network markers and intrusion alerts. */
	public static Consumer<NetworkMapPayload> clientMap = payload -> {
	};

	/** Set by the client entry point: a craft the player asked for is done. */
	public static Consumer<CraftDonePayload> clientCraftDone = payload -> {
	};

	/** Set by the client entry point: what the server knows about the block looked at. */
	public static Consumer<AimPayload> clientAim = payload -> {
	};

	public static void register(IEventBus bus) {
		var ring = Registers.ITEMS.registerItem("me_ring", MeRingItem::new, new Item.Properties().stacksTo(1));
		RingContent.ring = ring::get;
		SynapseTab.show(ring, RingRegistration::emptyAndCharged);
		for (RingCard card : RingCard.values()) {
			RingContent.cards.put(card, Registers.ITEMS.registerItem(card.id(), switch (card) {
				case QUICK_DEPOSIT -> properties -> new DescribedCard(properties,
						Component.keybind("key.applied_synapse.quick_deposit"));
				case LOADOUT -> properties -> new DescribedCard(properties, Component.keybind("key.applied_synapse.loadout"));
				case AUTO_FEED -> FeedCardItem::new;
				default -> DescribedCard::new;
			}));
		}
		RingContent.denseEnergyCard = Registers.ITEMS.registerItem("dense_energy_card", DescribedCard::new);
		RingContent.singularityEnergyCard = Registers.ITEMS.registerItem("singularity_energy_card", DescribedCard::new);
		RingContent.creativeEnergyCard = Registers.ITEMS.registerItem("creative_energy_card", DescribedCard::new,
				new Item.Properties().rarity(Rarity.EPIC));
		RingContent.signalCard = Registers.ITEMS.registerItem("signal_card", DescribedCard::new, new Item.Properties());
		RingContent.terminal = Registers.component("ring_terminal", ItemContainerContents.CODEC,
				ItemContainerContents.STREAM_CODEC, ItemContainerContents.EMPTY);
		RingContent.options = Registers.component("ring_options", RingOptions.CODEC, RingOptions.STREAM_CODEC,
				RingOptions.DEFAULT);
		RingContent.waypoints = Registers.component("ring_waypoints", LenientCodecs.list(Waypoint.CODEC, Waypoint.MAX),
				Waypoint.STREAM_CODEC.apply(ByteBufCodecs.list(Waypoint.MAX)), List.of());
		RingContent.loadout = Registers.component("ring_loadout", LenientCodecs.list(LoadoutSlot.CODEC, LoadoutSlot.MAX),
				LoadoutSlot.STREAM_CODEC.apply(ByteBufCodecs.list(LoadoutSlot.MAX)), List.of());
		RingContent.menu = Registers.menu("me_ring", RingMenu::new);
		RingContent.feedSettings = Registers.component("auto_feed", FeedSettings.CODEC, FeedSettings.STREAM_CODEC,
				FeedSettings.DEFAULT);
		RingContent.feedMenu = Registers.menu("auto_feed_card", FeedMenu::new);
		RingContent.ringFeedMenu = Registers.menu("ring_auto_feed_card", FeedMenu::inRing);
		Payloads.toServer(bus, FeedPayload.TYPE, FeedPayload.STREAM_CODEC);
		Payloads.toServer(bus, RingActionPayload.TYPE, RingActionPayload.STREAM_CODEC);
		RingAttachments.register(bus);
		if (ModList.get().isLoaded("curios")) {
			RingContent.wornItems.add(new CuriosRing());
		}
		RingEvents.register();
		bus.addListener(FMLCommonSetupEvent.class, event -> event.enqueueWork(() -> {
			upgrades();
			RingTerminalKeys.register();
		}));
		bus.addListener(RegisterPayloadHandlersEvent.class, RingRegistration::payloads);
		bus.addListener(RegisterCapabilitiesEvent.class, RingRegistration::capabilities);
	}

	private static void upgrades() {
		Item ring = RingContent.ring.get();
		for (RingCard card : RingCard.values()) {
			Upgrades.add(RingContent.card(card), ring, 1);
		}
		Upgrades.add(AEItems.ENERGY_CARD, ring, 1);
		Upgrades.add(RingContent.denseEnergyCard.get(), ring, 1);
		Upgrades.add(RingContent.singularityEnergyCard.get(), ring, 1);
		Upgrades.add(RingContent.creativeEnergyCard.get(), ring, 1);
		Upgrades.add(RingContent.signalCard.get(), ring, 1);
		GridLinkables.register(ring, new IGridLinkableHandler() {
			@Override
			public boolean canLink(ItemStack stack) {
				return MeRingItem.isRing(stack);
			}

			@Override
			public void link(ItemStack stack, GlobalPos pos) {
				stack.set(AEComponents.WIRELESS_LINK_TARGET, pos);
			}

			@Override
			public void unlink(ItemStack stack) {
				stack.remove(AEComponents.WIRELESS_LINK_TARGET);
			}
		});
	}

	/** Chargers of other mods fill the ring too, like AE2's own powered items. */
	private static void capabilities(RegisterCapabilitiesEvent event) {
		MeRingItem ring = (MeRingItem) RingContent.ring.get();
		event.registerItem(Capabilities.EnergyStorage.ITEM,
				(stack, access) -> new PoweredItemCapabilities(stack, ring), ring);
	}

	private static void payloads(RegisterPayloadHandlersEvent event) {
		var registrar = Payloads.registrar(event);
		registrar.playToClient(RingStatusPayload.TYPE, RingStatusPayload.STREAM_CODEC,
				(payload, context) -> clientStatus.accept(payload));
		registrar.playToClient(NetworkMapPayload.TYPE, NetworkMapPayload.STREAM_CODEC,
				(payload, context) -> clientMap.accept(payload));
		registrar.playToClient(CraftDonePayload.TYPE, CraftDonePayload.STREAM_CODEC,
				(payload, context) -> clientCraftDone.accept(payload));
		registrar.playToClient(AimPayload.TYPE, AimPayload.STREAM_CODEC,
				(payload, context) -> clientAim.accept(payload));
	}

	private static List<ItemStack> emptyAndCharged() {
		MeRingItem ring = (MeRingItem) RingContent.ring.get();
		ItemStack charged = new ItemStack(ring);
		ring.injectAEPower(charged, Double.MAX_VALUE, Actionable.MODULATE);
		return List.of(new ItemStack(ring), charged);
	}

	private RingRegistration() {
	}
}
