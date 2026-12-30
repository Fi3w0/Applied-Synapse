package com.fiw.synapse.security;

import java.util.UUID;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.core.security.LogUpdate;
import com.fiw.synapse.machine.OpenMenu;
import com.fiw.synapse.machine.PlayerPayload;

import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import com.fiw.synapse.codec.BufCodecs;
import com.fiw.synapse.codec.BufCodec;
import net.minecraft.world.entity.player.Player;

/** The packets of the Security Station screen. */
public final class StationPayloads {
	private StationPayloads() {
	}

	/**
	 * Server to client: the current view of the open station. Its log has only the lines that are new since the
	 * packet before; {@code from} and {@code kept} say which of the lines from then follow, see {@link LogUpdate}.
	 */
	public record View(int containerId, StationView view, int from, int kept) implements PlayerPayload {
		public static final Type<View> TYPE = new Type<>(AppliedSynapse.id("station_view"));
		public static final BufCodec<FriendlyByteBuf, View> STREAM_CODEC = BufCodec.composite(
				BufCodecs.VAR_INT, View::containerId,
				StationView.STREAM_CODEC, View::view,
				BufCodecs.VAR_INT, View::from,
				BufCodecs.VAR_INT, View::kept,
				View::new);

		@Override
		public Type<View> type() {
			return TYPE;
		}

		/** Client side; the player is the local player. */
		@Override
		public void apply(Player player) {
			StationMenu menu = OpenMenu.shown(player, StationMenu.class, containerId);
			if (menu != null) {
				menu.setView(view.withLog(new LogUpdate<>(view.log(), from, kept).applyTo(menu.view().log())));
			}
		}
	}

	/** Client to server: trust or stop trusting a player. */
	public record Change(int containerId, boolean trust, UUID player) implements PlayerPayload {
		public static final Type<Change> TYPE = new Type<>(AppliedSynapse.id("station_change"));
		public static final BufCodec<FriendlyByteBuf, Change> STREAM_CODEC = BufCodec.composite(
				BufCodecs.VAR_INT, Change::containerId,
				BufCodecs.BOOL, Change::trust,
				BufCodecs.UUID, Change::player,
				Change::new);

		@Override
		public Type<Change> type() {
			return TYPE;
		}

		/** The menu checks the rights. */
		@Override
		public void apply(Player sender) {
			StationMenu menu = OpenMenu.of(sender, StationMenu.class, containerId);
			if (menu != null) {
				menu.change(trust, player);
			}
		}
	}

	/** Client to server: turn lockdown on or off. The state is sent, so two players cannot undo each other. */
	public record SetLockdown(int containerId, boolean locked) implements PlayerPayload {
		public static final Type<SetLockdown> TYPE = new Type<>(AppliedSynapse.id("station_lockdown"));
		public static final BufCodec<FriendlyByteBuf, SetLockdown> STREAM_CODEC = BufCodec.composite(
				BufCodecs.VAR_INT, SetLockdown::containerId,
				BufCodecs.BOOL, SetLockdown::locked,
				SetLockdown::new);

		@Override
		public Type<SetLockdown> type() {
			return TYPE;
		}

		@Override
		public void apply(Player sender) {
			StationMenu menu = OpenMenu.of(sender, StationMenu.class, containerId);
			if (menu != null) {
				menu.setLockdown(locked);
			}
		}
	}
}
