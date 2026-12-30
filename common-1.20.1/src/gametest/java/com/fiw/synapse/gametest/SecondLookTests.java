package com.fiw.synapse.gametest;

import static com.fiw.synapse.gametest.StockKeeperTests.check;

import java.util.List;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleFilter;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.filter.KeyRuleFilter;
import com.fiw.synapse.grid.WrenchDismantle;
import com.fiw.synapse.pylon.PylonContent;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.fiw.synapse.stock.StockKeeperMenu;
import com.fiw.synapse.stock.StockRules;
import com.fiw.synapse.stock.StoredContents;
import com.fiw.synapse.tooltip.TooltipFormat;
import com.fiw.synapse.wrench.WrenchContent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.helpers.InventoryAction;

/** What a second look at the port found: details of this Minecraft that differ from the versions after it. */
final class SecondLookTests {
	/** A new tool carries "Damage: 0" here. That is no data of its own, damage above it is. */
	static void newToolHasNoData(GameTestHelper helper) {
		ItemStack used = new ItemStack(Items.IRON_PICKAXE);
		used.setDamageValue(3);
		for (String component : new String[] { "", "minecraft:damage" }) {
			var rule = new KeyRuleFilter(new RuleFilter(List.of(Rule.of(RuleKind.COMPONENT, component, true)), false));
			check(helper, !rule.allows(AEItemKey.of(new ItemStack(Items.IRON_PICKAXE))),
					"a new pickaxe matches '" + component + "'");
			check(helper, rule.allows(AEItemKey.of(used)), "a used pickaxe does not match '" + component + "'");
		}
		helper.succeed();
	}

	/** Something of a mod that is gone is left out. It does not become the item that has its name. */
	static void lostChannelIsNoItem(GameTestHelper helper) {
		CompoundTag key = new CompoundTag();
		key.putString("#c", "gone_mod:gas");
		key.putString("id", "minecraft:diamond");
		CompoundTag old = new CompoundTag();
		old.putString("id", "minecraft:emerald");
		ListTag list = new ListTag();
		for (CompoundTag what : new CompoundTag[] { key, old }) {
			CompoundTag entry = new CompoundTag();
			entry.put("key", what);
			entry.putLong("amount", 64000);
			list.add(entry);
		}
		var read = StoredContents.CODEC.parse(NbtOps.INSTANCE, list).result().orElseThrow().entries();
		check(helper, read.equals(List.of(new StoredContents.Entry(AEItemKey.of(Items.EMERALD), 64000))), "read " + read);
		helper.succeed();
	}

	/** Half a bucket is 500 mB, however fine the loader counts fluids. */
	static void fluidAmounts(GameTestHelper helper) {
		String half = TooltipFormat.amount(AEFluidKey.of(Fluids.WATER), AEFluidKey.AMOUNT_BUCKET / 2);
		check(helper, half.equals("500 mB"), "half a bucket is " + half);
		helper.succeed();
	}

	/** A wrench that an admin switched off does nothing, and what refuses clicks on a block is asked before it. */
	static void disabledWrench(GameTestHelper helper) {
		BlockPos pos = new BlockPos(1, 1, 1);
		helper.setBlock(pos, PylonContent.block.get());
		BlockPos at = helper.absolutePos(pos);
		Player player = TestCompat.player(helper, GameType.SURVIVAL);
		player.setPos(at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5);
		player.setShiftKeyDown(true);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(WrenchContent.wrench.get()));
		var hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false);
		try {
			FeatureToggleManager.setEnabled("synapse_wrench", false);
			check(helper, Loader.refusesClick(player, hit), "the wrench is not refused");
			check(helper, helper.getBlockState(pos).is(PylonContent.block.get()), "the wrench took the block down");
		} finally {
			FeatureToggleManager.setEnabled("synapse_wrench", true);
		}
		WrenchDismantle.use(player, helper.getLevel(), InteractionHand.MAIN_HAND, at);
		check(helper, helper.getBlockState(pos).isAir(), "the wrench does nothing when it is allowed");
		helper.succeed();
	}

	/** A new body after a death has not shown its ring yet, so the ring's look and cooldown are sent again. */
	static void respawnShowsTheRingAgain(GameTestHelper helper) {
		ServerPlayer player = TestConnections.join(helper, "Reborn", packet -> {
		});
		var players = player.getServer().getPlayerList();
		RingContent.look.setWorn(player, true);
		ServerPlayer after = players.respawn(player, false);
		boolean worn = RingContent.look.isWorn(after);
		players.remove(after);
		check(helper, !worn, "the new body counts as one that has shown its ring");
		helper.succeed();
	}

	/** Space and a click move a whole group of slots in AE2, but the pictures of the compressed forms are no items. */
	static void picturesStay(GameTestHelper helper) {
		StockKeeperBlockEntity keeper = StockKeeperTests.buildNetwork(helper);
		ServerPlayer player = TestConnections.join(helper, "Mover", packet -> {
		});
		helper.startSequence()
				.thenIdle(StockKeeperTests.BOOT_TICKS)
				.thenExecute(() -> {
					player.setPos(Vec3.atCenterOf(keeper.getBlockPos().above()));
					keeper.setRuleItem(0, AEItemKey.of(Items.IRON_INGOT));
					var menu = (StockKeeperMenu) keeper.createMenu(7, player.getInventory(), player);
					player.containerMenu = menu;
					menu.broadcastChanges();
					StockKeeperTests.check(helper, menu.getSlot(StockRules.SIZE).getItem().is(Items.IRON_BLOCK),
							"no iron block is shown");
					StockKeeperTests.check(helper, menu.stillValid(player), "the screen may not be used");
					menu.doAction(player, InventoryAction.MOVE_REGION, StockRules.SIZE, 0);
					menu.quickMoveStack(player, StockRules.SIZE);
					int blocks = player.getInventory().countItem(Items.IRON_BLOCK);
					player.containerMenu = player.inventoryMenu;
					player.level().getServer().getPlayerList().remove(player);
					StockKeeperTests.check(helper, blocks == 0, blocks + " iron blocks out of a picture");
				})
				.thenSucceed();
	}

	private SecondLookTests() {
	}
}
