package com.fiw.synapse.gametest;

import static com.fiw.synapse.gametest.StockKeeperTests.check;

import java.util.List;
import java.util.stream.IntStream;

import com.fiw.synapse.holo.HoloContent;
import com.fiw.synapse.holo.HoloTerminalBlock;
import com.fiw.synapse.stock.StockContent;
import com.fiw.synapse.wrench.SynapseWrenchItem;
import com.fiw.synapse.wrench.WrenchContent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import appeng.core.definitions.AEBlocks;

/** The Synapse Wrench as wrench, weapon, pickaxe and axe, and what an enchanting table and anvil may put on it. */
final class SynapseWrenchTests {
	private static final BlockPos POS = new BlockPos(2, 1, 2);

	private SynapseWrenchTests() {
	}

	/** Takes down AE2's blocks and ours when sneaking, and turns them when not. */
	static void wrenches(GameTestHelper helper) {
		for (Block block : List.of(AEBlocks.DRIVE.block(), StockContent.block.get())) {
			helper.setBlock(POS, block);
			ServerPlayer player = SecurityNetwork.player(helper, "synapse_wrench");
			WrenchTests.click(helper, player, POS, true, wrench());
			check(helper, helper.getBlockState(POS).isAir(), block + " is still there");
		}
		helper.setBlock(POS, HoloContent.block.get());
		var before = helper.getBlockState(POS).getValue(HoloTerminalBlock.FACING);
		WrenchTests.click(helper, SecurityNetwork.player(helper, "synapse_wrench"), POS, false, wrench());
		check(helper, helper.getBlockState(POS).getValue(HoloTerminalBlock.FACING) == before.getClockWise(), "did not turn");
		check(helper, wrench().is(TagKey.create(Registries.ITEM, new ResourceLocation(Loader.TAGS, Loader.WRENCHES))),
				"not in the wrench tag other mods read");
		helper.succeed();
	}

	/** 5 damage, 3,122 durability, one point a hit. */
	static void fights(GameTestHelper helper) {
		ServerPlayer player = SecurityNetwork.player(helper, "synapse_fighter");
		ItemStack wrench = wrench();
		check(helper, wrench.getMaxDamage() == SynapseWrenchItem.DURABILITY
				&& wrench.getMaxDamage() == 2 * new ItemStack(Items.DIAMOND_PICKAXE).getMaxDamage(), "durability " + wrench.getMaxDamage());
		double[] damage = { player.getAttributeBaseValue(Attributes.ATTACK_DAMAGE) };
		wrench.getAttributeModifiers(EquipmentSlot.MAINHAND).forEach((attribute, modifier) -> {
			if (attribute == Attributes.ATTACK_DAMAGE) {
				damage[0] += modifier.getAmount();
			}
		});
		check(helper, damage[0] == 5, "damage " + damage[0]);
		var pig = helper.spawnWithNoFreeWill(EntityType.PIG, POS);
		wrench.hurtEnemy(pig, player);
		check(helper, wrench.getDamageValue() == 1, "a hit costs " + wrench.getDamageValue());
		helper.succeed();
	}

	/** Mines what an iron pickaxe or an iron axe mines, as fast, and nothing harder. */
	static void mines(GameTestHelper helper) {
		for (Block block : List.of(Blocks.STONE, Blocks.DIAMOND_ORE, Blocks.OBSIDIAN, Blocks.ANCIENT_DEBRIS, Blocks.DIRT,
				Blocks.OAK_LOG, Blocks.CRAFTING_TABLE, Blocks.PUMPKIN, Blocks.GLASS)) {
			var state = block.defaultBlockState();
			ItemStack iron = new ItemStack(state.is(BlockTags.MINEABLE_WITH_AXE) ? Items.IRON_AXE : Items.IRON_PICKAXE);
			check(helper, wrench().isCorrectToolForDrops(state) == iron.isCorrectToolForDrops(state), "drops of " + block);
			check(helper, wrench().getDestroySpeed(state) == iron.getDestroySpeed(state), "speed on " + block);
		}
		helper.succeed();
	}

