package com.fiw.synapse.ring;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.core.admin.FeatureId;
import com.fiw.synapse.core.ring.RingSettings;
import com.fiw.synapse.integration.NetworkMapCollector;
import com.fiw.synapse.integration.NetworkMapPayload;
import com.fiw.synapse.milestone.Milestone;

import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import appeng.api.ids.AEComponents;
import appeng.api.networking.IGrid;

/**
 * The worn ring on the server. Once per {@link RingSettings#UPDATE_TICKS} it checks the link,
 * charges the idle cost, runs the timed cards and sends the status to the player.
 */
public final class RingService {
	/** How often the server looks at what a wearer aims at. */
	private static final int AIM_TICKS = 5;
	/** How old the counts and the map of an update may be, so many wearers do not each go through the network. */
	private static final int SHARED_AGE = 10;
	private static final Map<UUID, Session> SESSIONS = new HashMap<>();
	private static long mapPacketsSent;

	private static final class Session {
		boolean worn;
		/** The inventory slot of a used totem the Totem backup card has yet to replace, or -1. */
		int totemSlot = -1;
		boolean totemJustUsed;
		/** The player pressed something and waits for the status. */
		boolean asked;
		/** What the client has. It keeps both until it logs out, so the same again is not sent. */
		RingStatusPayload status;
		NetworkMapPayload map;
		ResourceKey<Level> dimension;
		/** The ring's network while it is online, as of the last update. */
		IGrid grid;
		AimPayload aim = AimPayload.NOTHING;
	}

	private RingService() {
	}

	/** Logical map payloads emitted by {@link #send} (for tests and diagnostics). */
	public static long mapPacketsSent() {
		return mapPacketsSent;
	}

	/** Every server tick, for every player. */
	public static void tick(Player player) {
		Session session = SESSIONS.computeIfAbsent(player.getUUID(), id -> new Session());
		boolean updates = (player.tickCount + player.getId()) % RingSettings.UPDATE_TICKS == 0;
		if (session.totemSlot >= 0 && (session.totemJustUsed || updates)) {
			session.totemJustUsed = false;
			if (TotemBackup.replace(player, session.totemSlot)) {
				session.totemSlot = -1;
			}
		}
		if (session.asked) {
			session.asked = false;
			refresh(player);
		}
		if (updates) {
			update(player);
		}
		if (session.worn && (player.tickCount + player.getId()) % AIM_TICKS == 0) {
			AimPayload aim = AimReader.read(player, session.grid);
			if (!aim.equals(session.aim)) {
				session.aim = aim;
				packet(player, aim);
			}
		}
	}

	/** A totem in this hand is about to save the player; the Totem backup card replaces it from the next tick on. */
	public static void totemUsed(Player player, InteractionHand hand) {
		Session session = SESSIONS.computeIfAbsent(player.getUUID(), id -> new Session());
		session.totemSlot = hand == InteractionHand.OFF_HAND ? Inventory.SLOT_OFFHAND
				: player.getInventory().getSelectedSlot();
		session.totemJustUsed = true;
	}

	public static void forget(Player player) {
		SESSIONS.remove(player.getUUID());
	}

	/** One ring update: link, idle cost, timed cards, status. */
	public static void update(Player player) {
		Session session = SESSIONS.computeIfAbsent(player.getUUID(), id -> new Session());
		WornStack worn = worn(player);
		if (worn == null) {
			if (session.worn) {
				session.worn = false;
				session.grid = null;
				// The client forgets it with the ring.
				session.aim = AimPayload.NOTHING;
				RingContent.look.setWorn(player, false);
				send(player, session, RingStatusPayload.REMOVED, NetworkMapPayload.EMPTY);
			}
			return;
		}
		boolean boot = !session.worn;
		session.worn = true;
		// Asked of the player, not the session: a respawn or leaving the End makes a new player without the look.
		boolean newEntity = !RingContent.look.isWorn(player);
		if (boot || newEntity) {
			TotemBackup.showCooldown(player);
			Milestone.RING_WORN.reach(player);
		}
		if (newEntity) {
			RingContent.look.setWorn(player, true);
		}
		Reach reach = Reach.of(player, worn, true);
		RingNetwork network = reach.network();
		RingSupply supply = null;
		if (network != null) {
			MeRingItem.use(worn.stack(), reach.cost());
			supply = runTimedCards(network, RingContent.settings.get());
		}
		worn.save();
		session.grid = network == null ? null : network.grid();
		NetworkMapPayload map = map(player, network, SHARED_AGE);
		send(player, session, status(player, worn, reach.status(), boot, network, supply, map.problemCount()), map);
	}

	@Nullable
	private static WornStack worn(Player player) {
		return FeatureToggleManager.isEnabled(FeatureId.ME_RING) ? Rings.worn(player) : null;
	}

	private static double idleCost(ItemStack ring, boolean bySignal) {
		RingSettings settings = RingContent.settings.get();
		return settings.idleCost(MeRingItem.activeCount(ring)) + (bySignal ? settings.signalCost() : 0);
	}

