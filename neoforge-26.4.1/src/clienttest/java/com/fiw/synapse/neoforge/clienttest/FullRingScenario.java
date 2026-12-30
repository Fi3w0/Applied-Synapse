package com.fiw.synapse.neoforge.clienttest;

import java.util.List;
import java.util.stream.IntStream;

import com.fiw.synapse.client.ring.RingScreen;
import com.fiw.synapse.client.ring.RingView;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingStatus;
import com.fiw.synapse.ring.Waypoint;
import com.fiw.synapse.ring.terminal.RingTerminal;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import com.mojang.blaze3d.platform.InputConstants;

import appeng.api.config.Actionable;
import appeng.core.definitions.AEItems;

/**
 * The ring screen with sixteen far waypoints and every kind of card in its bays, then with each
 * reason why the ring does not work, and with the endless battery.
 */
final class FullRingScenario implements ClientScenario {
	private static final RingCard[] CARDS = java.util.Arrays.stream(RingCard.values())
			.filter(card -> card != RingCard.HUD).toArray(RingCard[]::new);

	@Override
	public String name() {
		return "ring_full";
	}

	@Override
	public void run(TestClient test) {
		test.onServer(RingScenario::build);
		test.waitServer("the access point online", server -> RingScenario.accessPoint(server).isActive());
		test.onServer(RingScenario::equip);
		test.waitClient("the ring online", () -> RingView.status().status() == RingStatus.ONLINE);
		test.onServer(server -> change(server, ring -> MeRingItem.setWaypoints(ring, waypoints())));
		test.waitClient("sixteen waypoints", () -> RingView.status().waypoints().size() == Waypoint.MAX);

		// The other function cards, four at a time, with the HUD and battery slots full.
		for (int first = 0; first < CARDS.length; first += MeRingItem.CARD_SLOTS) {
			int from = first;
			test.onServer(server -> change(server, ring -> {
				var cards = MeRingItem.cards(ring);
				for (int bay = 0; bay < MeRingItem.CARD_SLOTS; bay++) {
					cards.setItemDirect(bay, new ItemStack(from + bay < CARDS.length
							? RingContent.card(CARDS[from + bay])
							: Items.AIR));
				}
				cards.setItemDirect(MeRingItem.BATTERY_SLOT, new ItemStack(RingContent.singularityEnergyCard.get()));
				cards.setItemDirect(MeRingItem.HUD_SLOT, new ItemStack(RingContent.card(RingCard.HUD)));
				cards.setItemDirect(MeRingItem.SIGNAL_SLOT, new ItemStack(RingContent.signalCard.get()));
				RingTerminal.put(ring, AEItems.WIRELESS_CRAFTING_TERMINAL.stack());
				((MeRingItem) ring.getItem()).injectAEPower(ring, Double.MAX_VALUE, Actionable.MODULATE);
			}));
			test.waitTicks(25);
			look(test, "cards_" + (first / MeRingItem.CARD_SLOTS + 1));
		}

		test.onServer(server -> change(server,
				ring -> MeRingItem.cards(ring).setItemDirect(MeRingItem.BATTERY_SLOT, new ItemStack(RingContent.creativeEnergyCard.get()))));
		test.waitClient("the endless battery", () -> RingView.status().creative());
		look(test, "creative");
		test.onServer(server -> change(server, ring -> {
			for (int bay = 0; bay < MeRingItem.ALL_SLOTS; bay++) {
				MeRingItem.cards(ring).setItemDirect(bay, ItemStack.EMPTY);
			}
			RingTerminal.put(ring, ItemStack.EMPTY);
		}));

		test.onServer(server -> PartRig.player(server).teleportTo(server.overworld(), 100.5, -60, 0.5,
				java.util.Set.of(), 0, 0, true));
		offline(test, RingStatus.OUT_OF_RANGE);
		test.onServer(server -> {
			RingScenario.stand(server);
			change(server, ring -> ((MeRingItem) ring.getItem()).extractAEPower(ring, Double.MAX_VALUE,
					Actionable.MODULATE));
		});
		offline(test, RingStatus.NO_POWER);
		test.onServer(server -> change(server,
				ring -> ring.remove(appeng.api.ids.AEComponents.WIRELESS_LINK_TARGET)));
		offline(test, RingStatus.UNLINKED);

		// Linked again and charged, but the access point is gone.
		test.onServer(server -> {
			var point = RingScenario.accessPoint(server).getBlockPos();
			change(server, ring -> {
				ring.set(appeng.api.ids.AEComponents.WIRELESS_LINK_TARGET, GlobalPos.of(Level.OVERWORLD, point));
				((MeRingItem) ring.getItem()).injectAEPower(ring, Double.MAX_VALUE, Actionable.MODULATE);
			});
			server.overworld().removeBlock(point, false);
		});
		offline(test, RingStatus.NO_NETWORK);
	}

	private static void offline(TestClient test, RingStatus status) {
		test.waitClient("the ring " + status, () -> RingView.status().status() == status);
		look(test, status.name().toLowerCase(java.util.Locale.ROOT), status.tip().getString());
	}

	private static void look(TestClient test, String name) {
		look(test, name, "");
	}

	/** The link readout says nothing more when online, and what to do when not. */
	private static void look(TestClient test, String name, String linkTip) {
		test.input.key(InputConstants.KEY_N);
		test.waitClient("the ring screen", () -> test.minecraft.gui.screen() instanceof RingScreen);
		test.waitTicks(20);
		ScreenChecks.shoot(test, name);
		String shown = HoverChecks.at(test, 250, 40);
		test.check(shown.replace(" ", "").equals(linkTip.replace(" ", "")),
				"the link readout's tooltip says \"" + shown + "\"");
		ScreenChecks.close(test);
	}

	/** The far corners of a world, and one place in another dimension. */
	private static List<Waypoint> waypoints() {
		return IntStream.range(0, Waypoint.MAX).mapToObj(i -> new Waypoint("Granja de hierro, W " + (10 + i),
				GlobalPos.of(i == 1 ? Level.NETHER : Level.OVERWORLD,
						new BlockPos(i % 2 == 0 ? 29_999_000 : -29_999_000, 64, i == 2 ? 100 : 29_999_000))))
				.toList();
	}

	private static void change(MinecraftServer server, java.util.function.Consumer<ItemStack> edit) {
		ItemStack ring = RingScenario.worn(server);
		edit.accept(ring);
		RingContent.slot.set(PartRig.player(server), ring);
	}
}
