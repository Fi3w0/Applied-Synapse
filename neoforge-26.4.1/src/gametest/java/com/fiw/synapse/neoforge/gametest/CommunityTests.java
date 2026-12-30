package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.player;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.stored;

import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.community.CommunityTerminalMenu;
import com.fiw.synapse.community.CommunityTerminalPart;
import com.fiw.synapse.core.security.DailyLimits;
import com.fiw.synapse.core.security.LogEntry;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import appeng.api.parts.IPartItem;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.helpers.InventoryAction;

/** The Community Terminal: only public items come out, within the daily limits, and every move is logged. */
final class CommunityTests {
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);
	private static final AEItemKey GOLD = AEItemKey.of(Items.GOLD_INGOT);
	private static final AEItemKey DIAMOND = AEItemKey.of(Items.DIAMOND);

	private CommunityTests() {
	}

	/** Visitors see and take public items only; anything may be put in. */
	static void onlyPublicItems(GameTestHelper helper) {
		ServerPlayer owner = player(helper, "Owner");
		ServerPlayer visitor = player(helper, "Visitor");
		CommunityTerminalPart terminal = build(helper, owner);
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					fill(helper, terminal);
					check(helper, terminal.mayManage(owner) && !terminal.mayManage(visitor), "wrong managers");
					var menu = new TestMenu(visitor, terminal);
					check(helper, menu.isKeyVisible(IRON) && !menu.isKeyVisible(DIAMOND), "the wrong items show");
					KeyCounter listed = new KeyCounter();
					terminal.getInventory().getAvailableStacks(listed);
					check(helper, listed.get(DIAMOND) == 0 && listed.get(IRON) == 100, "listed " + listed);
					menu.click(visitor, DIAMOND, InventoryAction.SHIFT_CLICK);
					check(helper, count(visitor, Items.DIAMOND) == 0, "a private item came out");
					check(helper, stored(helper, terminal, DIAMOND) == 100, "a private item left the network");
					menu.click(visitor, IRON, InventoryAction.SHIFT_CLICK);
					check(helper, count(visitor, Items.IRON_INGOT) == 64, "took " + count(visitor, Items.IRON_INGOT));
					menu.setCarried(new ItemStack(Items.DIAMOND, 5));
					menu.click(visitor, null, InventoryAction.PICKUP_OR_SET_DOWN);
					check(helper, stored(helper, terminal, DIAMOND) == 105, "the deposit was refused");
					var lines = terminal.logLines();
					check(helper, lines.size() == 2 && lines.get(0).action() == LogEntry.Action.INSERT
							&& lines.get(1).action() == LogEntry.Action.TAKE && lines.get(1).amount() == 64,
							"log " + lines);
				})
				.thenSucceed();
	}

	/** A per item and a total limit hold for visitors; the manager takes freely. */
	static void dailyLimits(GameTestHelper helper) {
		ServerPlayer owner = player(helper, "Owner");
		ServerPlayer visitor = player(helper, "Visitor");
		CommunityTerminalPart terminal = build(helper, owner);
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					fill(helper, terminal);
					terminal.setLimits(new DailyLimits.Limits(10, 15));
					var menu = new TestMenu(visitor, terminal);
					menu.click(visitor, IRON, InventoryAction.SHIFT_CLICK);
					menu.click(visitor, IRON, InventoryAction.SHIFT_CLICK);
					check(helper, count(visitor, Items.IRON_INGOT) == 10, "iron " + count(visitor, Items.IRON_INGOT));
					menu.click(visitor, GOLD, InventoryAction.SHIFT_CLICK);
					check(helper, count(visitor, Items.GOLD_INGOT) == 5, "gold " + count(visitor, Items.GOLD_INGOT));
					check(helper, terminal.takenToday(visitor) == 15, "counted " + terminal.takenToday(visitor));
					check(helper, stored(helper, terminal, IRON) == 90 && stored(helper, terminal, GOLD) == 95,
							"the network lost or kept the wrong amount");
					var managerMenu = new TestMenu(owner, terminal);
					managerMenu.click(owner, IRON, InventoryAction.SHIFT_CLICK);
					check(helper, count(owner, Items.IRON_INGOT) == 64, "manager got " + count(owner, Items.IRON_INGOT));
					check(helper, stored(helper, terminal, IRON) == 26, "iron left " + stored(helper, terminal, IRON));
				})
				.thenSucceed();
	}

	@SuppressWarnings("unchecked")
	private static CommunityTerminalPart build(GameTestHelper helper, ServerPlayer owner) {
		return SecurityNetwork.build(helper, (IPartItem<CommunityTerminalPart>) CommunityContent.item.get(), owner);
	}

	private static void fill(GameTestHelper helper, CommunityTerminalPart terminal) {
		SecurityNetwork.insert(helper, terminal, IRON, 100);
		SecurityNetwork.insert(helper, terminal, GOLD, 100);
		SecurityNetwork.insert(helper, terminal, DIAMOND, 100);
		terminal.publicConfig().setStack(0, new GenericStack(IRON, 1));
		terminal.publicConfig().setStack(1, new GenericStack(GOLD, 1));
	}

	private static int count(ServerPlayer player, Item item) {
		return player.getInventory().countItem(item);
	}

	/** Gives the test access to the terminal click AE2 runs for a client's click. */
	static final class TestMenu extends CommunityTerminalMenu {
		TestMenu(ServerPlayer player, CommunityTerminalPart terminal) {
			super(CommunityContent.menu.get(), 1, player.getInventory(), terminal);
			player.setPos(Vec3.atCenterOf(terminal.getBlockEntity().getBlockPos()).add(0, 1, 0));
			broadcastChanges();
		}

		void click(ServerPlayer player, AEItemKey key, InventoryAction action) {
			handleNetworkInteraction(player, key, action);
		}
	}
}
