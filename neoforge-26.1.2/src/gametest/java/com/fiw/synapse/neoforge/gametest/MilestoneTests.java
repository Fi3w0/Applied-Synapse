package com.fiw.synapse.neoforge.gametest;

import java.util.ArrayList;
import java.util.List;

import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.milestone.Milestone;
import com.fiw.synapse.stock.StockContent;

import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** The advancements tab: all of it loads, and both ways to earn one work. */
final class MilestoneTests {
	private static final int SHOWN = 21;

	/** Every file loaded, hangs on the tab's root and has its texts; every milestone in code has a file. */
	static void allLoad(GameTestHelper helper) {
		List<String> problems = new ArrayList<>();
		var advancements = helper.getLevel().getServer().getAdvancements();
		int shown = 0;
		for (AdvancementHolder holder : advancements.getAllAdvancements()) {
			if (!holder.id().getNamespace().equals(AppliedSynapse.MOD_ID) || holder.value().display().isEmpty()) {
				continue;
			}
			shown++;
			var display = holder.value().display().get();
			var node = advancements.tree().get(holder);
			if (node == null || !node.root().holder().id().equals(id("root"))) {
				problems.add(holder.id() + " is not on the tab");
			}
			for (Component text : List.of(display.getTitle(), display.getDescription())) {
				if (!(text.getContents() instanceof TranslatableContents words)
						|| !Language.getInstance().has(words.getKey())) {
					problems.add(holder.id() + " has no text");
				}
			}
		}
		if (shown != SHOWN) {
			problems.add(shown + " advancements on the tab, expected " + SHOWN);
		}
		for (Milestone milestone : Milestone.values()) {
			if (advancements.get(milestone.id()) == null) {
				problems.add("no file for " + milestone);
			}
		}
		helper.assertTrue(problems.isEmpty(), Component.literal(String.join("; ", problems)));
		helper.succeed();
	}

	/** A milestone is given by code; one for an item when the item is in the inventory. */
	static void areEarned(GameTestHelper helper) {
		ServerPlayer player = TestConnections.join(helper, "Milestones", packet -> {
		});
		helper.startSequence()
				.thenExecute(() -> {
					expect(helper, player, Milestone.TIMBER.id(), false);
					Milestone.TIMBER.reach(player);
					expect(helper, player, Milestone.TIMBER.id(), true);
					expect(helper, player, Milestone.LOCKDOWN.id(), false);
					player.getInventory().add(new ItemStack(StockContent.block.get()));
					player.inventoryMenu.broadcastChanges();
				})
				.thenWaitUntil(() -> expect(helper, player, id("stock_keeper"), true))
				.thenExecute(() -> player.level().getServer().getPlayerList().remove(player))
				.thenSucceed();
	}

	/** A felled tree counts too when its last leaves decay before the plane takes them. */
	static void decayedTreeCounts(GameTestHelper helper) {
		FarmingTestRig rig = new FarmingTestRig(helper, new BlockPos(1, 2, 2), Direction.EAST, true);
		ServerPlayer player = TestConnections.join(helper, "Forester", packet -> {
		});
		rig.plane.getMainNode().setOwningPlayer(player);
		var leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
		rig.set(2, 1, 2, Blocks.DIRT);
		for (int y = 2; y <= 5; y++) {
			rig.set(2, y, 2, Blocks.OAK_LOG);
		}
		rig.set(1, 5, 2, leaves);
		rig.set(3, 5, 2, leaves);
		rig.set(2, 5, 1, leaves);
		rig.set(2, 5, 3, leaves);
		rig.set(2, 6, 2, leaves);
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> rig.install(FarmingContent.treeFellerModule.get(), 1))
				.thenWaitUntil(() -> {
					for (int y = 2; y <= 5; y++) {
						rig.expect(2, y, 2, Blocks.AIR);
					}
				})
				.thenExecute(() -> {
					expect(helper, player, Milestone.TIMBER.id(), false);
					// The world is saved and loaded in between.
					var level = helper.getLevel();
					BlockPos cable = helper.absolutePos(new BlockPos(1, 2, 2));
					var state = level.getBlockState(cable);
					var saved = level.getBlockEntity(cable).saveWithFullMetadata(level.registryAccess());
					level.removeBlockEntity(cable);
					level.setBlockEntity(BlockEntity.loadStatic(cable, state, saved, level.registryAccess()));
					for (int[] at : new int[][] { { 1, 5, 2 }, { 3, 5, 2 }, { 2, 5, 1 }, { 2, 5, 3 }, { 2, 6, 2 } }) {
						rig.set(at[0], at[1], at[2], Blocks.AIR);
					}
				})
				.thenWaitUntil(() -> expect(helper, player, Milestone.TIMBER.id(), true))
				.thenExecute(() -> player.level().getServer().getPlayerList().remove(player))
				.thenSucceed();
	}

	static void expect(GameTestHelper helper, ServerPlayer player, Identifier id, boolean done) {
		var advancement = helper.getLevel().getServer().getAdvancements().get(id);
		helper.assertTrue(advancement != null
				&& player.getAdvancements().getOrStartProgress(advancement).isDone() == done,
				Component.literal(id + " should be " + (done ? "done" : "open")));
	}

	private static Identifier id(String name) {
		return Identifier.fromNamespaceAndPath(AppliedSynapse.MOD_ID, "main/" + name);
	}

	private MilestoneTests() {
	}
}
