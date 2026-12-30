package com.fiw.synapse.clienttest;

import com.fiw.synapse.client.ae.TypedNumber;
import com.fiw.synapse.gametest.TestCompat;
import com.fiw.synapse.client.crafting.CraftingWatchdogScreen;
import com.fiw.synapse.client.emitter.AnalogLevelEmitterScreen;
import com.fiw.synapse.crafting.CraftingWatchdogPart;
import com.fiw.synapse.crafting.WatchdogContent;
import com.fiw.synapse.emitter.AnalogLevelEmitterPart;
import com.fiw.synapse.emitter.EmitterContent;

import net.minecraft.world.level.material.Fluids;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.GenericStack;

/**
 * A field left with a number the device does not take shows what the device has: not the 9999 seconds
 * that were cut to an hour, and not an emptied or unreadable bound.
 */
final class OddNumbersScenario implements ClientScenario {
	@Override
	public String name() {
		return "odd_numbers";
	}

	@Override
	public void run(TestClient test) {
		for (String invalid : new String[] { "1kk", "2KiKi", "1kg", "1 k", "2+3 k" }) {
			test.check(TypedNumber.parse(invalid).isEmpty(), "accepted invalid amount " + invalid);
		}
		test.check(TypedNumber.parse("(2+3)k").orElseThrow() == 5000, "suffix after parentheses");
		test.check(TypedNumber.parse("1.5Ki").orElseThrow() == 1536, "binary suffix");
		test.check(TypedNumber.parse("2k/1k").orElseThrow() == 2, "suffix belongs to the divisor");

		PartRig.swap(test, WatchdogContent.item);
		ScreenChecks.openByUse(test, CraftingWatchdogScreen.class);
		PartScreenScenario.fill(test, 0, "9999");
		test.waitServer("an hour at most", server -> ((CraftingWatchdogPart) PartRig.part(server)).seconds() == 3600);
		leave(test);
		shows(test, 0, "3600");
		ScreenChecks.close(test);

		PartRig.swap(test, EmitterContent.item);
		ScreenChecks.openByUse(test, AnalogLevelEmitterScreen.class);
		PartScreenScenario.fill(test, 1, "750");
		test.waitServer("upper bound 750", server -> ((AnalogLevelEmitterPart) PartRig.part(server)).upper() == 750);
		for (String odd : new String[] { "", "-5", "9999999999999999999" }) {
			PartScreenScenario.fill(test, 1, odd);
			leave(test);
			long upper = test.server(server -> ((AnalogLevelEmitterPart) PartRig.part(server)).upper());
			shows(test, 1, Long.toString(upper));
		}
		// Water is stored in the loader's small unit and typed in buckets, as in AE2's Level Emitter.
		PartScreenScenario.fill(test, 1, Integer.toString(750 * TestCompat.MB));
		leave(test);
		test.onServer(server -> ((AnalogLevelEmitterPart) PartRig.part(server)).getConfig().setStack(0,
				new GenericStack(AEFluidKey.of(Fluids.WATER), 1)));
		test.waitClient("750 mB as buckets", () -> ScreenChecks.fields(test).get(1).getValue().equals("0.75"));
		PartScreenScenario.fill(test, 1, "1.5");
		test.waitServer("a bucket and a half",
				server -> ((AnalogLevelEmitterPart) PartRig.part(server)).upper() == 1500 * TestCompat.MB);
		leave(test);
		shows(test, 1, "1.5");
		test.input.move(1, 1);
		test.screenshot("water");
		ScreenChecks.close(test);
	}

	/** Clicks the panel's title, where there is nothing to press. */
	private static void leave(TestClient test) {
		ScreenChecks.clickPanel(test, 60, 9);
		test.waitTicks(3);
	}

	private static void shows(TestClient test, int field, String wanted) {
		String shown = test.client(() -> ScreenChecks.fields(test).get(field).getValue());
		test.check(shown.equals(wanted), "the field shows '" + shown + "', the device has " + wanted);
	}
}
