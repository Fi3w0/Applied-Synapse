package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;
import static com.fiw.synapse.neoforge.gametest.RingRig.card;

import com.fiw.synapse.core.ring.RingSettings;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingLink;
import com.fiw.synapse.ring.RingMenu;
import com.fiw.synapse.ring.RingService;
import com.fiw.synapse.ring.RingStatus;
import com.fiw.synapse.ring.Rings;
import com.fiw.synapse.ring.terminal.RingTerminal;
import com.fiw.synapse.ring.terminal.RingTerminalLocator;

import appeng.api.config.Actionable;
import appeng.api.features.HotkeyAction;
import appeng.api.ids.AEComponents;
import appeng.api.inventories.ISegmentedInventory;
import appeng.api.storage.ITerminalHost;
import appeng.core.definitions.AEItems;
import appeng.helpers.WirelessTerminalMenuHost;
import appeng.hotkeys.HotkeyActions;
import appeng.items.tools.powered.WirelessTerminalItem;
import appeng.menu.me.items.CraftingTermMenu;
import appeng.parts.reporting.CraftingTerminalPart;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/** The wireless terminal inside the ring, and the Signal Card. */
final class RingTerminalTests {
	private RingTerminalTests() {
	}

	/** The ring screen takes a terminal and a Signal Card, each into its slot only, and gives them back. */
	static void slots(GameTestHelper helper) {
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		RingMenu menu = new RingMenu(1, player.getInventory());
		menu.setCarried(charged(AEItems.WIRELESS_TERMINAL.stack()));
		menu.clicked(RingMenu.TERMINAL_SLOT, 0, ContainerInput.PICKUP, player);
		check(helper, !menu.getCarried().isEmpty(), "a terminal went in with no ring worn");
		RingContent.slot.set(player, new ItemStack(RingContent.ring.get()));
		menu.clicked(1, 0, ContainerInput.PICKUP, player);
		check(helper, !menu.getCarried().isEmpty(), "a terminal went into a card slot");
		menu.clicked(RingMenu.TERMINAL_SLOT, 0, ContainerInput.PICKUP, player);
		check(helper, menu.getCarried().isEmpty(), "the terminal stayed on the cursor");
		check(helper, AEItems.WIRELESS_TERMINAL.is(RingTerminal.in(RingRig.worn(player))), "the ring has no terminal");
		menu.setCarried(new ItemStack(Items.DIAMOND));
		menu.clicked(RingMenu.TERMINAL_SLOT, 0, ContainerInput.PICKUP, player);
		check(helper, menu.getCarried().is(Items.DIAMOND), "the slot swapped a diamond in");
		menu.setCarried(ItemStack.EMPTY);

		int first = RingMenu.OWN_SLOTS;
		menu.getSlot(first).set(new ItemStack(RingContent.signalCard.get(), 2));
		menu.clicked(first, 0, ContainerInput.QUICK_MOVE, player);
		check(helper, MeRingItem.signal(RingRig.worn(player)), "the Signal Card did not go in");
		check(helper, menu.getSlot(1 + MeRingItem.SIGNAL_SLOT).getItem().getCount() == 1
				&& menu.getSlot(first).getItem().getCount() == 1, "not one Signal Card in its slot");

		menu.clicked(RingMenu.TERMINAL_SLOT, 0, ContainerInput.QUICK_MOVE, player);
		check(helper, RingTerminal.in(RingRig.worn(player)).isEmpty(), "the terminal did not come out");
		int terminals = player.getInventory().countItem(AEItems.WIRELESS_TERMINAL.asItem());
		check(helper, terminals == 1, terminals + " terminals came out");
		helper.succeed();
	}

	/** Far away and in another dimension the ring is online with the card, for a price, and offline without. */
	static void signalCard(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.startSequence().thenIdle(RingRig.BOOT_TICKS).thenExecute(() -> {
			ItemStack plain = rig.ring();
			ItemStack signal = rig.ring(RingContent.signalCard.get());
			Player player = rig.wearer(signal.copy());
			check(helper, RingLink.check(player, signal).online() && !RingLink.check(player, signal).bySignal(),
					"the card is used beside the access point");
			RingService.update(player);
			check(helper, spent(signal, player) == 0, "it costs energy beside the access point");
			player.setPos(player.getX() + 5000, player.getY(), player.getZ());
			check(helper, RingLink.check(player, plain).status() == RingStatus.OUT_OF_RANGE, "online without a card");
			check(helper, RingLink.check(player, signal).bySignal(), "the card does nothing far away");
			RingService.update(player);
			double cost = spent(signal, player);
			check(helper, cost == RingSettings.DEFAULT.signalCost(), "an update far away cost " + cost);

			ServerPlayer nether = inNether(helper, signal);
			check(helper, RingLink.check(nether, signal).online(), "the card does nothing in another dimension");
			check(helper, !RingLink.check(nether, plain).online(), "online in another dimension without a card");
		}).thenSucceed();
	}

