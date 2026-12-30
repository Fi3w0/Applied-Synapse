package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.community.CommunityTerminalPart;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.filter.FilterContent;
import com.fiw.synapse.grid.GridLink;
import com.fiw.synapse.neoforge.gametest.PlayersRights.Shown;
import com.fiw.synapse.neoforge.gametest.PlayersSite.Device;
import com.fiw.synapse.p2p.P2PContent;
import com.fiw.synapse.p2p.P2PManagerCardItem;
import com.fiw.synapse.security.GuardRules;
import com.fiw.synapse.stock.StockKeeperBlockEntity;

import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.HashedStack;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

import appeng.api.config.Settings;
import appeng.api.networking.security.IActionHost;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.core.definitions.AEItems;
import appeng.core.network.serverbound.ConfigButtonPacket;
import appeng.core.network.serverbound.InventoryActionPacket;
import appeng.core.network.serverbound.MEInteractionPacket;
import appeng.core.network.serverbound.SwapSlotsPacket;
import appeng.core.network.serverbound.SwitchGuisPacket;
import appeng.helpers.InventoryAction;
import appeng.menu.AEBaseMenu;
import appeng.menu.ISubMenu;
import appeng.menu.implementations.PriorityMenu;
import appeng.menu.me.crafting.CraftAmountMenu;
import appeng.menu.me.crafting.CraftConfirmMenu;

/**
 * Hardening round 52: three players share the screens of one guarded network and send clicks and packets in a
 * random but repeatable order, sensible, late and forged, while devices are replaced under them and access comes
 * and goes. No item appears or is lost, and who has no right to a screen changes nothing through it.
 */
final class HardeningRound52Tests {
	private static final int TICKS = 1500;
	private static final int ACTS = 4;

	private static final List<Act> LATE = List.of(Act.OWN, Act.CLICK, Act.CLICK, Act.SWAP, Act.AE2_ACTION);

	private enum Act {
		OPEN(6), OWN(40), CLICK(40), FILTER(6), AE2_ACTION(10), SWAP(10), NETWORK(15), SETTING(3), SWITCH(3), BACK(3),
		CARD(3), CLOSE(2), REPLACE(2), WALK(1), SPECTATE(1);

		private static final List<Act> BAG = Arrays.stream(values()).flatMap(act -> Collections.nCopies(act.weight, act)
				.stream()).toList();
		/** How often it happens. */
		private final int weight;

		Act(int weight) {
			this.weight = weight;
		}

		boolean changesTheWorld() {
			return this == OPEN || this == REPLACE || this == WALK || this == SPECTATE || this == CLOSE;
		}
	}

	private static final class Run {
		private final GameTestHelper helper;
		private final PlayersSite site;
		private final PlayersRights rights;
		private final Random random;
		private final ForgedPackets packets;
		private final Map<ServerPlayer, Shown> shown = new HashMap<>();
		private final Deque<String> trace = new ArrayDeque<>();
		private final Map<String, Integer> effects = new TreeMap<>();
		private int refusals;
		private Map<String, Long> expected;
		private String failure;
		/** The device replaced in this tick: who had its screen open is still clicking in it. */
		private Device replaced;

		Run(GameTestHelper helper, int seed) {
			this.helper = helper;
			site = new PlayersSite(helper);
			rights = new PlayersRights(site);
			random = new Random(seed);
			packets = new ForgedPackets(site, random);
		}

		private boolean chance(int in) {
			return random.nextInt(in) == 0;
		}

		void join(String name) {
			ServerPlayer player = TestConnections.join(helper, name, payload -> {
			});
			player.setGameMode(GameType.SURVIVAL);
			player.setPos(site.beside());
			var card = new ItemStack(P2PContent.managerCard.get());
			P2PManagerCardItem.setBinding(card, new GridLink(site.level.dimension(),
					helper.absolutePos(Device.TUNNEL.pos)));
			var inventory = player.getInventory();
			inventory.setItem(0, BusNetwork.filterCard(false, Rule.of(RuleKind.ITEM, "minecraft:iron_ingot", true)));
			inventory.setItem(1, card);
			inventory.setItem(10, RegulatorTests.regulator(20));
			inventory.setItem(11, AEItems.SPEED_CARD.stack(6));
			inventory.setItem(12, new ItemStack(Items.IRON_INGOT, 64));
			inventory.setItem(13, new ItemStack(Items.GOLD_INGOT, 40));
			inventory.setItem(14, new ItemStack(Items.IRON_BLOCK, 20));
			inventory.setItem(15, new ItemStack(FilterContent.item.get()));
			site.players.add(player);
		}

		void start() {
			site.guard(site.players.getFirst());
			site.station().addTrusted(site.players.get(1).getUUID(), "Friend52");
			var community = (CommunityTerminalPart) site.at(Device.COMMUNITY);
			community.publicConfig().setStack(0, new GenericStack(AEItemKey.of(Items.IRON_INGOT), 1));
			var keeper = (StockKeeperBlockEntity) site.at(Device.KEEPER);
			keeper.setRuleItem(0, AEItemKey.of(Items.IRON_INGOT));
			keeper.setRuleItem(1, AEItemKey.of(Items.GOLD_INGOT));
			expected = site.count();
		}

