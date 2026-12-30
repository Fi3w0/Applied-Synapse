package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import com.fiw.synapse.neoforge.ring.RingAttachments;
import com.fiw.synapse.ring.RingActionPayload;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingLookData;
import com.fiw.synapse.ring.RingService;
import com.fiw.synapse.ring.RingStatusPayload;

import net.minecraft.gametest.framework.GameTestHelper;

/** The ring without the ME HUD card: its light, and the marks that map mods show. */
final class RingWithoutHudCardTests {
	private RingWithoutHudCardTests() {
	}

	/**
	 * 1) RingLookData.isLit must not overflow on NONE / Long.MIN_VALUE when first equipped, and must
	 *    stay lit for exactly pulseTicks after a card fires.
	 * 2) RingService.refresh must still include network team marks for map mods even when the ME HUD
	 *    card is not installed (while keeping network HUD readouts null).
	 */
	static void pulseAndMarksWithoutHudCard(GameTestHelper helper) {
		// Overflow protection on RingLookData.NONE and freshly equipped rings.
		check(helper, !RingLookData.NONE.isLit(0, 10), "NONE lit at tick 0");
		RingLookData fresh = new RingLookData(true, Long.MIN_VALUE);
		check(helper, !fresh.isLit(0, 10), "freshly worn ring lit at tick 0");
		check(helper, !fresh.isLit(1000, 10), "freshly worn ring lit at tick 1000");
		check(helper, !fresh.isLit(Long.MAX_VALUE, 10), "freshly worn ring lit at MAX_VALUE");
		RingLookData pulsed = new RingLookData(true, 500);
		check(helper, !pulsed.isLit(499, 10), "ring lit before pulse");
		check(helper, pulsed.isLit(500, 10) && pulsed.isLit(509, 10), "ring not lit during pulse window");
		check(helper, !pulsed.isLit(510, 10), "ring still lit after pulse expired");

		RingRig rig = RingRig.build(helper);
		helper.startSequence()
				.thenIdle(RingRig.BOOT_TICKS)
				.thenExecute(() -> {
					var player = rig.wearer(rig.ring());
					// Equip look without pulsing: must not render lit.
					RingContent.look.setWorn(player, true);
					long now = helper.getLevel().getGameTime();
					check(helper, !player.getData(RingAttachments.LOOK).isLit(now, 10),
							"RingAttachments.LOOK lit immediately on equip without firing a card");
					RingContent.look.pulse(player);
					check(helper, player.getData(RingAttachments.LOOK).isLit(now, 10),
							"RingAttachments.LOOK not lit after pulse");

					// Place a team mark, then refresh status WITHOUT ME HUD card installed.
					RingActionPayload.of(RingActionPayload.Action.MARK).apply(player);
					RingStatusPayload payload = RingService.refresh(player);
					check(helper, payload.network() == null, "HUD network readout sent without ME HUD card");
					check(helper, payload.marks().size() == 1,
							"expected 1 team mark synced for map mods without ME HUD card, got " + payload.marks());
				})
				.thenSucceed();
	}
}
