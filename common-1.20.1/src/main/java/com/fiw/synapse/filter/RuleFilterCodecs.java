package com.fiw.synapse.filter;

import java.util.List;

import com.fiw.synapse.codec.LenientCodecs;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleFilter;
import com.fiw.synapse.core.filter.RuleKind;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.FriendlyByteBuf;
import com.fiw.synapse.codec.BufCodecs;
import com.fiw.synapse.codec.BufCodec;

/** How a Rule Filter is saved on its item and sent to clients. */
public final class RuleFilterCodecs {
	private static final Codec<RuleKind> KIND = Codec.STRING.comapFlatMap(
			id -> RuleKind.byId(id).map(DataResult::success)
					.orElseGet(() -> DataResult.error(() -> "unknown rule kind " + id)),
			RuleKind::id);

	public static final Codec<Rule> RULE = RecordCodecBuilder.create(i -> i.group(
			KIND.fieldOf("kind").forGetter(Rule::kind),
			Codec.STRING.optionalFieldOf("text", "").forGetter(Rule::text),
			Codec.BOOL.optionalFieldOf("allow", true).forGetter(Rule::allow))
			.apply(i, Rule::of));

	public static final Codec<RuleFilter> CODEC = RecordCodecBuilder.create(i -> i.group(
			LenientCodecs.list(RULE, RuleFilter.MAX_RULES).optionalFieldOf("rules", List.of()).forGetter(RuleFilter::rules),
			Codec.BOOL.optionalFieldOf("invert", false).forGetter(RuleFilter::invert))
			.apply(i, RuleFilter::new));

	private static final BufCodec<FriendlyByteBuf, Rule> RULE_STREAM = BufCodec.composite(
			BufCodecs.VAR_INT, rule -> rule.kind().ordinal(),
			BufCodecs.stringUtf8(Rule.MAX_TEXT), Rule::text,
			BufCodecs.BOOL, Rule::allow,
			(kind, text, allow) -> Rule.of(RuleKind.values()[com.fiw.synapse.Numbers.clamp(kind, 0, RuleKind.values().length - 1)],
					text, allow));

	public static final BufCodec<FriendlyByteBuf, RuleFilter> STREAM_CODEC = BufCodec.composite(
			RULE_STREAM.apply(BufCodecs.list(RuleFilter.MAX_RULES)), RuleFilter::rules,
			BufCodecs.BOOL, RuleFilter::invert,
			RuleFilter::new);

	private RuleFilterCodecs() {
	}
}
