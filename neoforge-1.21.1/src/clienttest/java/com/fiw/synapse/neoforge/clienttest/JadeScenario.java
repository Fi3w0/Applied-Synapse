package com.fiw.synapse.neoforge.clienttest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.crafting.WatchdogContent;
import com.fiw.synapse.crafting.queue.CraftingQueueContent;
import com.fiw.synapse.emitter.EmitterContent;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.holo.HoloContent;
import com.fiw.synapse.pylon.PylonContent;
import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.stock.StockContent;

import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

import net.neoforged.fml.ModList;

/** Next to Jade: its box says something of ours about every device, and our theme can be picked. */
final class JadeScenario implements ClientScenario {
	@Override
	public String name() {
		return "jade";
	}

	/** Needs {@code CLIENTTEST_ARGS=-Paddons=jade}. */
	@Override
	public boolean inAll() {
		return false;
	}

	@Override
	public void run(TestClient test) {
		test.check(ModList.get().isLoaded("jade"), "run with CLIENTTEST_ARGS=-Paddons=jade");
		JadeBox.checkTheme(test);
		Map<String, Supplier<? extends Item>> parts = new LinkedHashMap<>();
		parts.put("rule_import_bus", BusContent.importBus);
		parts.put("rule_export_bus", BusContent.exportBus);
		parts.put("rule_storage_bus", BusContent.storageBus);
		parts.put("harvesting_plane", () -> FarmingContent.plane.get().asItem());
		parts.put("analog_level_emitter", EmitterContent.item);
		parts.put("crafting_watchdog", WatchdogContent.item);
		parts.put("community_terminal", CommunityContent.item);
		parts.forEach((name, part) -> {
			test.onServer(server -> PartRig.build(server, part));
			look(test, name, part.get().getDescriptionId());
		});
		Map<String, Supplier<? extends Block>> blocks = new LinkedHashMap<>();
		blocks.put("stock_keeper", StockContent.block);
		blocks.put("crafting_queue", CraftingQueueContent.block);
		blocks.put("security_station", SecurityContent.block);
		blocks.put("charging_pylon", PylonContent.block);
		blocks.put("holo_terminal", HoloContent.block);
		blocks.forEach((name, block) -> {
			test.onServer(server -> server.overworld().setBlockAndUpdate(PartRig.CABLE,
					block.get().defaultBlockState()));
			look(test, name, block.get().getDescriptionId());
		});
	}

	private static void look(TestClient test, String name, String title) {
		test.waitClient(name + " in Jade's box", () -> JadeBox.lines().startsWith(
				net.minecraft.locale.Language.getInstance().getOrDefault(title)));
		// The server's part of the box comes a few ticks after its title.
		test.waitTicks(30);
		String text = test.client(JadeBox::lines);
		com.fiw.synapse.AppliedSynapse.LOGGER.info("Jade says about {}: {}", name, text.replace("\n", " | "));
		test.screenshot(name);
		test.check(!text.contains("applied_synapse"), name + " shows a raw key: " + text);
	}
}
