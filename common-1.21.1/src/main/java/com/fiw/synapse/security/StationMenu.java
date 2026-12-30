package com.fiw.synapse.security;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.core.security.LogUpdate;
import com.fiw.synapse.core.security.TrustList;
import com.fiw.synapse.milestone.Milestone;

import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

/**
 * The Security Station screen: the trusted list, the players online who could be trusted, and
 * the newest log lines. It has no slots. Only the owner and server operators can open it.
 */
public final class StationMenu extends AbstractContainerMenu {
	public static final int LOG_LINES = 200;
	private static final int ONLINE_LIMIT = 64;
	private static final int REFRESH_TICKS = 20;
	/** On a busy network the log changes every tick. */
	private static final int LOG_TICKS = 10;

	@Nullable
	private final SecurityStationBlockEntity station;
	private final Player player;
	private StationView view = StationView.EMPTY;
	private int sentVersion = -1;
	private int sentLog = -1;
	private int ticks;

	/** Client side: the view arrives in {@link StationPayloads.View}. */
	public StationMenu(int containerId, Inventory inventory) {
		this(containerId, inventory, null);
	}

	StationMenu(int containerId, Inventory inventory, @Nullable SecurityStationBlockEntity station) {
		super(SecurityContent.menu.get(), containerId);
		this.station = station;
		this.player = inventory.player;
	}

	public StationView view() {
		return view;
	}

	void setView(StationView view) {
		this.view = view;
	}

	@Override
	public void broadcastChanges() {
		super.broadcastChanges();
		if (station == null || !(player instanceof ServerPlayer serverPlayer)) {
			return;
		}
		// The online list changes without the station knowing, so it is also checked once a second.
		int wait = station.log().version() == sentLog ? REFRESH_TICKS : LOG_TICKS;
		if (station.version() == sentVersion && ++ticks < wait) {
			return;
		}
		ticks = 0;
		sentVersion = station.version();
		sentLog = station.log().version();
		StationView now = build(station, serverPlayer);
		if (!now.equals(view)) {
			var log = LogUpdate.between(view.log(), now.log());
			view = now;
			serverPlayer.connection.send(new ClientboundCustomPayloadPacket(
					new StationPayloads.View(containerId, now.withLog(log.first()), log.from(), log.kept())));
		}
	}

	private static StationView build(SecurityStationBlockEntity station, ServerPlayer viewer) {
		TrustList trust = station.trust();
		if (trust == null) {
			return new StationView(station.status(), station.isLockdown(), "", List.of(), List.of(), List.of());
		}
		List<StationView.Member> trusted = trust.trusted().entrySet().stream()
				.map(e -> new StationView.Member(e.getKey(), e.getValue()))
				.toList();
		List<StationView.Member> online = viewer.level().getServer().getPlayerList().getPlayers().stream()
				.filter(p -> !trust.isTrusted(p.getUUID()))
				.map(p -> new StationView.Member(p.getUUID(), p.getGameProfile().getName()))
				.sorted(Comparator.comparing(StationView.Member::name, String.CASE_INSENSITIVE_ORDER))
				.limit(ONLINE_LIMIT)
				.toList();
		return new StationView(station.status(), station.isLockdown(), trust.ownerName(), trusted, online,
				station.log().newest(LOG_LINES));
	}

	/** Server side, from {@link StationPayloads.Change}. Only players online right now can be trusted. */
	void change(boolean trust, UUID target) {
		if (station == null || !stillValid(player)) {
			return;
		}
		if (!trust) {
			station.removeTrusted(target);
			closeScreens();
			return;
		}
		ServerPlayer online = player.level().getServer().getPlayerList().getPlayer(target);
		if (online != null) {
			station.addTrusted(target, online.getGameProfile().getName());
		}
	}

	/** Server side, from {@link StationPayloads.SetLockdown}. */
	void setLockdown(boolean locked) {
		if (station == null || !stillValid(player) || station.trust() == null) {
			return;
		}
		station.setLockdown(locked);
		if (locked) {
			Milestone.LOCKDOWN.reach(player);
			closeScreens();
		}
	}

	/** Those of players who just lost access. */
	private void closeScreens() {
		if (player instanceof ServerPlayer manager && station.node().getGrid() != null) {
			MenuGuard.evictOpenScreens(manager.level().getServer(), NetworkGuard.of(station.node().getGrid()));
		}
	}

	@Override
	public ItemStack quickMoveStack(Player player, int slot) {
		return ItemStack.EMPTY;
	}

	@Override
	public boolean stillValid(Player player) {
		return station == null || station.isUsableBy(player) && station.mayManage(player);
	}
}
