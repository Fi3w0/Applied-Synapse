package com.fiw.synapse.ring.feed;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.codec.EnumCodecs;
import com.fiw.synapse.core.ring.FeedMode;
import com.fiw.synapse.machine.OpenMenu;
import com.fiw.synapse.machine.PlayerPayload;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;

/** Client to server: a button of the food page. */
public record FeedPayload(int containerId, Choice choice) implements PlayerPayload {
	public static final Type<FeedPayload> TYPE = new Type<>(AppliedSynapse.id("auto_feed"));
	public static final StreamCodec<RegistryFriendlyByteBuf, FeedPayload> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, FeedPayload::containerId,
			EnumCodecs.of(Choice.class), FeedPayload::choice,
			FeedPayload::new);

	/** Each says what it shall be and not "the other one", so a second click on the way changes nothing. */
	public enum Choice {
		MODE_AUTO,
		MODE_FULL,
		MODE_SMART,
		NEVER_LISTED,
		ONLY_LISTED,
		PROTECT,
		DO_NOT_PROTECT;

		public static Choice of(FeedMode mode) {
			return switch (mode) {
				case AUTO -> MODE_AUTO;
				case FULL -> MODE_FULL;
				case SMART -> MODE_SMART;
			};
		}

		private FeedSettings on(FeedSettings settings) {
			return switch (this) {
				case MODE_AUTO -> settings.withMode(FeedMode.AUTO);
				case MODE_FULL -> settings.withMode(FeedMode.FULL);
				case MODE_SMART -> settings.withMode(FeedMode.SMART);
				case NEVER_LISTED -> settings.withOnlyListed(false);
				case ONLY_LISTED -> settings.withOnlyListed(true);
				case PROTECT -> settings.withProtect(true);
				case DO_NOT_PROTECT -> settings.withProtect(false);
			};
		}
	}

	@Override
	public Type<FeedPayload> type() {
		return TYPE;
	}

	@Override
	public void apply(Player player) {
		FeedMenu menu = OpenMenu.of(player, FeedMenu.class, containerId);
		if (menu != null) {
			menu.change(choice::on);
		}
	}
}