	private static double spent(ItemStack before, Player player) {
		return RingRig.energy(before) - RingRig.energy(RingRig.worn(player));
	}

	private static ServerPlayer inNether(GameTestHelper helper, ItemStack ring) {
		ServerPlayer player = SecurityNetwork.player(helper, "RingInNether");
		player.setServerLevel(helper.getLevel().getServer().getLevel(Level.NETHER));
		RingContent.slot.set(player, ring.copy());
		return player;
	}

	/** The terminal has the ring's link and reach, and its own screen changes what is on the ring. */
	static void terminalWorks(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.startSequence().thenIdle(RingRig.BOOT_TICKS).thenExecute(() -> {
			rig.insert(Items.STONE, 100);
			ItemStack ring = rig.ring(RingContent.signalCard.get());
			RingTerminal.put(ring, charged(AEItems.WIRELESS_CRAFTING_TERMINAL.stack()));
			ServerPlayer player = inNether(helper, ring);
			var host = RingTerminalLocator.INSTANCE.locate(player, WirelessTerminalMenuHost.class);
			check(helper, host != null, "AE2 finds no terminal in the ring");
			check(helper, host.getLinkStatus().connected(), "not connected: " + host.getLinkStatus().statusDescription());
			CraftingTermMenu menu = new CraftingTermMenu(1, player.getInventory(), (ITerminalHost) host);
			menu.broadcastChanges();
			check(helper, menu.stillValid(player), "the screen closes itself");

			((ISegmentedInventory) host).getSubInventory(CraftingTerminalPart.INV_CRAFTING).setItemDirect(4, new ItemStack(Items.STONE, 7));
			host.tick();
			RingTerminal.settle(player);
			ItemStack saved = RingTerminal.in(RingRig.worn(player));
			var grid = saved.get(AEComponents.CRAFTING_INV);
			check(helper, grid != null && grid.nonEmptyItemCopyStream().mapToInt(ItemStack::getCount).sum() == 7,
					"the crafting grid is not on the ring");
			check(helper, power(saved) < power(charged(AEItems.WIRELESS_CRAFTING_TERMINAL.stack())), "it runs for free");

			// Off the finger: nothing is left behind to use or to write to.
			ItemStack taken = RingRig.worn(player).copy();
			RingContent.slot.set(player, ItemStack.EMPTY);
			check(helper, !host.isValid() && RingTerminalLocator.INSTANCE.locateItem(player).isEmpty(), "it stays usable");
			RingTerminal.settle(player);
			check(helper, RingRig.worn(player).isEmpty(), "a ring came back");
			check(helper, ItemStack.matches(RingTerminal.in(taken), saved), "the taken ring lost its terminal");
		}).thenSucceed();
	}

	/** A ring in a Curios slot keeps what its terminal changes, like one in our own slot. */
	static void inCurios(GameTestHelper helper) {
		if (!ModList.get().isLoaded("curios")) {
			helper.succeed();
			return;
		}
		RingRig rig = RingRig.build(helper);
		helper.startSequence().thenIdle(RingRig.BOOT_TICKS).thenExecute(() -> {
			Player player = rig.wearer(ItemStack.EMPTY);
			ItemStack ring = rig.ring();
			RingTerminal.put(ring, charged(AEItems.WIRELESS_CRAFTING_TERMINAL.stack()));
			try {
				check(helper, CuriosAccess.insert(player, ring) == 1, "Curios did not take the ring");
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException("Curios API changed", e);
			}
			var host = RingTerminalLocator.INSTANCE.locate(player, WirelessTerminalMenuHost.class);
			check(helper, host.getLinkStatus().connected(), "not connected");
			((ISegmentedInventory) host).getSubInventory(CraftingTerminalPart.INV_CRAFTING)
					.setItemDirect(0, new ItemStack(Items.STONE, 5));
			var grid = RingTerminal.in(Rings.worn(player).stack()).get(AEComponents.CRAFTING_INV);
			check(helper, grid != null && grid.nonEmptyItemCopyStream().mapToInt(ItemStack::getCount).sum() == 5,
					"the crafting grid is not on the ring");
		}).thenSucceed();
	}

