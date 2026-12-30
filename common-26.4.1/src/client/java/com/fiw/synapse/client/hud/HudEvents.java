package com.fiw.synapse.client.hud;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.client.hud.draw.HudIcon;
import com.fiw.synapse.client.integration.NetworkMapView;
import com.fiw.synapse.core.hud.LowAlarm;
import com.fiw.synapse.core.hud.NoticeQueue;
import com.fiw.synapse.core.integration.IntrusionAlert;
import com.fiw.synapse.core.integration.NetworkMarkerKind;
import com.fiw.synapse.integration.NetworkMapPayload;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingStatus;
import com.fiw.synapse.ring.RingStatusPayload;
import com.fiw.synapse.ring.Waypoint;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Player;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.AmountFormat;
import appeng.api.stacks.GenericStack;

/** Turns changes in the ring's state into popups. */
public final class HudEvents {
	private static final String KEY = "hud.applied_synapse.notice.";
	private static final long CALM = 3200;
	private static final long URGENT = 4800;
	private static final double ARRIVED = 5;
	private static final double LEFT = 12;

	static final NoticeQueue<HudNotice> QUEUE = new NoticeQueue<>();
	private static LowAlarm ringLow = ringAlarm();
	private static LowAlarm networkLow = networkAlarm();
	private static RingStatusPayload last = RingStatusPayload.REMOVED;
	@Nullable
	private static String intruder;
	/** Kept while the link is gone, so old problems are not told again. */
	private static int problems;
	/** Waypoints the player stands at; they announce themselves again after being left. */
	private static final Set<Waypoint> AT = new HashSet<>();
	/** How much of each thing the craft popups on screen or waiting tell of. */
	private static final Map<AEKey, Long> CRAFTED = new HashMap<>();
	private static final long SAME_CRAFT = 500;
	/** When a popup last told of a craft whose AE2 toast is still to come, or 0. */
	private static long craftTold;

	private HudEvents() {
	}

	private static LowAlarm ringAlarm() {
		return new LowAlarm(0.15, 0.25);
	}

	private static LowAlarm networkAlarm() {
		return new LowAlarm(0.1, 0.2);
	}

	/** Every frame with the HUD up. */
	static void update(Player player, RingStatusPayload status) {
		if (!status.worn()) {
			clear();
			return;
		}
		if (status != last) {
			changed(player, status);
			last = status;
		}
		if (status.active(RingCard.HUD)) {
			intrusion(player);
			arrivals(player, status, false);
		}
	}

	private static void changed(Player player, RingStatusPayload status) {
		boolean first = !last.worn();
		if (first) {
			// What is already so when the ring goes on is no news.
			arrivals(player, status, true);
		} else if (status.status() != last.status()) {
			boolean online = status.status() == RingStatus.ONLINE;
			add("link", new HudNotice(online ? HudIcon.RING : HudIcon.LINK, status.status().text(), null,
					online ? HudPalette.CYAN : HudPalette.PINK), false, online);
		}
		double ring = status.creative() || status.maxEnergy() <= 0 ? 1 : status.energy() / status.maxEnergy();
		if (ringLow.update(ring)) {
			add("ring_energy", new HudNotice(HudIcon.LOW, Component.translatable(KEY + "ring_energy"),
					percent(ring), HudPalette.AMBER), true, false);
		}
		if (status.lockdown() && !last.lockdown() && !first) {
			add("lockdown", new HudNotice(HudIcon.LOCK, Component.translatable("hud.applied_synapse.lockdown"), null,
					HudPalette.PINK), true, false);
		}
		if (!first) {
			for (Waypoint waypoint : status.waypoints()) {
				if (last.waypoints().stream().noneMatch(old -> old.pos().equals(waypoint.pos()))) {
					AT.add(waypoint);
					add("waypoint", new HudNotice(HudIcon.WAYPOINT, Component.translatable(KEY + "waypoint"),
							Component.literal(waypoint.name()), HudPalette.CYAN), false, true);
				}
			}
		}
		var network = status.network();
		if (network == null) {
			return;
		}
		double energy = network.maxEnergy() <= 0 ? 1 : network.energy() / network.maxEnergy();
		if (networkLow.update(energy)) {
			add("network_energy", new HudNotice(HudIcon.LOW, Component.translatable(KEY + "network_energy"),
					percent(energy), HudPalette.AMBER), true, false);
		}
		var before = last.network();
		if (!first && network.problems() > problems) {
			add("problem", new HudNotice(HudIcon.PROBLEM, Component.translatable(KEY + "problem"),
					problem(network.problems()), HudPalette.AMBER), true, false);
		}
		problems = network.problems();
		if (first) {
			return;
		}
		if (before != null) {
			for (var mark : status.marks()) {
				if (!last.marks().contains(mark)) {
					add("mark", new HudNotice(HudIcon.MARK, Component.translatable(KEY + "mark"),
							marker(player, mark.owner(), mark.pos().getX(), mark.pos().getY(), mark.pos().getZ()),
							HudPalette.GOLD), false, true);
				}
			}
		}
	}

