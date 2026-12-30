package com.fiw.synapse.filter;

import com.fiw.synapse.codec.KeyStacks;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.fiw.synapse.core.filter.KeyFacts;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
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
	private static final Map<AEKeyType, TagKey<?>> ANY_TAG = new ConcurrentHashMap<>();
	private static long tagSetBuilds;

	private final AEKey key;
	private final ItemStack stack;
	private Set<String> tags;

	public KeyFactsAdapter(AEKey key) {
		this.key = key;
		this.stack = key instanceof AEItemKey item ? KeyStacks.of(item) : ItemStack.EMPTY;
	}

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

	public static Stream<ResourceLocation> tagsOf(AEKey key) {
		Stream<? extends TagKey<?>> tags;
		if (key instanceof AEItemKey item) {
			tags = KeyStacks.of(item).getItemHolder().tags();
		} else if (key instanceof AEFluidKey fluid) {
			tags = BuiltInRegistries.FLUID.wrapAsHolder(fluid.getFluid()).tags();
		} else {
			tags = key.getType().getTagNames().filter(key::isTagged);
		}
		return tags.map(TagKey::location);
	}

	@Override
	public boolean enchanted() {
		return !stack.isEmpty() && !EnchantmentHelper.getEnchantments(stack).isEmpty();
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
		if (key instanceof AEItemKey item) {
			return item.hasTag() && !(item.getTag().size() == 1 && isNew(item.getTag()));
		}
		if (key instanceof AEFluidKey fluid) {
			return fluid.hasTag();
		}
		return false;
	}

	/** Every tool is made with "Damage: 0" here, which says nothing. */
	private static boolean isNew(CompoundTag tag) {
		return tag.contains("Damage", Tag.TAG_ANY_NUMERIC) && tag.getInt("Damage") == 0;
	}

	@Override
	public boolean hasChangedComponent(String component) {
		CompoundTag tag = key instanceof AEItemKey item ? item.getTag()
				: key instanceof AEFluidKey fluid ? fluid.getTag() : null;
		if (tag == null) {
			return false;
		}
		// Names as this Minecraft saves them have capitals and no namespace, such as SkullOwner; a rule has neither.
		for (String saved : tag.getAllKeys()) {
			if (saved.equals("Damage") && isNew(tag)) {
				continue;
			}
			if (component.equalsIgnoreCase(saved.indexOf(':') < 0 ? "minecraft:" + saved : saved)) {
				return true;
			}
		}
		return switch (component) {
			case "minecraft:custom_name", "custom_name" -> !stack.isEmpty() && stack.hasCustomHoverName();
			case "minecraft:enchantments", "enchantments" -> !stack.isEmpty() && stack.isEnchanted();
			case "minecraft:stored_enchantments", "stored_enchantments" -> tag.contains("StoredEnchantments");
			case "minecraft:damage", "damage" -> !stack.isEmpty() && stack.isDamaged();
			case "minecraft:potion_contents", "potion_contents" -> potion();
			case "minecraft:lore", "lore" -> tag.getCompound("display").contains("Lore");
			case "minecraft:dyed_color", "dyed_color" -> tag.getCompound("display").contains("color");
			case "minecraft:trim", "trim" -> tag.contains("Trim");
			case "minecraft:unbreakable", "unbreakable" -> tag.getBoolean("Unbreakable");
			case "minecraft:custom_data", "custom_data" -> !tag.isEmpty();
			default -> false;
		};
	}

	@Override
	public boolean potion() {
		if (stack.isEmpty()) {
			return false;
		}
		return PotionUtils.getPotion(stack) != Potions.EMPTY || !PotionUtils.getCustomEffects(stack).isEmpty();
	}
}
