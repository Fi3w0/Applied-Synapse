package com.fiw.synapse.gametest;

import static com.fiw.synapse.gametest.StockKeeperTests.check;

import java.util.List;

import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleFilter;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.filter.KeyRuleFilter;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;

/** Edge cases in tag expression parsing and rule evaluation against real items and fluids. */
final class EdgeFilterTests {
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);
	private static final AEItemKey GOLD = AEItemKey.of(Items.GOLD_INGOT);
	private static final AEFluidKey WATER = AEFluidKey.of(Fluids.WATER);

	static void tagExpressionEdges(GameTestHelper helper) {
		// Malformed tags with empty namespace, empty path, or slash in namespace must be rejected,
		// so negating them cannot accidentally match every item in the game.
		for (String bad : new String[] { "#:ingots", "#c:", ":", "!#c:", "#a/b:ingots", "# forge:ingots", "()",
				"#" + Loader.TAGS + ":ingots)", "& #" + Loader.TAGS + ":ingots", "#" + Loader.TAGS + ":ingots & !", "#" + Loader.TAGS + ":ingots & | #" + Loader.TAGS + ":dusts" }) {
			Rule rule = Rule.of(RuleKind.TAG, bad, true);
			check(helper, rule.error() != null, "bad expression accepted: " + bad);
			check(helper, !single(rule).allows(IRON), "bad expression matched iron: " + bad);
		}

		// Valid nested parentheses, double negation, and wildcards across namespaces and fluids.
		check(helper, single(Rule.of(RuleKind.TAG, "((!!#" + Loader.TAGS + ":ingots))", true)).allows(IRON), "double negation failed");
		check(helper, single(Rule.of(RuleKind.TAG, "*:ingots", true)).allows(IRON), "*:ingots missed iron");
		check(helper, single(Rule.of(RuleKind.TAG, "*:*", true)).allows(WATER), "*:* missed water");
		KeyRuleFilter nonGoldIngot = new KeyRuleFilter(new RuleFilter(List.of(
				Rule.of(RuleKind.TAG, "#" + Loader.TAGS + ":ingots/* & !#" + Loader.TAGS + ":ingots/gold", true)), false));
		check(helper, nonGoldIngot.allows(IRON), "non-gold ingot denied iron");
		check(helper, !nonGoldIngot.allows(GOLD), "non-gold ingot allowed gold");

		// Malformed ITEM, MOD, and COMPONENT rules report an error and never match.
		for (Rule bad : new Rule[] { Rule.of(RuleKind.ITEM, ":iron_ingot", true),
				Rule.of(RuleKind.ITEM, "minecraft:", true), Rule.of(RuleKind.ITEM, "a:b:c", true),
				Rule.of(RuleKind.MOD, "mine craft", true), Rule.of(RuleKind.COMPONENT, ":custom_name", true),
				Rule.of(RuleKind.COMPONENT, "minecraft:", true) }) {
			check(helper, bad.error() != null, "bad rule accepted: " + bad);
			check(helper, !single(bad).allows(IRON), "bad rule matched: " + bad);
		}

		// Adversarial multi-wildcard expression finishes quickly without regex backtracking.
		String adversarial = "#c:" + "i*".repeat(25) + "z";
		KeyRuleFilter wild = single(Rule.of(RuleKind.TAG, adversarial, true));
		long start = System.nanoTime();
		check(helper, !wild.allows(IRON), "adversarial wildcard matched iron");
		long elapsedMs = (System.nanoTime() - start) / 1_000_000L;
		check(helper, elapsedMs < 500, "adversarial wildcard took " + elapsedMs + " ms");

		// With invert enabled, a broken deny rule never matches so the key falls through to allow.
		KeyRuleFilter inverted = new KeyRuleFilter(new RuleFilter(List.of(Rule.of(RuleKind.TAG, "#c:", false)), true));
		check(helper, inverted.allows(IRON), "broken deny rule blocked inverted fallback");
		helper.succeed();
	}

	private static KeyRuleFilter single(Rule rule) {
		return new KeyRuleFilter(new RuleFilter(List.of(rule), false));
	}

	private EdgeFilterTests() {
	}
}
