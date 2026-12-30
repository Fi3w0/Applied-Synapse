package com.fiw.synapse.forge.ring;

import com.fiw.synapse.ring.terminal.RingTerminalKeys;
import java.util.List;
import java.util.function.Consumer;

import com.fiw.synapse.SavedTags;
import com.fiw.synapse.card.DescribedCard;
import com.fiw.synapse.forge.Payloads;
import com.fiw.synapse.forge.Registers;
import com.fiw.synapse.forge.SynapseTab;
import com.fiw.synapse.integration.NetworkMapPayload;
import com.fiw.synapse.ring.AimPayload;
import com.fiw.synapse.ring.CraftDonePayload;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingActionPayload;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingMenu;
import com.fiw.synapse.ring.RingStatusPayload;
import com.fiw.synapse.ring.feed.FeedCardItem;
import com.fiw.synapse.ring.feed.FeedMenu;
import com.fiw.synapse.ring.feed.FeedPayload;

import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;

import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

import appeng.api.config.Actionable;
import appeng.api.features.GridLinkables;
import appeng.api.features.IGridLinkableHandler;
import appeng.api.upgrades.Upgrades;
import appeng.core.definitions.AEItems;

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
		var ring = Registers.item("me_ring", MeRingItem::new, new Item.Properties().stacksTo(1));
		RingContent.ring = ring::get;
		SynapseTab.show(ring, RingRegistration::emptyAndCharged);
		for (RingCard card : RingCard.values()) {
			RingContent.cards.put(card, Registers.item(card.id(), switch (card) {
				case QUICK_DEPOSIT -> properties -> new DescribedCard(properties,
						Component.keybind("key.applied_synapse.quick_deposit"));
				case LOADOUT -> properties -> new DescribedCard(properties,
						Component.keybind("key.applied_synapse.loadout"));
				case AUTO_FEED -> FeedCardItem::new;
				default -> DescribedCard::new;
			}));
		}
		RingContent.denseEnergyCard = Registers.item("dense_energy_card", DescribedCard::new);
		RingContent.singularityEnergyCard = Registers.item("singularity_energy_card", DescribedCard::new);
		RingContent.creativeEnergyCard = Registers.item("creative_energy_card", DescribedCard::new,
				new Item.Properties().rarity(Rarity.EPIC));
		RingContent.signalCard = Registers.item("signal_card", DescribedCard::new);
		RingContent.menu = Registers.menu("me_ring", RingMenu::new);
		RingContent.feedMenu = Registers.menu("auto_feed_card", FeedMenu::new);
		RingContent.ringFeedMenu = Registers.menu("ring_auto_feed_card", FeedMenu::inRing);
		Payloads.toServer(FeedPayload.class, FeedPayload.STREAM_CODEC);
		Payloads.toServer(RingActionPayload.class, RingActionPayload.STREAM_CODEC);
		Payloads.playToClientClass(RingStatusPayload.class, RingStatusPayload.STREAM_CODEC,
				payload -> clientStatus.accept(payload));
		Payloads.playToClientClass(NetworkMapPayload.class, NetworkMapPayload.STREAM_CODEC,
				payload -> clientMap.accept(payload));
		Payloads.playToClientClass(CraftDonePayload.class, CraftDonePayload.STREAM_CODEC,
				payload -> clientCraftDone.accept(payload));
		Payloads.playToClientClass(AimPayload.class, AimPayload.STREAM_CODEC,
				payload -> clientAim.accept(payload));
		RingAttachments.register(bus);
		if (ModList.get().isLoaded("curios")) {
			RingContent.wornItems.add(new CuriosRing());
		}
		RingEvents.register();
		bus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(RingRegistration::upgrades));
	}

	private static void upgrades() {
		RingTerminalKeys.register();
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
				SavedTags.write(stack.getOrCreateTag(), "accessPoint", GlobalPos.CODEC, pos);
			}

			@Override
			public void unlink(ItemStack stack) {
				if (stack.hasTag()) {
					stack.getTag().remove("accessPoint");
				}
			}
		});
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