	/** The network the ring reaches and has the power to work on, or null and the reason, and what an update costs. */
	private record Reach(RingStatus status, @Nullable RingNetwork network, double cost) {
		static Reach of(Player player, WornStack worn, boolean recharge) {
			ItemStack ring = worn.stack();
			RingLink link = RingLink.check(player, ring);
			if (!link.online()) {
				return new Reach(link.status(), null, 0);
			}
			RingNetwork network = new RingNetwork(link.grid(), player, worn);
			if (recharge && MeRingItem.active(ring, RingCard.RECHARGE)) {
				Recharge.charge(network, RingContent.settings.get());
			}
			double cost = idleCost(ring, link.bySignal());
			// A Creative Energy Card always covers it.
			boolean canRun = MeRingItem.creative(ring)
					|| RingNetwork.hasPower(ring) && MeRingItem.canUse(ring, cost);
			return canRun ? new Reach(link.status(), network, cost)
					: new Reach(RingStatus.NO_POWER, null, 0);
		}
	}

	private static NetworkMapPayload map(Player player, @Nullable RingNetwork network, int maxAge) {
		return network == null ? NetworkMapPayload.EMPTY : NetworkMapCollector.collect(player, network.grid(),
				network.ring().stack(), network.active(RingCard.HUD), maxAge);
	}

	private static RingSupply runTimedCards(RingNetwork network, RingSettings settings) {
		ItemStack ring = network.ring().stack();
		boolean acts = RingNetwork.canAct(network.player());
		boolean feed = acts && network.active(RingCard.AUTO_FEED) && AutoFeed.hungry(network, settings);
		boolean rockets = acts && network.active(RingCard.ROCKET_SUPPLY)
				&& RocketSupply.needed(network, settings.rocketsKept());
		if (acts && network.active(RingCard.LAMPLIGHTER) && Lamplighter.needed(network.player())) {
			Lamplighter.light(network, settings.energyPerItem());
		}
		if (!feed && !rockets && !network.active(RingCard.HUD)) {
			return null;
		}
		// What is only shown may be a moment old; a card about to act goes by what is there now.
		boolean tipped = MeRingItem.options(ring).tippedArrows();
		RingSupply supply = feed || rockets ? RingSupply.scan(network, tipped, feed, 0)
				: RingSupply.shown(network, tipped, SHARED_AGE);
		if (feed) {
			AutoFeed.feed(network, supply, settings);
		}
		// The meal may have killed its eater: rockets given now would be lost.
		if (rockets && RingNetwork.canAct(network.player())) {
			RocketSupply.topUp(network, supply, settings.rocketsKept(), settings.energyPerItem());
		}
		return supply;
	}

	/** Sends the status with the next tick. It reads the whole network, so many packets in one tick get one answer. */
	public static void answer(Player player) {
		SESSIONS.computeIfAbsent(player.getUUID(), id -> new Session()).asked = true;
	}

	/** Sends the current status again, without charging, after the player changed a setting. */
	public static RingStatusPayload refresh(Player player) {
		Session session = SESSIONS.computeIfAbsent(player.getUUID(), id -> new Session());
		// The screen waits for this answer, also when nothing came of the change.
		session.status = null;
		session.map = null;
		WornStack worn = worn(player);
		if (worn == null) {
			send(player, session, RingStatusPayload.REMOVED, NetworkMapPayload.EMPTY);
			return RingStatusPayload.REMOVED;
		}
		Reach reach = Reach.of(player, worn, false);
		RingNetwork network = reach.network();
		RingSupply supply = network != null && network.active(RingCard.HUD)
				? RingSupply.scan(network, MeRingItem.options(worn.stack()).tippedArrows(), false, 0)
				: null;
		NetworkMapPayload map = map(player, network, 0);
		RingStatusPayload payload = status(player, worn, reach.status(), false, network, supply, map.problemCount());
		send(player, session, payload, map);
		return payload;
	}

	private static RingStatusPayload status(Player player, WornStack worn, RingStatus status, boolean boot,
			RingNetwork network, RingSupply supply, int problemCount) {
		ItemStack ring = worn.stack();
		MeRingItem item = (MeRingItem) ring.getItem();
		int cards = 0;
		for (RingCard card : RingCard.values()) {
			if (MeRingItem.active(ring, card)) {
				cards |= 1 << card.ordinal();
			}
		}
		boolean hud = network != null && supply != null && network.active(RingCard.HUD);
		return new RingStatusPayload(true, boot, status, item.getAECurrentPower(ring), item.getAEMaxPower(ring),
				MeRingItem.creative(ring), cards, RingLockdown.canLockdown(player, network),
				RingLockdown.isLockdown(network), MeRingItem.options(ring),
				FeatureToggleManager.isEnabled(FeatureId.WAYPOINTS) ? MeRingItem.waypoints(ring) : List.of(),
				hud ? RingReadout.network(network.grid(), supply, problemCount) : null,
				network != null ? RingReadout.marks(network.grid(), player) : List.of(),
				ring.get(AEComponents.WIRELESS_LINK_TARGET));
	}

	/** Sends what changed. After a dimension change both go again: map mods start a new map there. */
	private static void send(Player player, Session session, RingStatusPayload status, NetworkMapPayload map) {
		ResourceKey<Level> dimension = player.level().dimension();
		boolean moved = dimension != session.dimension;
		session.dimension = dimension;
		if (moved || !status.equals(session.status)) {
			session.status = status;
			packet(player, status);
		}
		if (moved || !map.equals(session.map)) {
			session.map = map;
			mapPacketsSent++;
			packet(player, map);
		}
	}

	private static void packet(Player player, CustomPacketPayload payload) {
		if (player instanceof ServerPlayer serverPlayer && serverPlayer.connection != null) {
			serverPlayer.connection.send(new ClientboundCustomPayloadPacket(payload));
		}
	}
}
