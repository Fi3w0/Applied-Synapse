package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.CABLE;

import java.util.List;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleFilter;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.emitter.AnalogLevelEmitterPart;
import com.fiw.synapse.emitter.EmitterContent;
import com.fiw.synapse.filter.FilterContent;
import com.fiw.synapse.filter.RuleFilterItem;
import com.fiw.synapse.filter.RuleFilterMenu;
import com.fiw.synapse.filter.RuleFilterPayload;
import com.fiw.synapse.filter.RuleFilterPayload.Op;
import com.fiw.synapse.grid.PartTarget;
import com.fiw.synapse.neoforge.gametest.MenuGuardTests.Viewer;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingActionPayload;
import com.fiw.synapse.ring.RingActionPayload.Action;
import com.fiw.synapse.ring.RingService;
import com.fiw.synapse.ring.Waypoint;
import com.fiw.synapse.terminal.EmitterEditPayload;
import com.fiw.synapse.terminal.EmitterTerminalMenu;
import com.fiw.synapse.terminal.EmitterTerminalPart;
import com.fiw.synapse.terminal.TerminalContent;

import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import net.neoforged.neoforge.network.connection.ConnectionType;

import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;

/**
 * Hardening round 36: a click made on a list that another player, or the click before it, has
 * already changed; and packets sent faster than any screen would.
 */
final class HardeningRound36Tests {
	private static final Rule IRON = Rule.of(RuleKind.ITEM, "minecraft:iron_ingot", true);
	private static final Rule GOLD = Rule.of(RuleKind.ITEM, "minecraft:gold_ingot", true);
	private static final Rule COAL = Rule.of(RuleKind.ITEM, "minecraft:coal", true);
	private static final int FLOOD = 20;

	private HardeningRound36Tests() {
	}

