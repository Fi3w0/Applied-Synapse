package com.fiw.synapse.stock;

import java.util.Optional;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.codec.EnumCodecs;
import com.fiw.synapse.machine.OpenMenu;
import com.fiw.synapse.machine.PlayerPayload;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;

import appeng.api.stacks.AEKey;

/** Client to server: one setting of one row of the open Stock Keeper, bound to the item shown on that row. */
public record StockRulePayload(int containerId, int row, Field field, int value, Optional<AEKey> expectedKey)
		implements PlayerPayload {
	public static final Type<StockRulePayload> TYPE = new Type<>(AppliedSynapse.id("stock_rule"));
	public static final StreamCodec<RegistryFriendlyByteBuf, StockRulePayload> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, StockRulePayload::containerId,
			ByteBufCodecs.VAR_INT, StockRulePayload::row,
			EnumCodecs.of(Field.class), StockRulePayload::field,
			ByteBufCodecs.VAR_INT, StockRulePayload::value,
			AEKey.OPTIONAL_STREAM_CODEC.map(Optional::ofNullable, key -> key.orElse(null)),
			StockRulePayload::expectedKey,
			StockRulePayload::new);

	public enum Field {
		TARGET, MAX, REFILL, CRAFT, VOID
	}

	public StockRulePayload(int containerId, int row, Field field, int value, AEKey expectedKey) {
		this(containerId, row, field, value, Optional.ofNullable(expectedKey));
	}

	@Override
	public Type<StockRulePayload> type() {
		return TYPE;
	}

	/** Applies only to the menu the sender really has open, can reach, and still matches the row's item. */
	@Override
	public void apply(Player player) {
		StockKeeperMenu menu = OpenMenu.of(player, StockKeeperMenu.class, containerId);
		if (menu != null) {
			menu.apply(row, field, value, expectedKey);
		}
	}
}
