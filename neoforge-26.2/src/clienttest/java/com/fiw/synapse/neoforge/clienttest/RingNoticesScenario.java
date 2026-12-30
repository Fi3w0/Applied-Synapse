package com.fiw.synapse.neoforge.clienttest;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.client.hud.HudEvents;
import com.fiw.synapse.client.integration.NetworkMapView;
import com.fiw.synapse.client.ring.RingView;
import com.fiw.synapse.core.integration.IntrusionAlert;
import com.fiw.synapse.integration.NetworkMapPayload;
import com.fiw.synapse.ring.CraftDonePayload;
import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingActionPayload;
import com.fiw.synapse.ring.RingActionPayload.Action;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingStatus;

import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

import appeng.api.config.Actionable;
import appeng.api.ids.AEComponents;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.client.gui.me.common.FinishedJobToast;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.network.clientbound.CraftingJobStatusPacket;
import appeng.crafting.pattern.EncodedCraftingPattern;
import appeng.items.tools.powered.WirelessTerminalItem;

/** Every popup the guide promises comes up by its name when the thing it tells of happens. */
final class RingNoticesScenario implements ClientScenario {
	private static final String KEY = "hud.applied_synapse.notice.";
	private static final BlockPos PROVIDER = new BlockPos(3, 100, -2);
	/** Farther from the wearer's place than a waypoint counts as left, still within reach of the network. */
	private static final BlockPos AWAY = new BlockPos(-12, 100, 3);

	@Override
	public String name() {
		return "ring_notices";
	}

	@Override
	public void run(TestClient test) {
		test.onServer(RingScenario::build);
		test.waitServer("the access point online", server -> RingScenario.accessPoint(server).isActive());
		test.onServer(RingScenario::equip);
		test.waitClient("the ring online", () -> RingView.status().status() == RingStatus.ONLINE
				&& RingView.status().network() != null && RingView.bootElapsed() < 0);
		quiet(test);

		act(test, new RingActionPayload(Action.ADD_WAYPOINT, 0, "Home"));
		expect(test, "waypoint");
		test.onServer(server -> {
			server.overworld().setBlockAndUpdate(AWAY.below(), Blocks.SMOOTH_STONE.defaultBlockState());
			move(server, AWAY);
		});
		test.waitTicks(20);
		quiet(test);
		test.onServer(RingScenario::stand);
		expect(test, "arrived");

		act(test, RingActionPayload.of(Action.MARK));
		expect(test, "mark");

		act(test, RingActionPayload.of(Action.LOCKDOWN));
		expect(test, "the lockdown popup", Component.translatable("hud.applied_synapse.lockdown"));
		act(test, RingActionPayload.of(Action.LOCKDOWN));

		craftToasts(test);

		test.onServer(server -> {
			var level = server.overworld();
			level.setBlockAndUpdate(PROVIDER, AEBlocks.PATTERN_PROVIDER.block().defaultBlockState());
			((PatternProviderBlockEntity) level.getBlockEntity(PROVIDER)).getLogic().getPatternInv()
					.addItems(stalePattern());
		});
		expect(test, "problem");

		test.onServer(server -> {
			ItemStack ring = RingScenario.worn(server);
			MeRingItem item = (MeRingItem) ring.getItem();
			item.extractAEPower(ring, item.getAECurrentPower(ring) * 0.9, Actionable.MODULATE);
			RingContent.slot.set(PartRig.player(server), ring);
		});
		expect(test, "ring_energy");

		// One player is alone in this world, so the alert comes from here.
		test.client(() -> NetworkMapView.receive(new NetworkMapPayload(true, Level.OVERWORLD, List.of(),
				new IntrusionAlert("Herobrine", 20, 100, -14), 0)));
		expect(test, "intrusion");
		quiet(test);

		test.onServer(server -> server.overworld().removeBlock(RingScenario.accessPoint(server).getBlockPos(), false));
		test.waitClient("the popup of the lost link", () -> RingView.status().status() != RingStatus.ONLINE
				&& RingView.status().status().text().equals(HudEvents.showing()));
		test.screenshot("link_lost");
		test.onServer(RingScenario::build);
		expect(test, "the popup of the link that is back", RingStatus.ONLINE.text());
	}

	/** The popup stands in for AE2's toast, adds up repeats, and leaves AE2's toast for a craft it does not tell of. */
	private static void craftToasts(TestClient test) {
		test.onServer(server -> {
			ItemStack terminal = AEItems.WIRELESS_CRAFTING_TERMINAL.stack();
			terminal.set(AEComponents.WIRELESS_LINK_TARGET,
					GlobalPos.of(Level.OVERWORLD, RingScenario.accessPoint(server).getBlockPos()));
			((WirelessTerminalItem) terminal.getItem()).injectAEPower(terminal, 1000, Actionable.MODULATE);
			PartRig.player(server).getInventory().setItem(20, terminal);
		});
		test.waitClient("the wireless terminal", () -> !test.minecraft.player.getInventory().getItem(20).isEmpty());
		for (int i = 0; i < 3; i++) {
			test.onServer(server -> finish(server, true));
		}
		expect(test, "craft");
		test.waitTicks(10);
		test.check(!toast(test), "AE2's toast shows beside the ring's popup");
		test.screenshot("craft");
		quiet(test);
		test.onServer(server -> finish(server, false));
		test.waitClient("AE2's toast for a craft of another network", () -> toast(test));
	}

	private static boolean toast(TestClient test) {
		return test.minecraft.gui.toastManager().getToast(FinishedJobToast.class, Toast.NO_TOKEN) != null;
	}

	/** What the server sends when a craft is done, on the ring's network or on another. */
	private static void finish(MinecraftServer server, boolean ours) {
		var player = PartRig.player(server);
		var what = AEItemKey.of(Items.IRON_BLOCK);
		if (ours) {
			CraftDonePayload.send(player, RingScenario.accessPoint(server).getGrid(), new GenericStack(what, 1));
		}
		player.connection.send(new CraftingJobStatusPacket(UUID.randomUUID(), what, 1, 0,
				CraftingJobStatusPacket.Status.FINISHED));
	}

	/** A pattern whose recipe a data pack removed. */
	private static ItemStack stalePattern() {
		ItemStack pattern = AEItems.CRAFTING_PATTERN.stack();
		pattern.set(AEComponents.ENCODED_CRAFTING_PATTERN, new EncodedCraftingPattern(
				List.of(new ItemStack(Items.IRON_NUGGET)), new ItemStack(Items.IRON_INGOT),
				ResourceKey.create(Registries.RECIPE, AppliedSynapse.id("removed_recipe")), false, false));
		return pattern;
	}

	private static void act(TestClient test, RingActionPayload action) {
		test.onServer(server -> action.apply(PartRig.player(server)));
	}

	private static void expect(TestClient test, String notice) {
		expect(test, "the popup " + notice, Component.translatable(KEY + notice));
	}

	private static void expect(TestClient test, String what, Component title) {
		test.waitClient(what, () -> title.equals(HudEvents.showing()));
	}

	private static void quiet(TestClient test) {
		test.waitClient("no popup left", () -> HudEvents.showing() == null);
	}

	private static void move(MinecraftServer server, BlockPos to) {
		PartRig.player(server).teleportTo(server.overworld(), to.getX() + 0.5, to.getY(), to.getZ() + 0.5,
				Set.of(), 180.0F, 10.0F, true);
	}
}
