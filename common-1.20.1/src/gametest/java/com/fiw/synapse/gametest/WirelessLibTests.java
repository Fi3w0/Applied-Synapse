package com.fiw.synapse.gametest;

import static com.fiw.synapse.gametest.AutomationNetwork.check;

import java.util.Map;
import java.util.function.Consumer;

import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.terminal.RingTerminal;
import com.fiw.synapse.ring.terminal.RingTerminalLocator;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import appeng.helpers.WirelessTerminalMenuHost;
import appeng.hotkeys.HotkeyActions;
import appeng.api.config.Actionable;
import appeng.api.features.GridLinkables;
import appeng.api.features.HotkeyAction;
import appeng.core.definitions.AEItems;
import appeng.items.tools.powered.WirelessTerminalItem;

/**
 * Tests next to AE2's wireless terminals add-on, called by name: it is not compiled against.
 */
final class WirelessLibTests {
	/** Its restock refills the hand from the network without a screen: not for a stranger. */
	static void restockFollowsTheTrustList(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		ServerPlayer owner = SecurityNetwork.player(helper, "OwnerRestock");
		ServerPlayer stranger = SecurityNetwork.player(helper, "StrangerRestock");
		SecurityNetwork.station(helper, RingRig.DRIVE.east(), owner);
		helper.startSequence()
				.thenIdle(RingRig.BOOT_TICKS)
				.thenExecute(() -> {
					rig.insert(Items.STONE, 100);
					int got = restock(helper, stranger);
					check(helper, got == 1 && rig.stored(Items.STONE) == 100, "a stranger's hand holds " + got);
					got = restock(helper, owner);
					check(helper, got == 32 && rig.stored(Items.STONE) == 69, "the owner's hand holds " + got);
				})
				.thenSucceed();
	}

	/** Asks for a refill of a stack with one stone left, and says how many the hand has then. */
	private static int restock(GameTestHelper helper, ServerPlayer player) {
		BlockPos access = helper.absolutePos(RingRig.ACCESS_POINT);
		player.setPos(access.getX(), access.getY() + 1, access.getZ());
		ItemStack terminal = AEItems.WIRELESS_CRAFTING_TERMINAL.stack();
		var item = (WirelessTerminalItem) terminal.getItem();
		GridLinkables.get(item).link(terminal, GlobalPos.of(helper.getLevel().dimension(), access));
		item.injectAEPower(terminal, Double.MAX_VALUE, Actionable.MODULATE);
		terminal.getOrCreateTag().putBoolean("restock", true);
		player.getInventory().setItem(9, terminal);
		ItemStack hand = new ItemStack(Items.STONE);
		player.getInventory().setItem(0, hand);
		try {
			Class.forName("de.mari_023.ae2wtlib.AE2wtlibEvents")
					.getMethod("restock", ServerPlayer.class, ItemStack.class, int.class, Consumer.class)
					.invoke(null, player, hand.copy(), hand.getCount(),
							(Consumer<ItemStack>) now -> player.getInventory().setItem(0, now));
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException("The add-on changed", e);
		}
		return player.getInventory().getItem(0).getCount();
	}

	/** A Universal Terminal in the ring: the key of each terminal in it opens that one, across dimensions. */
	static void universalTerminalInRing(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.startSequence().thenIdle(RingRig.BOOT_TICKS).thenExecute(() -> {
			try {
				ItemStack universal = new ItemStack((Item) Class.forName("de.mari_023.ae2wtlib.AE2wtlib")
						.getField("UNIVERSAL_TERMINAL").get(null));
				var kinds = (Map<?, ?>) Class.forName("de.mari_023.ae2wtlib.wut.WUTHandler")
						.getField("wirelessTerminals").get(null);
				Class<?> kindClass = Class.forName("de.mari_023.ae2wtlib.wut.WTDefinition");
				for (Object kind : kinds.keySet()) {
					universal.getOrCreateTag().putBoolean((String) kind, true);
				}
				ItemStack ring = rig.ring(RingContent.signalCard.get());
				RingTerminal.put(ring, RingTerminalTests.charged(universal));
				ServerPlayer player = TestConnections.join(helper, "UniversalRing", sent -> {
				});
				player.setServerLevel(helper.getLevel().getServer().getLevel(Level.NETHER));
				RingContent.slot.set(player, ring);
				check(helper, kinds.size() >= 3, "only " + kinds.size() + " terminals");
				for (var kind : kinds.entrySet()) {
					String name = (String) kind.getKey();
					String key = name.equals("crafting") ? HotkeyAction.WIRELESS_TERMINAL
							: "wireless_" + name + "_terminal";
					boolean ran = HotkeyActions.REGISTRY.get(key).stream().anyMatch(action -> action.run(player));
					Object wanted = kindClass.getMethod("menuType").invoke(kind.getValue());
					check(helper, ran && player.containerMenu.getType() == wanted, key + " opened " + player.containerMenu);
					var host = RingTerminalLocator.INSTANCE.locate(player, WirelessTerminalMenuHost.class);
					check(helper, host.rangeCheck(), key + " is not connected");
					host.returnToMainMenu(player, null);
					check(helper, player.containerMenu.getType() == wanted, key + " does not open again");
				}
				helper.getLevel().getServer().getPlayerList().remove(player);
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException("The add-on changed", e);
			}
		}).thenSucceed();
	}

	private WirelessLibTests() {
	}
}
