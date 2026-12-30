package com.fiw.synapse.neoforge.clienttest;

import static com.fiw.synapse.neoforge.clienttest.RemoteDevicesScenario.*;

import com.fiw.synapse.card.CardContent;
import com.fiw.synapse.client.ring.RingView;
import com.fiw.synapse.client.security.StationScreen;
import com.fiw.synapse.emitter.EmitterContent;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.security.SecurityStationBlockEntity;

import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/** Dev and Guest join the same dedicated server with a fresh world and one ring each. */
final class RemotePairScenario implements ClientScenario {
	@Override
	public String name() {
		return "remote_pair";
	}

	@Override
	public boolean inAll() {
		return false;
	}

	@Override
	public boolean ownWorld() {
		return false;
	}

	@Override
	public void run(TestClient test) {
		Meeting meeting = new Meeting(test);
		meeting.run(() -> {
			new RemoteScenario().run(test);
			if (test.client(() -> test.minecraft.player.getGameProfile().name().equals("Guest"))) {
				meeting.done("guest ready");
				DuoGuestScenario.numbers(test, meeting);
				DuoGuestScenario.trust(test, meeting);
				watchOtherRing(test, meeting);
				meeting.await("done");
			} else {
				meeting.await("guest ready");
				scene(test);
				command(test, "tp Guest 1.4 100 2.5 150 32");
				test.waitClient("the guest's ring", () -> DuoHostScenario.wearsRing(test));
				numbers(test, meeting);
				security(test, meeting);
				travelAndVisibility(test, meeting);
				meeting.done("done");
			}
		});
	}

	private static void numbers(TestClient test, Meeting meeting) {
		for (DuoNumbers device : DuoNumbers.ALL) {
			part(test, device.part().get(), device.name().equals("regulator")
					? ",upgrades:[{Slot:0,id:\"" + id(CardContent.regulator.get()) + "\",count:1}]" : "");
			meeting.done(device.name() + " there");
			device.enter(test);
			meeting.await(device.name() + " open");
			device.set(test, "45");
			meeting.await(device.name() + " seen");
			device.sees(test, meeting, "31");
			ScreenChecks.close(test);
			meeting.await(device.name() + " closed");
		}
	}

	private static void security(TestClient test, Meeting meeting) {
		part(test, EmitterContent.item.get(), "");
		command(test, "tp Guest 3.5 100 3.5");
		look(test, -153.4, 40);
		hold(test, SecurityContent.block.get(), "");
		test.input.click(TestInput.RIGHT);
		test.waitClient("station placed",
				() -> test.minecraft.level.getBlockState(PartRig.CABLE.east()).is(SecurityContent.block.get()));
		hold(test, Items.AIR, "");
		look(test, -153.4, 26.6);
		ScreenChecks.openByUse(test, StationScreen.class);
		waitStation(test, "guarding",
				v -> v.status() == SecurityStationBlockEntity.Status.GUARDING && v.online().size() == 1);
		command(test, "tp Guest 1.4 100 2.5 150 32");
		meeting.done("guarded");
		meeting.await("refused");
		ScreenChecks.clickPanel(test, 60, 133);
		waitStation(test, "guest trusted", v -> v.trusted().size() == 1);
		meeting.done("trusted");
		meeting.await("let in");
		ScreenChecks.press(test, "gui.applied_synapse.security_station.lockdown_on");
		waitStation(test, "locked", v -> v.lockdown());
		meeting.await("locked out");
		ScreenChecks.press(test, "gui.applied_synapse.security_station.lockdown_off");
		waitStation(test, "unlocked", v -> !v.lockdown());
		meeting.done("lifted");
		meeting.await("let in again");
		ScreenChecks.clickPanel(test, 161, 67);
		meeting.await("not trusted any more");
		ScreenChecks.close(test);
	}