	/** Both see the same rules of the filter in one bus, and both press a button before either list changes. */
	static void twoPlayersOneFilter(GameTestHelper helper) {
		var bus = (RuleImportBusPart) SecurityNetwork.build(helper, (IPartItem<?>) BusContent.importBus.get());
		ItemStack card = new ItemStack(FilterContent.item.get());
		RuleFilterItem.setFilter(card, new RuleFilter(List.of(IRON, GOLD, COAL), false));
		bus.getUpgrades().addItems(card);
		var first = new Viewer(helper, "First36");
		var second = new Viewer(helper, "Second36");
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					for (Viewer viewer : List.of(first, second)) {
						viewer.open(new RuleFilterMenu(FilterContent.busMenu.get(), 1, viewer.getInventory(), bus));
					}
					both(first, second, RuleFilterPayload.edit(1, Op.REMOVE, 0, IRON));
					check(helper, rules(bus).equals(List.of(GOLD, COAL)), "after both removed iron: " + rules(bus));

					both(first, second, RuleFilterPayload.edit(1, Op.TOGGLE, 0, GOLD));
					check(helper, rules(bus).equals(List.of(GOLD.withAllow(false), COAL)),
							"after both made gold denied: " + rules(bus));

					// The second still sees coal on row 1 when the first has moved it to row 0.
					RuleFilterPayload.edit(1, Op.UP, 1, COAL).apply(first);
					RuleFilterPayload.edit(1, Op.REMOVE, 1, COAL).apply(second);
					check(helper, rules(bus).equals(List.of(GOLD.withAllow(false))),
							"after coal was moved and removed: " + rules(bus));

					both(first, second, RuleFilterPayload.invert(1, true));
					check(helper, bus.installedFilter().rules().invert(), "the second player undid the first's switch");
				})
				.thenSucceed();
	}

	private static void both(Player first, Player second, RuleFilterPayload edit) {
		edit.apply(first);
		edit.apply(second);
	}

	private static List<Rule> rules(RuleImportBusPart bus) {
		return bus.installedFilter().rules().rules();
	}

	/** A rule kind that does not exist fails the packet when it is read. */
	static void forgedRuleKindIsRefused(GameTestHelper helper) {
		var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess(),
				ConnectionType.NEOFORGE);
		buffer.writeVarInt(1).writeVarInt(Op.ADD.ordinal()).writeVarInt(0).writeVarInt(99);
		buffer.writeUtf("minecraft:coal");
		buffer.writeBoolean(true);
		try {
			helper.fail("read as " + RuleFilterPayload.STREAM_CODEC.decode(buffer));
		} catch (DecoderException expected) {
			helper.succeed();
		}
	}

	/** One player sets the lower bound, the other the upper one: neither puts the other's old number back. */
	static void twoPlayersOneEmitter(GameTestHelper helper) {
		Emitters rig = Emitters.build(helper);
		var first = new Viewer(helper, "First36");
		var second = new Viewer(helper, "Second36");
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					rig.emitter.setBounds(10, 100);
					rig.open(first);
					rig.open(second);
					PartTarget target = PartTarget.of(rig.emitter);
					EmitterEditPayload.setThreshold(1, target, 50, EmitterEditPayload.KEEP).apply(first);
					check(helper, rig.emitter.upper() == 100, "the lower bound's edit set the upper one to "
							+ rig.emitter.upper());
					EmitterEditPayload.setThreshold(1, target, EmitterEditPayload.KEEP, 500).apply(second);
					check(helper, rig.emitter.lower() == 50 && rig.emitter.upper() == 500,
							"bounds " + rig.emitter.lower() + " to " + rig.emitter.upper());
				})
				.thenSucceed();
	}

	/** The second click of a double click reaches the server before the shorter list reaches the screen. */
	static void waypointDoubleClick(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		Player player = rig.wearer(rig.ring());
		for (String name : List.of("Home", "Mine", "Farm")) {
			new RingActionPayload(Action.ADD_WAYPOINT, 0, name).apply(player);
		}
		var click = new RingActionPayload(Action.REMOVE_WAYPOINT, 0, "Home");
		click.apply(player);
		click.apply(player);
		var left = MeRingItem.waypoints(RingRig.worn(player)).stream().map(Waypoint::name).toList();
		check(helper, left.equals(List.of("Mine", "Farm")), "left " + left);
		helper.succeed();
	}

	/** Each look at a list walks the whole network, so many requests in one tick get one look. */
	static void refreshFloodLooksOnce(GameTestHelper helper) {
		Emitters rig = Emitters.build(helper);
		var viewer = new Viewer(helper, "Flood36");
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					EmitterTerminalMenu menu = rig.open(viewer);
					menu.broadcastChanges();
					var shown = menu.snapshot().get();
					check(helper, shown.entries().size() == 1, "listed " + shown.entries().size());
					PartTarget target = PartTarget.of(rig.emitter);
					for (int i = 0; i < FLOOD; i++) {
						EmitterEditPayload.refresh(1).apply(viewer);
						EmitterEditPayload.rename(1, target, "Name " + i).apply(viewer);
						check(helper, menu.snapshot().get() == shown, "packet " + i + " made the server look at once");
					}
					menu.broadcastChanges();
					String name = menu.snapshot().get().entries().getFirst().customName();
					check(helper, name.equals("Name " + (FLOOD - 1)), "the next look shows " + name);
				})
				.thenSucceed();
	}

	/** The same for the ring's keys, whose answer reads the network for the HUD and the map. */
	static void ringKeyFloodAnswersOnce(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		helper.startSequence()
				.thenIdle(RingRig.BOOT_TICKS)
				.thenExecute(() -> {
					Player player = rig.wearer(rig.ring());
					RingService.tick(player);
					long before = RingService.mapPacketsSent();
					for (int i = 0; i < FLOOD; i++) {
						RingActionPayload.of(Action.TOGGLE_TIPPED_ARROWS).apply(player);
					}
					check(helper, RingService.mapPacketsSent() == before,
							"answered " + (RingService.mapPacketsSent() - before) + " times within the tick");
					RingService.tick(player);
					RingService.tick(player);
					check(helper, RingService.mapPacketsSent() == before + 1,
							"answered " + (RingService.mapPacketsSent() - before) + " times, not once");
				})
				.thenSucceed();
	}

	private record Emitters(EmitterTerminalPart terminal, AnalogLevelEmitterPart emitter) {
		@SuppressWarnings("unchecked")
		static Emitters build(GameTestHelper helper) {
			var terminal = SecurityNetwork.build(helper, TerminalContent.emitterTerminal.get());
			var emitter = PartHelper.setPart(helper.getLevel(), helper.absolutePos(CABLE), Direction.SOUTH, null,
					(IPartItem<AnalogLevelEmitterPart>) EmitterContent.item.get());
			check(helper, emitter != null, "the emitter was not placed");
			return new Emitters(terminal, emitter);
		}

		EmitterTerminalMenu open(Viewer viewer) {
			return viewer.open(new EmitterTerminalMenu(TerminalContent.emitterMenu.get(), 1, viewer.getInventory(),
					terminal));
		}
	}
}