		private boolean isLooking(ServerPlayer player) {
			Shown last = shown.get(player);
			return last != null && last.device() == replaced && player.containerMenu == last.menu();
		}

		/** The game goes on with a test after a failed check, until its time is over: the first one counts. */
		private void check(boolean condition, String message) {
			if (!condition && failure == null) {
				failure = message;
			}
			AutomationNetwork.check(helper, failure == null, String.valueOf(failure));
		}

		void tick() {
			check(true, "");
			replaced = null;
			for (int i = 0; i < ACTS; i++) {
				act();
			}
			Map<String, Long> now = site.count();
			check(now.equals(expected), "within the tick " + PlayersSite.differences(expected, now) + " after " + trace);
		}

		private void act() {
			ServerPlayer player = site.players.get(random.nextInt(site.players.size()));
			boolean late = replaced != null && isLooking(player);
			Shown last = shown.get(player);
			Act act = Act.BAG.get(random.nextInt(Act.BAG.size()));
			if (late) {
				act = LATE.get(random.nextInt(LATE.size()));
			} else if (chance(3) && (rights.isAway(player) || player.isSpectator())) {
				act = rights.isAway(player) ? Act.WALK : Act.SPECTATE;
			} else if (chance(3) && player.containerMenu == player.inventoryMenu) {
				act = Act.OPEN;
			}
			boolean entitled = rights.entitled(player, last);
			Map<String, CompoundTag> before = site.saved();
			String what;
			try {
				what = run(act, player, last);
			} catch (RuntimeException e) {
				throw new IllegalStateException(act + " by " + name(player) + " in " + last + " after " + trace, e);
			}
			trace.add(name(player) + (entitled ? " " : " (no access) ") + act + " " + what);
			if (trace.size() > 12) {
				trace.remove();
			}
			site.holdDrops();
			note(player, last);
			Map<String, Long> now = site.count();
			check(now.equals(expected), PlayersSite.differences(expected, now) + " after " + trace);
			if (act.changesTheWorld()) {
				return;
			}
			Map<String, CompoundTag> after = site.saved();
			if (entitled) {
				if (!after.equals(before)) {
					effects.merge(act + " in " + last.menu().getClass().getSimpleName(), 1, Integer::sum);
				}
				return;
			}
			refusals++;
			if (act == Act.SETTING || last != null && last.menu() instanceof PriorityMenu) {
				// AE2 takes these without a look at the menu, until the server closes it at the end of the tick.
				return;
			}
			for (String pos : after.keySet()) {
				check(after.get(pos).equals(before.get(pos)), "without access: " + before.get(pos) + "\nbecame "
						+ after.get(pos) + "\nin " + last + " after " + trace);
			}
		}

		/** Remembers a screen that has just opened. */
		private void note(ServerPlayer player, Shown last) {
			AbstractContainerMenu menu = player.containerMenu;
			if (menu == player.inventoryMenu || last != null && last.menu() == menu) {
				return;
			}
			Device device = null;
			Object owner = menu instanceof AEBaseMenu ae ? ae.getTarget() : site.station();
			for (Device each : Device.values()) {
				if (site.at(each) == owner) {
					device = each;
				}
			}
			shown.put(player, new Shown(menu, device, owner));
		}

