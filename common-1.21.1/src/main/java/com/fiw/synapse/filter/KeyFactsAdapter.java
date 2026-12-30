package com.fiw.synapse.filter;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.fiw.synapse.core.filter.KeyFacts;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;

/**
 * Answers the rule questions for one AE key. Tags come through AE2, so the key types of add-ons
 * have them too, if the add-on tells AE2 about its tags.
 */
public final class KeyFactsAdapter implements KeyFacts {
	/** Any tag of each key type: it names the registry its tags are in, which AE2 does not tell. */
	private static final Map<AEKeyType, TagKey<?>> ANY_TAG = new ConcurrentHashMap<>();
	private static long tagSetBuilds;

	private final AEKey key;
	private final ItemStack stack;
	private Set<String> tags;

	public KeyFactsAdapter(AEKey key) {
		this.key = key;
		this.stack = key instanceof AEItemKey item ? item.getReadOnlyStack() : ItemStack.EMPTY;
	}

	/** Number of full tag-set materializations performed (for tests and diagnostics). */
	public static long tagSetBuilds() {
		return tagSetBuilds;
	}

	@Override
	public String id() {
		return key.getId().toString();
	}

	@Override
	public String modId() {
		return key.getModId();
	}

	@Override
	public boolean hasTag(String tag) {
		if (tags != null) {
			return tags.contains(tag);
		}
		TagKey<?> any = ANY_TAG.computeIfAbsent(key.getType(), type -> type.getTagNames().findFirst().orElse(null));
		ResourceLocation id = ResourceLocation.tryParse(tag);
		return any != null && id != null && key.isTagged(sibling(any, id));
	}

	private static <T> TagKey<T> sibling(TagKey<T> any, ResourceLocation id) {
		return TagKey.create(any.registry(), id);
	}

	@Override
	public Set<String> tags() {
		if (tags == null) {
			tagSetBuilds++;
			tags = tagsOf(key).map(ResourceLocation::toString).collect(Collectors.toUnmodifiableSet());
		}
		return tags;
	}

	/** Every tag of a key. Items and fluids know theirs; for the types of add-ons each tag is asked for. */
	public static Stream<ResourceLocation> tagsOf(AEKey key) {
		Stream<? extends TagKey<?>> tags = switch (key) {
			case AEItemKey item -> item.getReadOnlyStack().getItemHolder().tags();
			case AEFluidKey fluid -> BuiltInRegistries.FLUID.wrapAsHolder(fluid.getFluid()).tags();
			default -> key.getType().getTagNames().filter(key::isTagged);
		};
		return tags.map(TagKey::location);
	}

	@Override
	public boolean enchanted() {
		return !stack.isEmpty() && EnchantmentHelper.hasAnyEnchantments(stack);
	}

	@Override
	public boolean damaged() {
		return !stack.isEmpty() && stack.isDamaged();
	}

	@Override
	public boolean unstackable() {
		return !stack.isEmpty() && stack.getMaxStackSize() == 1;
	}

	@Override
	public boolean hasChangedComponents() {
		return key.hasComponents();
	}

	@Override
	public boolean hasChangedComponent(String component) {
		ResourceLocation id = ResourceLocation.tryParse(component);
		DataComponentType<?> type = id == null ? null : BuiltInRegistries.DATA_COMPONENT_TYPE.get(id);
		if (type == null) {
			return false;
		}
		if (key instanceof AEItemKey) {
			var patch = stack.getComponentsPatch().get(type);
			return patch != null && patch.isPresent();
		}
		return key.get(type) != null;
	}

	/** Any real potion contents, so water bottles and tipped arrows count, an empty potion does not. */
	@Override
	public boolean potion() {
		PotionContents contents = key.get(DataComponents.POTION_CONTENTS);
		return contents != null && !contents.equals(PotionContents.EMPTY);
	}
}
