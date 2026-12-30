package com.fiw.synapse.neoforge.clienttest;

import com.fiw.synapse.client.StockKeeperScreen;
import com.fiw.synapse.client.emitter.AnalogLevelEmitterScreen;
import com.fiw.synapse.client.ring.RingView;

import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

import com.mojang.blaze3d.platform.InputConstants;

/**
 * The other half of {@link DuoHostScenario}: a second client that joins over the network and knows only what
 * the server sends it.
 */
final class DuoGuestScenario implements ClientScenario {
	private final boolean rights;

	DuoGuestScenario(boolean rights) {
		this.rights = rights;
	}

	@Override
	public String name() {
		return rights ? "duo_rights_guest" : "duo_numbers_guest";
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
		meeting.run(() -> play(test, meeting));
	}

	private void play(TestClient test, Meeting meeting) {
		meeting.await("world open");
		String address = DuoHostScenario.ADDRESS + ":" + Integer.getInteger("applied_synapse.clienttest.port");
		test.client(() -> ConnectScreen.startConnecting(new TitleScreen(), test.minecraft,
				ServerAddress.parseString(address), new ServerData("test", address, ServerData.Type.OTHER), false, null));
		test.waitClient("the owner's world", () -> {
			test.check(!(test.minecraft.gui.screen() instanceof DisconnectedScreen), "the owner's world refused this client");
			return test.minecraft.player != null && test.minecraft.gui.screen() == null;
		});
		meeting.done("joined");
		if (rights) {
			rings(test, meeting);
			trust(test, meeting);
			machineGone(test, meeting);
		} else {
			numbers(test, meeting);
		}
	}

	static void numbers(TestClient test, Meeting meeting) {
		for (DuoNumbers device : DuoNumbers.ALL) {
			meeting.await(device.name() + " there");
			device.enter(test);
			meeting.done(device.name() + " open");
			device.sees(test, meeting, "45");
			device.set(test, "31");
			meeting.done(device.name() + " seen");
			ScreenChecks.close(test);
			meeting.done(device.name() + " closed");
		}
	}

	private static void rings(TestClient test, Meeting meeting) {
		test.waitClient("the owner's ring on this client", () -> DuoHostScenario.wearsRing(test));
		test.waitClient("a ring that is online", () -> RingView.status().network() != null);
		meeting.done("ring online");
		test.waitClient("the owner's mark", () -> RingView.status().marks().stream()
				.anyMatch(mark -> mark.owner().equals("Dev")));
		test.input.key(InputConstants.KEY_COMMA);
		test.waitClient("the own mark", () -> RingView.status().marks().size() == 2);
		test.screenshot("marks");
		meeting.done("mark seen");
	}

	static void trust(TestClient test, Meeting meeting) {
		meeting.await("guarded");
		refused(test);
		meeting.done("refused");
		meeting.await("trusted");
		ScreenChecks.openByUse(test, AnalogLevelEmitterScreen.class);
		meeting.done("let in");
		test.waitClient("lockdown to close the screen", () -> test.minecraft.gui.screen() == null);
		test.screenshot("locked_out");
		refused(test);
		meeting.done("locked out");
		meeting.await("lifted");
		ScreenChecks.openByUse(test, AnalogLevelEmitterScreen.class);
		meeting.done("let in again");
		test.waitClient("the lost trust to close the screen", () -> test.minecraft.gui.screen() == null);
		refused(test);
		meeting.done("not trusted any more");
	}

	private static void machineGone(TestClient test, Meeting meeting) {
		meeting.await("keeper there");
		ScreenChecks.openByUse(test, StockKeeperScreen.class);
		meeting.done("keeper open");
		test.waitClient("the target the owner set", () -> ScreenChecks.fields(test).getFirst().getValue().equals("45"));
		PartScreenScenario.type(test, 1, "31");
		meeting.done("keeper seen");
		PartScreenScenario.fill(test, 1, "99");
		meeting.done("half typed");
		test.waitClient("the screen to close", () -> test.minecraft.gui.screen() == null);
		test.waitTicks(20);
		test.check(test.client(() -> test.minecraft.getConnection() != null), "thrown out of the world");
		meeting.done("keeper closed");
		TestWorld.leave(test);
		meeting.done("left");
	}

	/** A click on the device under the crosshair opens nothing. */
	private static void refused(TestClient test) {
		test.waitTicks(10);
		test.input.click(TestInput.RIGHT);
		test.waitTicks(20);
		test.check(test.client(() -> test.minecraft.gui.screen() == null), "a player without rights got a screen");
	}
}