		private String run(Act act, ServerPlayer player, Shown last) {
			AbstractContainerMenu menu = last == null ? player.containerMenu : last.menu();
			int slots = menu.slots.size();
			int slot = chance(20) ? packets.number() : random.nextInt(Math.max(1, slots));
			for (int tries = 0; tries < 3 && slot >= 0 && slot < slots && !menu.getSlot(slot).hasItem(); tries++) {
				slot = random.nextInt(slots);
			}
			boolean aim = act == Act.CLICK && chance(3) || act == Act.SWAP && chance(2);
			if (aim) {
				slot = cardSlot(menu, slot);
			}
			switch (act) {
				case OPEN -> {
					Device device = Device.values()[random.nextInt(Device.values().length - 1)];
					int empty = 0;
					while (!player.getInventory().getItem(empty).isEmpty()) {
						if (++empty == Inventory.getSelectionSize()) {
							return "nothing, with full hands";
						}
					}
					player.getInventory().setSelectedSlot(empty);
					player.gameMode.useItemOn(player, site.level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
							site.hit(device));
					return device.name();
				}
				case CARD -> {
					player.getInventory().setSelectedSlot(random.nextInt(2));
					player.gameMode.useItem(player, site.level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
					return "";
				}
				case OWN -> {
					return packets.send(player, menu);
				}
				case CLICK -> {
					if (menu == player.inventoryMenu) {
						return "nothing";
					}
					var input = ContainerInput.values()[random.nextInt(ContainerInput.values().length)];
					if (aim) {
						input = ContainerInput.QUICK_MOVE;
					}
					if (slots == 0 || slot < 0) {
						// Minecraft fails on -1 in every menu; outside the screen is this number.
						slot = AbstractContainerMenu.SLOT_CLICKED_OUTSIDE;
						input = ContainerInput.PICKUP;
					}
					int button = input == ContainerInput.SWAP ? chance(4) ? 40 : random.nextInt(9) : random.nextInt(2);
					player.connection.handleContainerClick(new ServerboundContainerClickPacket(menu.containerId,
							menu.getStateId(), (short) Math.min(slot, 999), (byte) button, input, Int2ObjectMaps.emptyMap(),
							HashedStack.EMPTY));
					return slot + " " + button + " " + input;
				}
				case FILTER -> new InventoryActionPacket(InventoryAction.SET_FILTER, slot,
						((AEItemKey) packets.key()).toStack()).handleOnServer(player);
				case AE2_ACTION -> {
					var action = InventoryAction.values()[random.nextInt(InventoryAction.values().length)];
					new InventoryActionPacket(action, slot, 0L).handleOnServer(player);
					return slot + " " + action;
				}
				case SWAP -> {
					// AE2's own menus fail on a slot that is not there.
					int there = player.containerMenu.slots.size();
					int with = random.nextInt(Math.max(1, slots));
					if (slot >= 0 && slot < there && with < there) {
						new SwapSlotsPacket(slot, with).handleOnServer(player);
					}
					return slot + " " + with;
				}
				case NETWORK -> {
					var action = InventoryAction.values()[random.nextInt(InventoryAction.values().length)];
					new MEInteractionPacket(menu.containerId, random.nextInt(8) - 1L, action).handleOnServer(player);
					return action.name();
				}
				case SETTING -> new ConfigButtonPacket(chance(2) ? Settings.REDSTONE_CONTROLLED : Settings.SORT_BY,
						true).handleOnServer(player);
				case SWITCH -> {
					List<MenuType<?>> types = List.of(PriorityMenu.TYPE, CraftAmountMenu.TYPE, CraftConfirmMenu.TYPE,
							CommunityContent.settingsMenu.get(), CommunityContent.logMenu.get(),
							FilterContent.busMenu.get());
					var type = types.get(random.nextInt(types.size()));
					@SuppressWarnings("unchecked")
					var sub = (MenuType<? extends ISubMenu>) type;
					SwitchGuisPacket.openSubMenu(sub).handleOnServer(player);
				}
				case BACK -> SwitchGuisPacket.returnToParentMenu().handleOnServer(player);
				case CLOSE -> player.closeContainer();
				case REPLACE -> {
					Device device = last != null && last.device() != null && chance(2) ? last.device()
							: Device.values()[random.nextInt(Device.values().length)];
					replaced = device;
					site.replace(device);
					if (device == Device.STATION) {
						site.station().placedBy(site.players.getFirst());
						site.station().addTrusted(site.players.get(1).getUUID(), "Friend52");
					}
					return device.name();
				}
				case WALK -> player.setPos(rights.isAway(player) ? site.beside() : site.beside().add(0, PlayersSite.AWAY, 0));
				case SPECTATE -> player.setGameMode(player.isSpectator() ? GameType.SURVIVAL
						: GameType.SPECTATOR);
			}
			return "";
		}

		/** A slot with cards in it: those go in and out of devices, other items mostly stay with the player. */
		private int cardSlot(AbstractContainerMenu menu, int otherwise) {
			List<Integer> found = menu.slots.stream().filter(slot -> AEItems.SPEED_CARD.is(slot.getItem())
					|| slot.getItem().is(FilterContent.item.get())).map(slot -> slot.index).toList();
			return found.isEmpty() ? otherwise : found.get(random.nextInt(found.size()));
		}

		private String name(ServerPlayer player) {
			return player.getGameProfile().name();
		}

		void leave() {
			site.players.forEach(player -> site.level.getServer().getPlayerList().remove(player));
			site.drops().forEach(Entity::discard);
		}
	}

	static void storm(GameTestHelper helper, int seed) {
		Run run = new Run(helper, seed);
		run.site.build();
		for (String name : List.of("Owner52", "Friend52", "Stranger52")) {
			run.join(name);
		}
		helper.startSequence()
				.thenIdle(SecurityNetwork.BOOT_TICKS)
				.thenExecute(run::start)
				.thenIdle(5)
				.thenExecute(() -> {
					for (Device device : Device.values()) {
						var node = ((IActionHost) run.site.at(device)).getActionableNode();
						check(helper, node != null && node.isActive(), device + " is not online");
					}
					check(helper, GuardRules.guardAt(run.site.level, helper.absolutePos(Device.KEEPER.pos)) != null,
							"nothing guards the network");
				})
				.thenExecuteFor(TICKS, run::tick)
				.thenExecute(() -> {
					long screens = run.effects.keySet().stream().filter(kind -> kind.startsWith(Act.OWN + " ")).count();
					check(helper, screens >= 6, "the packets changed too little: " + run.effects);
					check(helper, run.refusals >= 500, "only " + run.refusals + " tries without access");
					run.leave();
				})
				.thenSucceed();
	}

	private HardeningRound52Tests() {
	}
}
