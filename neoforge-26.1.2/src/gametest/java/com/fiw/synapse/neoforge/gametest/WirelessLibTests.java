package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;

import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.terminal.RingTerminal;
import com.fiw.synapse.ring.terminal.RingTerminalLocator;

import java.util.Collection;
import java.util.function.Consumer;

import net.minecraft.util.Unit;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import net.neoforged.fml.ModList;

import appeng.helpers.WirelessTerminalMenuHost;
import appeng.hotkeys.HotkeyActions;
import appeng.api.config.Actionable;
import appeng.api.features.GridLinkables;
import appeng.core.definitions.AEItems;
import appeng.items.tools.powered.WirelessTerminalItem;

/**
 * Tests next to AE2's wireless terminals add-on, called by name: it needs a newer AE2 than the one
 * these tests are compiled against.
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
					check(helper, got == 64 && rig.stored(Items.STONE) == 37, "the owner's hand holds " + got);
				})
				.thenSucceed();
	}

	/** Asks for a refill of a stack with one stone left, and says how many the hand has then. */
	@SuppressWarnings("unchecked")
	private static int restock(GameTestHelper helper, ServerPlayer player) {
		BlockPos access = helper.absolutePos(RingRig.ACCESS_POINT);
		player.setPos(access.getX(), access.getY() + 1, access.getZ());
		ItemStack terminal = AEItems.WIRELESS_CRAFTING_TERMINAL.stack();
		var item = (WirelessTerminalItem) terminal.getItem();
		GridLinkables.get(item).link(terminal, GlobalPos.of(helper.getLevel().dimension(), access));
		item.injectAEPower(terminal, Double.MAX_VALUE, Actionable.MODULATE);
		terminal.set((DataComponentType<Boolean>) BuiltInRegistries.DATA_COMPONENT_TYPE
				.getValue(Identifier.parse("ae2wtlib:restock")), true);
		player.getInventory().setItem(9, terminal);
		ItemStack hand = new ItemStack(Items.STONE);
		player.getInventory().setItem(0, hand);
		try {
			Class.forName("de.mari_023.ae2wtlib.AE2wtlibEvents")
					.getMethod("restock", ServerPlayer.class, ItemStack.class, ItemStack.class, Consumer.class)
					.invoke(null, player, hand.copy(), hand,
							(Consumer<ItemStack>) now -> player.getInventory().setItem(0, now));
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException("The add-on changed", e);
		}
		return player.getInventory().getItem(0).getCount();
	}

	/** A Universal Terminal in the ring: the key of each terminal in it opens that one, across dimensions. */
	@SuppressWarnings({"unchecked", "rawtypes"})
	static void universalTerminalInRing(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.startSequence().thenIdle(RingRig.BOOT_TICKS).thenExecute(() -> {
			try {
				ItemStack universal = new ItemStack((Item) Class.forName("de.mari_023.ae2wtlib.api.AE2wtlibAPI")
						.getMethod("getWUT").invoke(null));
				Class<?> kindClass = Class.forName("de.mari_023.ae2wtlib.api.registration.WTDefinition");
				var kinds = (Collection<?>) kindClass.getMethod("wirelessTerminals").invoke(null);
				for (Object kind : kinds) {
					universal.set((DataComponentType) kindClass.getMethod("componentType").invoke(kind), Unit.INSTANCE);
				}
				ItemStack ring = rig.ring(RingContent.signalCard.get());
				RingTerminal.put(ring, RingTerminalTests.charged(universal));
				ServerPlayer player = TestConnections.join(helper, "UniversalRing", sent -> {
				});
				player.setServerLevel(helper.getLevel().getServer().getLevel(Level.NETHER));
				RingContent.slot.set(player, ring);
				check(helper, kinds.size() >= 3, "only " + kinds.size() + " terminals");
				for (Object kind : kinds) {
					String key = (String) kindClass.getMethod("hotkeyName").invoke(kind);
					boolean ran = HotkeyActions.REGISTRY.get(key).stream().anyMatch(action -> action.run(player));
					Object wanted = kindClass.getMethod("menuType").invoke(kind);
					// ExtendedAE opens a menu of its own in place of the Pattern Access Terminal.
					boolean right = player.containerMenu.getType() == wanted || ModList.get().isLoaded("extendedae")
							&& player.containerMenu.getClass().getName().endsWith("extendedae.xmod.wt.ContainerWirelessExPAT");
					check(helper, ran && right, key + " opened " + player.containerMenu);
					var host = RingTerminalLocator.INSTANCE.locate(player, WirelessTerminalMenuHost.class);
					check(helper, host.getLinkStatus().connected(), key + " is not connected");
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
