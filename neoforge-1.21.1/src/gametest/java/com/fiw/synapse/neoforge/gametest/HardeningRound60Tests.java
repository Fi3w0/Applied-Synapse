package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;

import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.community.CommunitySettingsMenu;
import com.fiw.synapse.community.CommunityTerminalPart;
import com.fiw.synapse.core.security.DailyLimits;
import com.fiw.synapse.crafting.CraftingWatchdogMenu;
import com.fiw.synapse.crafting.CraftingWatchdogPart;
import com.fiw.synapse.crafting.WatchdogContent;
import com.fiw.synapse.emitter.AnalogLevelEmitterMenu;
import com.fiw.synapse.emitter.AnalogLevelEmitterPart;
import com.fiw.synapse.emitter.EmitterContent;
import com.fiw.synapse.neoforge.gametest.PlayersSite.Device;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;

/** Round 60: two players with the same screen open. Two real clients do the same in scripts/clienttest-duo. */
final class HardeningRound60Tests {
	/**
	 * What one player sets reaches the screen of the other. These numbers were sent once, on opening, so the
	 * second player went on reading, and working with, the old ones.
	 */
	static void everyViewerSeesTheNumber(GameTestHelper helper) {
		PlayersSite site = new PlayersSite(helper);
		site.build();
		helper.runAfterDelay(AutomationNetwork.BOOT_TICKS, () -> play(helper, site));
	}

	private static void play(GameTestHelper helper, PlayersSite site) {
		Player owner = SecurityNetwork.player(helper, "h60_owner");
		Player other = SecurityNetwork.player(helper, "h60_other");
		for (Player player : new Player[] { owner, other }) {
			player.setPos(site.beside());
		}

		var emitter = (AnalogLevelEmitterPart) site.at(Device.ANALOG);
		var bounds = new AnalogLevelEmitterMenu(EmitterContent.menu.get(), 1, owner.getInventory(), emitter);
		var seenBounds = new AnalogLevelEmitterMenu(EmitterContent.menu.get(), 1, other.getInventory(), emitter);
		bounds.setLower(45);
		bounds.setUpper(4500);
		seenBounds.broadcastChanges();
		check(helper, emitter.lower() == 45 && emitter.upper() == 4500, "the bounds were not set");
		check(helper, seenBounds.lower() == 45 && seenBounds.upper() == 4500,
				"the other player sees " + seenBounds.lower() + " to " + seenBounds.upper());

		var watchdog = (CraftingWatchdogPart) site.at(Device.WATCHDOG);
		var time = new CraftingWatchdogMenu(WatchdogContent.menu.get(), 1, owner.getInventory(), watchdog);
		var seenTime = new CraftingWatchdogMenu(WatchdogContent.menu.get(), 1, other.getInventory(), watchdog);
		time.setSeconds(45);
		seenTime.broadcastChanges();
		check(helper, watchdog.seconds() == 45, "the time was not set");
		check(helper, seenTime.seconds() == 45, "the other player sees " + seenTime.seconds() + " s");

		var terminal = (CommunityTerminalPart) site.at(Device.COMMUNITY);
		// Set at the part, as its managers do: nobody placed this one, so nobody manages it.
		var seenLimits = new CommunitySettingsMenu(CommunityContent.settingsMenu.get(), 1, other.getInventory(), terminal);
		terminal.setLimits(new DailyLimits.Limits(45, 450));
		seenLimits.broadcastChanges();
		check(helper, seenLimits.perItem() == 45 && seenLimits.total() == 450,
				"the other manager sees " + seenLimits.perItem() + " and " + seenLimits.total());
		helper.succeed();
	}

	private HardeningRound60Tests() {
	}
}
