package com.fiw.synapse.client.filter;

import java.util.stream.Stream;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleSyntaxException;
import com.fiw.synapse.core.filter.TagExpression;
import com.fiw.synapse.core.filter.TagIds;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import appeng.api.stacks.AEKeyType;
import appeng.api.stacks.AEKeyTypes;

/** Finds rules that read well but name something this game does not have, most often a slip of the keyboard. */
final class RuleCheck {
	private static final String KEY = "gui.applied_synapse.rule_filter.unknown.";

	private RuleCheck() {
	}

	/** What the rule names in vain, or null. */
	@Nullable
	static Component unknown(Rule rule) {
		if (rule.error() != null) {
			return null;
		}
		String text = rule.text();
		return switch (rule.kind()) {
			case ITEM -> onlyItemsAndFluids() && !isStored(TagIds.withNamespace(text)) ? Component.translatable(KEY + "item")
					: null;
			case MOD -> onlyItemsAndFluids() && stored().noneMatch(id -> id.getNamespace().equals(text))
					? Component.translatable(KEY + "mod") : null;
			case COMPONENT -> !text.isEmpty()
					&& !BuiltInRegistries.DATA_COMPONENT_TYPE.containsKey(ResourceLocation.parse(TagIds.withNamespace(text)))
							? Component.translatable(KEY + "component") : null;
			case TAG -> unknownTag(text);
			default -> null;
		};
	}

	/** Add-ons may store other things, whose names are not looked up here. */
	private static boolean onlyItemsAndFluids() {
		return AEKeyTypes.getAll().size() <= 2;
	}

	private static Stream<ResourceLocation> stored() {
		return Stream.concat(BuiltInRegistries.ITEM.keySet().stream(), BuiltInRegistries.FLUID.keySet().stream());
	}

	private static boolean isStored(String id) {
		ResourceLocation parsed = ResourceLocation.parse(id);
		return BuiltInRegistries.ITEM.containsKey(parsed) || BuiltInRegistries.FLUID.containsKey(parsed);
	}

	@Nullable
	private static Component unknownTag(String text) {
		try {
			for (String tag : TagExpression.parse(text).tags()) {
				ResourceLocation id = ResourceLocation.parse(tag);
				if (AEKeyTypes.getAll().stream().flatMap(AEKeyType::getTagNames)
						.noneMatch(known -> known.location().equals(id))) {
					return Component.translatable(KEY + "tag", "#" + tag);
				}
			}
		} catch (RuleSyntaxException e) {
			// The rule itself already says so.
		}
		return null;
	}
}