	/**
	 * Dev tests spectator/dimension/death for self while Guest checks what another player sees of
	 * Dev's worn ring: on first sight, after coming back into view, after a dimension change, and
	 * after death with keep_inventory on and off.
	 */
	private static void travelAndVisibility(TestClient test, Meeting meeting) {
		command(test, "spawnpoint @s 0 100 2");
		command(test, "item replace entity @s weapon.mainhand with minecraft:air");
		command(test, "item replace entity @s weapon.offhand with minecraft:air");
		command(test, "tp Guest 1.5 100 1.8 55 12");
		command(test, "tp @s 0.5 100 2.5 -90 0");
		test.waitTicks(10);
		meeting.done("vis start");
		meeting.await("vis initial");

		// Leave tracking range and come back into view.
		command(test, "gamemode spectator");
		test.waitClient("spectator for far", () -> test.minecraft.player.isSpectator());
		command(test, "tp @s 250.5 100 2.5");
		meeting.done("vis far");
		meeting.await("vis gone");
		command(test, "tp @s 0.5 100 2.5 -90 0");
		command(test, "gamemode survival");
		test.waitClient("back in survival", () -> !test.minecraft.player.isSpectator() && RingView.status().worn());
		meeting.done("vis back");
		meeting.await("vis returned");

		// Dimension change: Overworld -> Nether -> Overworld.
		command(test, "gamemode spectator");
		test.waitClient("spectator mode", () -> test.minecraft.player.isSpectator());
		command(test, "execute in minecraft:the_nether run tp @s 0 80 0");
		test.waitClient("in the Nether", () -> test.minecraft.level.dimension() == Level.NETHER);
		meeting.done("vis nether");
		meeting.await("vis left dim");
		command(test, "execute in minecraft:overworld run tp @s 0.5 100 2.5 -90 0");
		test.waitClient("back", () -> test.minecraft.level.dimension() == Level.OVERWORLD);
		command(test, "gamemode survival");
		test.waitClient("survival", () -> !test.minecraft.player.isSpectator() && RingView.status().worn());
		meeting.done("vis back dim");
		meeting.await("vis dim ok");

		// Death with keep_inventory true, then false.
		for (boolean keep : new boolean[] { true, false }) {
			command(test, "gamerule keep_inventory " + keep);
			if (!keep) {
				// Drop the ring away from the respawn spot so Dev does not pick it up.
				command(test, "tp @s 3.5 100 4.5");
				test.waitTicks(5);
			}
			command(test, "kill @s");
			test.waitClient("death", () -> !test.minecraft.player.isAlive() && test.minecraft.gui.screen() != null);
			test.waitTicks(30);
			test.client(() -> {
				test.minecraft.player.respawn();
				test.minecraft.gui.setScreen(null);
			});
			test.waitClient("respawn", () -> test.minecraft.player.isAlive() && test.minecraft.gui.screen() == null);
			test.waitTicks(20);
			test.waitClient("ring after death", () -> RingView.status().worn() == keep);
			command(test, "tp @s 0.5 100 2.5 -90 0");
			test.waitTicks(10);
			meeting.done(keep ? "vis respawn keep" : "vis respawn drop");
			meeting.await(keep ? "vis keep ok" : "vis drop ok");
		}
	}

	private static void watchOtherRing(TestClient test, Meeting meeting) {
		meeting.await("vis start");
		test.waitClient("other player wearing ring initially", () -> DuoHostScenario.wearsRing(test));
		test.waitTicks(10);
		test.screenshot("other_ring_initial");
		meeting.done("vis initial");

		meeting.await("vis far");
		test.waitClient("other player left view", () -> !otherPresent(test));
		meeting.done("vis gone");
		meeting.await("vis back");
		test.waitClient("other player ring back in view", () -> otherPresent(test) && DuoHostScenario.wearsRing(test));
		test.waitTicks(10);
		test.screenshot("other_ring_in_view");
		meeting.done("vis returned");

		meeting.await("vis nether");
		test.waitClient("other player left dimension", () -> !otherPresent(test));
		meeting.done("vis left dim");
		meeting.await("vis back dim");
		test.waitClient("other player ring after dimension",
				() -> otherPresent(test) && DuoHostScenario.wearsRing(test));
		test.waitTicks(10);
		test.screenshot("other_ring_after_dim");
		meeting.done("vis dim ok");

		meeting.await("vis respawn keep");
		test.waitClient("other player ring after keep_inventory death",
				() -> otherPresent(test) && DuoHostScenario.wearsRing(test));
		test.waitTicks(10);
		test.screenshot("other_ring_after_keep_death");
		meeting.done("vis keep ok");

		meeting.await("vis respawn drop");
		test.waitClient("other player back after drop death", () -> otherPresent(test));
		test.waitTicks(30);
		test.check(!test.client(() -> DuoHostScenario.wearsRing(test)),
				"other player's ring still shown after dropping on death");
		test.screenshot("other_ring_after_drop_death");
		meeting.done("vis drop ok");
	}

	private static boolean otherPresent(TestClient test) {
		return test.minecraft.level.players().stream().anyMatch(player -> player != test.minecraft.player);
	}
}