	/** Weapon enchantments, Unbreaking, Mending and Silk Touch and Efficiency go on; Fortune does not. */
	static void enchants(GameTestHelper helper) {
		for (var key : List.of(Enchantments.SHARPNESS, Enchantments.SMITE, Enchantments.MOB_LOOTING, Enchantments.FIRE_ASPECT,
				Enchantments.KNOCKBACK, Enchantments.UNBREAKING, Enchantments.MENDING, Enchantments.SILK_TOUCH,
				Enchantments.BLOCK_EFFICIENCY)) {
			check(helper, takes(helper, key), "does not take " + key);
		}
		for (var key : List.of(Enchantments.BLOCK_FORTUNE, Enchantments.ALL_DAMAGE_PROTECTION, Enchantments.POWER_ARROWS)) {
			check(helper, !takes(helper, key), "takes " + key);
		}
		check(helper, wrench().isEnchantable(), "an enchanting table refuses it");
		helper.succeed();
	}

	/** Strips a log and takes the wax off copper, for one point each; a click on stone does nothing. */
	static void strips(GameTestHelper helper) {
		ServerPlayer player = SecurityNetwork.player(helper, "synapse_stripper");
		ItemStack wrench = wrench();
		helper.setBlock(POS, Blocks.OAK_LOG);
		WrenchTests.click(helper, player, POS, false, wrench);
		check(helper, helper.getBlockState(POS).is(Blocks.STRIPPED_OAK_LOG), "log is " + helper.getBlockState(POS));
		helper.setBlock(POS, Blocks.WAXED_COPPER_BLOCK);
		WrenchTests.click(helper, player, POS, false, wrench);
		check(helper, helper.getBlockState(POS).is(Blocks.COPPER_BLOCK), "copper is " + helper.getBlockState(POS));
		helper.setBlock(POS, Blocks.STONE);
		WrenchTests.click(helper, player, POS, false, wrench);
		check(helper, helper.getBlockState(POS).is(Blocks.STONE), "stone changed");
		check(helper, player.getMainHandItem().getDamageValue() == 2, "costs " + player.getMainHandItem().getDamageValue());
		helper.succeed();
	}

	/** Efficiency stops at 3: from a book of 5, from two wrenches of 3 and from the table. A pickaxe still gets 5. */
	static void efficiencyLimit(GameTestHelper helper) {
		var efficiency = Enchantments.BLOCK_EFFICIENCY;
		ItemStack book = EnchantedBookItem.createForEnchantment(new EnchantmentInstance(efficiency, 5));
		ItemStack three = wrench();
		three.enchant(efficiency, 3);
		check(helper, level(anvil(helper, wrench(), book)) == 3, "a book of 5 gives another level");
		check(helper, level(anvil(helper, three, three.copy())) == 3, "3 and 3 give another level");
		check(helper, level(anvil(helper, new ItemStack(Items.IRON_PICKAXE), book)) == 5,
				"a pickaxe is limited too");
		ItemStack five = wrench();
		five.enchant(efficiency, 5);
		ItemStack unbreaking = EnchantedBookItem.createForEnchantment(new EnchantmentInstance(Enchantments.UNBREAKING, 1));
		check(helper, level(anvil(helper, five, unbreaking)) == 3, "a level another mod put on stays on");
		int most = 0;
		for (int cost = 1; cost <= 60; cost++) {
			for (var offer : EnchantmentHelper.getAvailableEnchantmentResults(cost, wrench(), true)) {
				most = offer.enchantment == efficiency ? Math.max(most, offer.level) : most;
			}
		}
		check(helper, most == 3, "the table offers " + most);
		helper.succeed();
	}

	private static ItemStack anvil(GameTestHelper helper, ItemStack left, ItemStack right) {
		ServerPlayer player = SecurityNetwork.player(helper, "synapse_smith");
		player.giveExperienceLevels(100);
		var menu = new AnvilMenu(1, player.getInventory(), ContainerLevelAccess.NULL);
		menu.getSlot(0).set(left.copy());
		menu.getSlot(1).set(right.copy());
		menu.createResult();
		return menu.getSlot(2).getItem();
	}

	private static int level(ItemStack stack) {
		return EnchantmentHelper.getItemEnchantmentLevel(Enchantments.BLOCK_EFFICIENCY, stack);
	}

	private static boolean takes(GameTestHelper helper, Enchantment enchantment) {
		boolean anvil = enchantment.canEnchant(wrench());
		check(helper, anvil || !onTable(enchantment), "the table gives what the anvil refuses: " + enchantment);
		return anvil;
	}

	/** Whether an enchanting table of any strength may offer this. */
	private static boolean onTable(Enchantment enchantment) {
		return IntStream.rangeClosed(1, 60).anyMatch(power -> EnchantmentHelper.getAvailableEnchantmentResults(power, wrench(), true)
				.stream().anyMatch(offer -> offer.enchantment == enchantment));
	}

	private static ItemStack wrench() {
		return new ItemStack(WrenchContent.wrench.get());
	}
}
