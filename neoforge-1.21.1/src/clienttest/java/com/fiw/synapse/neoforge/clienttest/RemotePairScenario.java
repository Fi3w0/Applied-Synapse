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
			if (test.client(() -> test.minecraft.player.getGameProfile().getName().equals("Guest"))) {
				meeting.done("guest ready");
				DuoGuestScenario.numbers(test, meeting);
				DuoGuestScenario.trust(test, meeting);
				meeting.await("done");
			} else {
				meeting.await("guest ready");
				scene(test);
				command(test, "tp Guest 1.4 100 2.5 150 32");
				test.waitClient("the guest's ring", () -> DuoHostScenario.wearsRing(test));
				numbers(test, meeting);
				security(test, meeting);
				travel(test);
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
		test.waitClient("station placed", () -> test.minecraft.level.getBlockState(PartRig.CABLE.east()).is(SecurityContent.block.get()));
		hold(test, Items.AIR, "");
		look(test, -153.4, 26.6);
		ScreenChecks.openByUse(test, StationScreen.class);
		waitStation(test, "guarding", v -> v.status() == SecurityStationBlockEntity.Status.GUARDING && v.online().size() == 1);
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

	private static void travel(TestClient test) {
		command(test, "gamemode spectator");
		test.waitClient("spectator mode", () -> test.minecraft.player.isSpectator());
		command(test, "execute in minecraft:the_nether run tp @s 0 80 0");
		test.waitClient("in the Nether", () -> test.minecraft.level.dimension() == Level.NETHER);
		command(test, "execute in minecraft:overworld run tp @s 0.5 100 2.5");
		test.waitClient("back", () -> test.minecraft.level.dimension() == Level.OVERWORLD);
		command(test, "gamemode survival");
		test.waitClient("survival", () -> !test.minecraft.player.isSpectator() && RingView.status().worn());
		for (boolean keep : new boolean[] { true, false }) {
			command(test, "gamerule keepInventory " + keep);
			command(test, "kill @s");
			test.waitClient("death", () -> !test.minecraft.player.isAlive() && test.minecraft.screen != null);
			test.waitTicks(30);
			test.client(() -> {
				test.minecraft.player.respawn();
				test.minecraft.setScreen(null);
			});
			test.waitClient("respawn", () -> test.minecraft.player.isAlive() && test.minecraft.screen == null);
			test.waitTicks(20);
			test.waitClient("ring after death", () -> RingView.status().worn() == keep);
		}
	}
}
