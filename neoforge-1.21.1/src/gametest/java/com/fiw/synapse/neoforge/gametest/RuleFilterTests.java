package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.List;

import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleFilter;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.filter.FilterContent;
import com.fiw.synapse.filter.KeyRuleFilter;
import com.fiw.synapse.filter.RuleFilterCodecs;
import com.fiw.synapse.filter.RuleFilterItem;
import com.fiw.synapse.filter.RuleFilterMenu;
import com.fiw.synapse.filter.RuleFilterPayload.Op;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.material.Fluids;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;

/** The Rule Filter card on a real server: real tags and components, the menu, saving. */
final class RuleFilterTests {
	/** A gear filter plus each item-state kind, decided on real items. */
	static void rulesOnRealItems(GameTestHelper helper) {
		var enchantments = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
		ItemStack book = net.minecraft.world.item.EnchantedBookItem.createForEnchantment(
				new net.minecraft.world.item.enchantment.EnchantmentInstance(enchantments.getOrThrow(Enchantments.MENDING), 1));
		ItemStack sword = new ItemStack(Items.IRON_SWORD);
		sword.setDamageValue(10);
		ItemStack named = new ItemStack(Items.DIRT);
		named.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("x"));
		ItemStack arrow = PotionContents.createItemStack(Items.TIPPED_ARROW, Potions.SWIFTNESS);

		KeyRuleFilter armour = new KeyRuleFilter(new RuleFilter(List.of(
				Rule.of(RuleKind.ITEM, "minecraft:netherite_helmet", false),
				Rule.of(RuleKind.TAG, "#c:armors & !#minecraft:foot_armor", true)), false));
		check(helper, armour.allows(AEItemKey.of(Items.IRON_HELMET)), "iron helmet denied");
		check(helper, !armour.allows(AEItemKey.of(Items.NETHERITE_HELMET)), "netherite helmet allowed");
		check(helper, !armour.allows(AEItemKey.of(Items.WOLF_ARMOR)), "#c:armors includes wolf armor");
		check(helper, !armour.allows(AEItemKey.of(Items.IRON_HORSE_ARMOR)), "horse armor allowed");
		check(helper, !armour.allows(AEItemKey.of(Items.IRON_BOOTS)), "boots allowed");
		check(helper, !armour.allows(AEItemKey.of(Items.DIRT)), "dirt allowed with no matching rule");

		check(helper, single(RuleKind.ENCHANTED, "").allows(AEItemKey.of(book)), "an enchanted book is not enchanted");
		check(helper, !single(RuleKind.ENCHANTED, "").allows(AEItemKey.of(Items.BOOK)), "a plain book is enchanted");
		check(helper, single(RuleKind.DAMAGED, "").allows(AEItemKey.of(sword)), "a damaged sword is not damaged");
		check(helper, single(RuleKind.UNSTACKABLE, "").allows(AEItemKey.of(sword)), "a sword stacks");
		check(helper, single(RuleKind.COMPONENT, "custom_name").allows(AEItemKey.of(named)), "the name is not seen");
		check(helper, !single(RuleKind.COMPONENT, "").allows(AEItemKey.of(Items.DIRT)), "plain dirt has data");
		check(helper, single(RuleKind.POTION, "").allows(AEItemKey.of(arrow)), "a tipped arrow is not a potion");
		check(helper, !single(RuleKind.POTION, "").allows(AEItemKey.of(Items.ARROW)), "an arrow is a potion");
		check(helper, single(RuleKind.MOD, "minecraft").allows(AEItemKey.of(Items.DIRT)), "dirt is not from minecraft");
		check(helper, single(RuleKind.TAG, "#c:ingots/*").allows(AEItemKey.of(Items.IRON_INGOT)), "wildcard missed");
		check(helper, single(RuleKind.TAG, "#minecraft:water").allows(AEFluidKey.of(Fluids.WATER)),
				"fluid tags are not read");
		// Negative: an unreadable expression never matches, even with invert off and a matching tag in it.
		check(helper, !single(RuleKind.TAG, "#c:ingots &").allows(AEItemKey.of(Items.IRON_INGOT)),
				"a broken rule matched");
		helper.succeed();
	}

	/** Edits through the menu land on the held card; the picker never takes the item; saving keeps it all. */
	static void menuEditsTheHeldCard(GameTestHelper helper) {
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(FilterContent.item.get()));
		var menu = new RuleFilterMenu(1, player.getInventory());
		menu.setCarried(new ItemStack(Items.IRON_INGOT, 5));
		menu.clicked(0, 0, ClickType.PICKUP, player);
		check(helper, menu.getCarried().getCount() == 5, "the picker took the item");
		check(helper, menu.pickerItem().is(Items.IRON_INGOT), "the picker shows nothing");
		menu.apply(Op.ADD, 0, Rule.of(RuleKind.TAG, "#c:ingots", true));
		menu.apply(Op.ADD, 0, Rule.of(RuleKind.ITEM, "minecraft:gold_ingot", false));
		menu.apply(Op.UP, 1, Rule.of(RuleKind.ITEM, "minecraft:gold_ingot", false));
		menu.apply(Op.TOGGLE, 1, Rule.of(RuleKind.TAG, "#c:ingots", true));
		menu.apply(Op.INVERT, 0, Rule.of(RuleKind.ITEM, "", true));
		RuleFilter filter = RuleFilterItem.filter(player.getMainHandItem());
		check(helper, filter.rules().size() == 2, "rules: " + filter.rules());
		check(helper, filter.rules().get(0).kind() == RuleKind.ITEM && !filter.rules().get(0).allow(),
				"first rule: " + filter.rules().get(0));
		check(helper, !filter.rules().get(1).allow() && filter.invert(), "toggle or invert lost: " + filter);
		// The held card's own hotbar slot cannot be picked up while the screen is open.
		int heldSlot = 1 + player.getInventory().selected;
		menu.setCarried(ItemStack.EMPTY);
		menu.clicked(heldSlot, 0, ClickType.PICKUP, player);
		check(helper, menu.getCarried().isEmpty() && menu.stillValid(player), "the held card moved");
		// Nor swapped away with its hotbar key over another slot.
		menu.clicked(heldSlot + 5, player.getInventory().selected, ClickType.SWAP, player);
		check(helper, menu.stillValid(player), "a hotbar key swapped the held card away");

		var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
		var saved = RuleFilterCodecs.CODEC.encodeStart(ops, filter).getOrThrow();
		check(helper, RuleFilterCodecs.CODEC.parse(ops, saved).getOrThrow().equals(filter), "saving changed it");
		ItemStack copy = player.getMainHandItem().copy();
		check(helper, RuleFilterItem.filter(copy).equals(filter), "the component did not copy");
		helper.succeed();
	}

	private static KeyRuleFilter single(RuleKind kind, String text) {
		return new KeyRuleFilter(new RuleFilter(List.of(Rule.of(kind, text, true)), false));
	}

	private RuleFilterTests() {
	}
}
