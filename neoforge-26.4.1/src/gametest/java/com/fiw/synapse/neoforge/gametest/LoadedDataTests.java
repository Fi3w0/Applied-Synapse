package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.ArrayList;
import java.util.List;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.milestone.Milestone;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Check the data the server actually loaded and the rewards a new player can earn. */
final class LoadedDataTests {
	private LoadedDataTests() {
	}

	static void dataAndDrops(GameTestHelper helper) {
		var level = helper.getLevel();
		var server = level.getServer();
		var recipes = server.getRecipeManager().getRecipes().stream()
				.filter(recipe -> recipe.id().identifier().getNamespace().equals(AppliedSynapse.MOD_ID)).count();
		var tables = server.reloadableRegistries().lookup().lookupOrThrow(Registries.LOOT_TABLE)
				.listElementIds().map(key -> key.identifier())
				.filter(id -> id.getNamespace().equals(AppliedSynapse.MOD_ID)).count();
		var itemTags = BuiltInRegistries.ITEM.getTags().map(tag -> tag.key())
				.filter(tag -> tag.location().getNamespace().equals(AppliedSynapse.MOD_ID)).count();
		var blockTags = BuiltInRegistries.BLOCK.getTags().map(tag -> tag.key())
				.filter(tag -> tag.location().getNamespace().equals(AppliedSynapse.MOD_ID)).count();
		check(helper, recipes == 40, "loaded " + recipes + " recipes");
		check(helper, tables == 7, "loaded " + tables + " loot tables");
		check(helper, itemTags == 2 && blockTags == 2, "loaded " + itemTags + " item and " + blockTags + " block tags");

		var pos = helper.absolutePos(new BlockPos(2, 2, 2));
		for (var block : BuiltInRegistries.BLOCK) {
			if (!BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(AppliedSynapse.MOD_ID)) {
				continue;
			}
			level.setBlockAndUpdate(pos, block.defaultBlockState());
			var drops = Block.getDrops(level.getBlockState(pos), level, pos, level.getBlockEntity(pos), null,
					ItemStack.EMPTY);
			check(helper, drops.size() == 1 && drops.getFirst().is(block.asItem()) && drops.getFirst().getCount() == 1,
					block + " dropped " + drops);
			level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
		}
		helper.succeed();
	}

	/** Trigger inventory criteria one stack at a time and use the same award path as each machine. */
	static void advancements(GameTestHelper helper) {
		var server = helper.getLevel().getServer();
		var player = TestConnections.join(helper, "Collector", packet -> {
		});
		try {
			List<ItemStack> stacks = new ArrayList<>();
			stacks.add(new ItemStack(Items.NETHERITE_INGOT));
			stacks.add(new ItemStack(Items.PUFFERFISH));
			for (var holder : server.getRecipeManager().getRecipes()) {
				if (holder.id().identifier().getNamespace().equals(AppliedSynapse.MOD_ID) && !holder.value().isSpecial()
						&& holder.value() instanceof CraftingRecipe recipe) {
					stacks.addAll(RecipeCraftTests.grids(recipe).getFirst().items());
				}
			}
			for (var item : BuiltInRegistries.ITEM) {
				if (BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(AppliedSynapse.MOD_ID)) {
					stacks.add(new ItemStack(item));
				}
			}
			for (var stack : stacks) {
				player.getInventory().setItem(0, stack.copy());
				player.inventoryMenu.broadcastChanges();
			}
			for (var milestone : Milestone.values()) {
				milestone.reach(player);
			}
			var all = server.getAdvancements().getAllAdvancements().stream()
					.filter(goal -> goal.id().getNamespace().equals(AppliedSynapse.MOD_ID)).toList();
			var missing = all.stream().filter(goal -> !player.getAdvancements().getOrStartProgress(goal).isDone())
					.map(goal -> goal.id().toString()).toList();
			check(helper, all.size() == 60, "loaded " + all.size() + " advancements");
			check(helper, missing.isEmpty(), "unearned advancements " + missing);
		} finally {
			server.getPlayerList().remove(player);
		}
		helper.succeed();
	}
}