	/** Without a Signal Card the terminal in the ring reaches no further than any other. */
	static void terminalOutOfRange(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.startSequence().thenIdle(RingRig.BOOT_TICKS).thenExecute(() -> {
			ItemStack ring = rig.ring();
			RingTerminal.put(ring, charged(AEItems.WIRELESS_TERMINAL.stack()));
			Player player = rig.wearer(ring);
			check(helper, connected(player), "not connected beside the access point");
			player.setPos(player.getX() + 1000, player.getY(), player.getZ());
			check(helper, !connected(player), "connected far away without a card");
			ItemStack empty = rig.ring(RingContent.signalCard.get());
			((MeRingItem) empty.getItem()).extractAEPower(empty, Double.MAX_VALUE, Actionable.MODULATE);
			RingTerminal.put(empty, charged(AEItems.WIRELESS_TERMINAL.stack()));
			RingContent.slot.set(player, empty);
			check(helper, !connected(player), "an empty ring still carries the signal");
		}).thenSucceed();
	}

	private static boolean connected(Player player) {
		return RingTerminalLocator.INSTANCE.locate(player, WirelessTerminalMenuHost.class).getLinkStatus().connected();
	}

	/** AE2's key takes the terminal in the ring before AE2 looks into the inventory, and no other item. */
	static void key(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.startSequence().thenIdle(RingRig.BOOT_TICKS).thenExecute(() -> {
			ServerPlayer player = TestConnections.join(helper, "RingKey", sent -> {
			});
			player.setPos(rig.wearer(rig.ring()).position());
			check(helper, !press(player), "the key does something with nothing there");
			ItemStack ring = rig.ring();
			RingTerminal.put(ring, charged(AEItems.WIRELESS_CRAFTING_TERMINAL.stack()));
			RingContent.slot.set(player, ring);
			check(helper, press(player), "the key does nothing");
			check(helper, player.containerMenu instanceof CraftingTermMenu menu
					&& menu.getLocator() instanceof RingTerminalLocator, "it opened " + player.containerMenu);
			helper.getLevel().getServer().getPlayerList().remove(player);
		}).thenSucceed();
	}

	private static boolean press(Player player) {
		return HotkeyActions.REGISTRY.get(HotkeyAction.WIRELESS_TERMINAL).stream().anyMatch(action -> action.run(player));
	}

	/** The Recharge Card fills the ring and the terminal; without it neither charges. */
	static void rechargesBoth(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.startSequence().thenIdle(RingRig.BOOT_TICKS).thenExecute(() -> {
			ItemStack ring = rig.ring(card(RingCard.RECHARGE));
			((MeRingItem) ring.getItem()).extractAEPower(ring, 5_000, Actionable.MODULATE);
			RingTerminal.put(ring, AEItems.WIRELESS_TERMINAL.stack());
			Player player = rig.wearer(ring);
			RingService.update(player);
			RingTerminal.settle(player);
			double most = RingSettings.DEFAULT.rechargePerTick() * RingSettings.UPDATE_TICKS;
			check(helper, power(RingTerminal.in(RingRig.worn(player))) == most, "the terminal did not charge");
			check(helper, RingRig.energy(RingRig.worn(player)) > RingRig.energy(ring), "the ring did not charge");
			ItemStack without = rig.ring();
			RingTerminal.put(without, AEItems.WIRELESS_TERMINAL.stack());
			RingContent.slot.set(player, without);
			RingService.update(player);
			RingTerminal.settle(player);
			check(helper, power(RingTerminal.in(RingRig.worn(player))) == 0, "it charges without the card");
		}).thenSucceed();
	}

	static ItemStack charged(ItemStack terminal) {
		((WirelessTerminalItem) terminal.getItem()).injectAEPower(terminal, Double.MAX_VALUE, Actionable.MODULATE);
		return terminal;
	}

	static double power(ItemStack terminal) {
		return ((WirelessTerminalItem) terminal.getItem()).getAECurrentPower(terminal);
	}
}
