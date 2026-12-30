package com.fiw.synapse.client.filter;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.fiw.synapse.filter.KeyFactsAdapter;

import net.minecraft.world.item.ItemStack;

import appeng.api.behaviors.ContainerItemStrategies;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;

/** The tags of the item in the picker, sorted, then those of what it holds (the water of a bucket). */
final class TagSource {
	private TagSource() {
	}

	static List<String> tagsOf(ItemStack stack) {
		if (stack.isEmpty()) {
			return List.of();
		}
		Set<String> tags = named(AEItemKey.of(stack));
		GenericStack contained = ContainerItemStrategies.getContainedStack(stack);
		if (contained != null) {
			tags.addAll(named(contained.what()));
		}
		return List.copyOf(tags);
	}

	/** In the order of the alphabet. */
	private static Set<String> named(AEKey key) {
		return KeyFactsAdapter.tagsOf(key).map(id -> "#" + id).sorted()
				.collect(Collectors.toCollection(LinkedHashSet::new));
	}
}
