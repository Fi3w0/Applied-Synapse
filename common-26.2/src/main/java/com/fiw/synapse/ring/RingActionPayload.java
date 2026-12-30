package com.fiw.synapse.ring;

import java.util.ArrayList;
import java.util.List;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.codec.EnumCodecs;
import com.fiw.synapse.core.admin.FeatureId;
import com.fiw.synapse.machine.PlayerPayload;
import com.fiw.synapse.ring.feed.FeedMenu;

import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;

/** Client to server: a ring key or a button on the ring screen. */
public record RingActionPayload(Action action, int index, String text) implements PlayerPayload {
	public static final Type<RingActionPayload> TYPE = new Type<>(AppliedSynapse.id("ring_action"));
	public static final StreamCodec<RegistryFriendlyByteBuf, RingActionPayload> STREAM_CODEC = StreamCodec.composite(
			EnumCodecs.of(Action.class), RingActionPayload::action,
			ByteBufCodecs.VAR_INT, RingActionPayload::index,
			ByteBufCodecs.stringUtf8(Waypoint.MAX_NAME), RingActionPayload::text,
			RingActionPayload::new);

	public enum Action {
		OPEN_SCREEN,
		/** Opens the page of the Auto-feed Card in the worn ring. */
		FOOD_PAGE,
		/** {@code index} is the {@link RingCard} ordinal. */
		TOGGLE_CARD,
		TOGGLE_TIPPED_ARROWS,
		/** Saves the player's position under {@code text}. */
		ADD_WAYPOINT,
		/**
		 * Removes the waypoint {@code index} if it is still called {@code text}: a second click before the
		 * list on screen has changed must not take the next one.
		 */
		REMOVE_WAYPOINT,
		MARK,
		QUICK_DEPOSIT,
		LOADOUT_SAVE,
		LOADOUT_REFILL,
		LOCKDOWN
	}

	public static RingActionPayload of(Action action) {
		return new RingActionPayload(action, 0, "");
	}

	@Override
	public Type<RingActionPayload> type() {
		return TYPE;
	}

	@Override
	public void apply(Player player) {
		if (!RingNetwork.canAct(player)) {
			return;
		}
		if (refused(player, FeatureId.ME_RING) || refused(player, switch (action) {
			case ADD_WAYPOINT, REMOVE_WAYPOINT -> FeatureId.WAYPOINTS;
			case MARK -> FeatureId.TEAM_MARKS;
			default -> FeatureId.ME_RING;
		})) {
			return;
		}
		switch (action) {
			case OPEN_SCREEN -> {
				MeRingItem.wearHeld(player);
				RingMenu.open(player);
			}
			case FOOD_PAGE -> {
				WornStack worn = Rings.worn(player);
				if (worn != null && MeRingItem.installed(worn.stack(), RingCard.AUTO_FEED)) {
					player.openMenu(new SimpleMenuProvider((id, inventory, opener) -> FeedMenu.inRing(id, inventory),
							RingContent.card(RingCard.AUTO_FEED).getDefaultInstance().getHoverName()));
				}
			}
			case MARK -> {
				RingNetwork network = RingNetwork.connect(player);
				if (network != null) {
					TeamMarks.toggle(network);
				} else {
					player.sendOverlayMessage(RingNetwork.whyNot(player));
				}
			}
			case QUICK_DEPOSIT -> player.sendOverlayMessage(QuickDeposit.press(player));
			case LOADOUT_SAVE -> player.sendOverlayMessage(Loadout.save(player));
			case LOADOUT_REFILL -> player.sendOverlayMessage(Loadout.refill(player));
			case LOCKDOWN -> RingLockdown.toggle(player);
			default -> editRing(player);
		}
		RingService.answer(player);
	}

	/** True, after telling the player, when an admin switched the feature off. */
	private static boolean refused(Player player, FeatureId feature) {
		if (FeatureToggleManager.isEnabled(feature)) {
			return false;
		}
		player.sendOverlayMessage(FeatureToggleManager.disabledMessage(feature.id()));
		return true;
	}

	private void editRing(Player player) {
		WornStack worn = Rings.worn(player);
		if (worn == null) {
			player.sendOverlayMessage(RingNetwork.whyNot(player));
			return;
		}
		var ring = worn.stack();
		RingOptions options = MeRingItem.options(ring);
		List<Waypoint> waypoints = new ArrayList<>(MeRingItem.waypoints(ring));
		switch (action) {
			case TOGGLE_CARD -> {
				if (index >= 0 && index < RingCard.values().length) {
					MeRingItem.setOptions(ring, options.toggle(RingCard.values()[index]));
				}
			}
			case TOGGLE_TIPPED_ARROWS -> MeRingItem.setOptions(ring, options.withTippedArrows(!options.tippedArrows()));
			case ADD_WAYPOINT -> {
				String name = text.strip();
				if (waypoints.size() >= Waypoint.MAX) {
					player.sendOverlayMessage(Component.translatable("ring.applied_synapse.waypoints_full", Waypoint.MAX));
					return;
				}
				if (name.isEmpty()) {
					return;
				}
				waypoints.add(new Waypoint(name, GlobalPos.of(player.level().dimension(), player.blockPosition())));
				MeRingItem.setWaypoints(ring, waypoints);
			}
			case REMOVE_WAYPOINT -> {
				if (index < 0 || index >= waypoints.size() || !waypoints.get(index).name().equals(text)) {
					return;
				}
				waypoints.remove(index);
				MeRingItem.setWaypoints(ring, waypoints);
			}
			default -> {
				return;
			}
		}
		worn.save();
	}
}
