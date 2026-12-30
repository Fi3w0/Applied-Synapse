package com.fiw.synapse.filter;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.codec.EnumCodecs;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.machine.OpenMenu;
import com.fiw.synapse.machine.PlayerPayload;

import net.minecraft.network.FriendlyByteBuf;
import com.fiw.synapse.codec.BufCodecs;
import com.fiw.synapse.codec.BufCodec;
import net.minecraft.world.entity.player.Player;

/**
 * Client to server: one edit of the open Rule Filter. ADD carries the new rule; the row edits carry
 * the rule the player saw on that row, so another player's edit cannot turn them on the wrong rule.
 * INVERT carries the wanted answer in {@code allow}.
 */
public record RuleFilterPayload(int containerId, Op op, int row, RuleKind kind, String text, boolean allow)
		implements PlayerPayload {
	public static final Type<RuleFilterPayload> TYPE = new Type<>(AppliedSynapse.id("rule_filter"));
	public static final BufCodec<FriendlyByteBuf, RuleFilterPayload> STREAM_CODEC = BufCodec.composite(
			BufCodecs.VAR_INT, RuleFilterPayload::containerId,
			EnumCodecs.of(Op.class), RuleFilterPayload::op,
			BufCodecs.VAR_INT, RuleFilterPayload::row,
			EnumCodecs.of(RuleKind.class), RuleFilterPayload::kind,
			BufCodecs.stringUtf8(Rule.MAX_TEXT), RuleFilterPayload::text,
			BufCodecs.BOOL, RuleFilterPayload::allow,
			RuleFilterPayload::new);

	public static RuleFilterPayload add(int containerId, RuleKind kind, String text, boolean allow) {
		return new RuleFilterPayload(containerId, Op.ADD, 0, kind, text, allow);
	}

	/** An edit of the rule {@code seen} on {@code row}. */
	public static RuleFilterPayload edit(int containerId, Op op, int row, Rule seen) {
		return new RuleFilterPayload(containerId, op, row, seen.kind(), seen.text(), seen.allow());
	}

	public static RuleFilterPayload invert(int containerId, boolean wanted) {
		return new RuleFilterPayload(containerId, Op.INVERT, 0, RuleKind.ITEM, "", wanted);
	}

	public enum Op {
		ADD, REMOVE, UP, DOWN, TOGGLE, INVERT
	}

	@Override
	public Type<RuleFilterPayload> type() {
		return TYPE;
	}

	@Override
	public void apply(Player player) {
		RuleFilterMenu menu = OpenMenu.of(player, RuleFilterMenu.class, containerId);
		if (menu != null) {
			menu.apply(op, row, Rule.of(kind, text, allow));
		}
	}
}