	private static void intrusion(Player player) {
		NetworkMapPayload map = NetworkMapView.current();
		IntrusionAlert alert = map.active() ? map.intrusion() : null;
		String name = alert == null ? null : alert.intruderName();
		if (name != null && !name.equals(intruder)) {
			add("intrusion", new HudNotice(HudIcon.INTRUDER, Component.translatable(KEY + "intrusion"),
					marker(player, name, alert.x(), alert.y(), alert.z()), HudPalette.PINK), true, false);
		}
		intruder = name;
	}

	private static void arrivals(Player player, RingStatusPayload status, boolean quiet) {
		for (Waypoint waypoint : status.waypoints()) {
			if (!waypoint.pos().dimension().equals(player.level().dimension())) {
				AT.remove(waypoint);
				continue;
			}
			double distance = Math.sqrt(waypoint.pos().pos().distToCenterSqr(player.position()));
			if (distance > LEFT) {
				AT.remove(waypoint);
			} else if (distance < ARRIVED && AT.add(waypoint) && !quiet) {
				add("arrived", new HudNotice(HudIcon.WAYPOINT, Component.translatable(KEY + "arrived"),
						Component.literal(waypoint.name()), HudPalette.CYAN), false, true);
			}
		}
	}

	/** The headline of the popup on screen, or null. */
	@Nullable
	public static Component showing() {
		HudNotice notice = QUEUE.current(Util.getMillis());
		return notice == null ? null : notice.title();
	}

	/** A craft this player asked for is done. The same thing again, while its popup is up, adds to the amount. */
	public static void craftDone(GenericStack output) {
		long now = Util.getMillis();
		String key = "craft " + output.what().hashCode();
		CRAFTED.keySet().removeIf(what -> !QUEUE.holds("craft " + what.hashCode(), now));
		long amount = CRAFTED.merge(output.what(), output.amount(), Long::sum);
		Component detail = Component.literal(output.what().formatAmount(amount, AmountFormat.SLOT) + " ")
				.append(output.what().getDisplayName());
		add(key, new HudNotice(HudIcon.DONE, Component.translatable(KEY + "craft"), detail,
				HudPalette.LILA, output.what()), false, true);
		// The HUD is behind an open screen and gone with F1: AE2's own toast stays then.
		Minecraft minecraft = Minecraft.getInstance();
		craftTold = HudSettings.current.get().popups() && minecraft.gui.screen() == null && !minecraft.gui.hud.isHidden()
				&& CyberHud.isPlayerView(minecraft) ? now : 0;
	}

	/**
	 * Whether the toast AE2 is about to show tells of the craft that just got a popup. The server sends ours
	 * right before AE2's own message, and nothing at all for crafts of a network the ring is not linked to.
	 */
	public static boolean replacesCraftToast() {
		boolean told = craftTold != 0 && Util.getMillis() - craftTold < SAME_CRAFT;
		craftTold = 0;
		return told;
	}

	private static void add(String key, HudNotice notice, boolean urgent, boolean good) {
		if (!HudSettings.current.get().popups()) {
			return;
		}
		QUEUE.add(key, notice, urgent, urgent ? URGENT : CALM, Util.getMillis());
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(
				good ? Holder.direct(SoundEvents.AMETHYST_BLOCK_CHIME) : SoundEvents.NOTE_BLOCK_BIT,
				good ? 1.6F : 0.7F, 0.35F));
	}

	/** The device when there is one problem in this dimension, else how many there are. */
	private static Component problem(int count) {
		var devices = NetworkMapView.current().markers().stream()
				.filter(marker -> marker.kind() == NetworkMarkerKind.PROBLEM).toList();
		return count == 1 && devices.size() == 1 ? Component.literal(devices.getFirst().label())
				: Component.translatable("hud.applied_synapse.problems", count);
	}

	private static Component marker(Player player, String name, int x, int y, int z) {
		int distance = Mth.floor(Math.sqrt(player.distanceToSqr(x + 0.5, y + 0.5, z + 0.5)));
		return Component.translatable("hud.applied_synapse.marker", name, distance);
	}

	private static Component percent(double share) {
		return Component.literal(Math.round(share * 100) + "%");
	}

	private static void clear() {
		if (last.worn()) {
			reset();
		}
	}

	/** Unconditionally drops retained HUD event state on logout/world switch. */
	static void reset() {
		last = RingStatusPayload.REMOVED;
		QUEUE.clear();
		AT.clear();
		CRAFTED.clear();
		craftTold = 0;
		intruder = null;
		problems = 0;
		ringLow = ringAlarm();
		networkLow = networkAlarm();
	}
}
