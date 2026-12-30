package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;
import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.dust;
import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.insert;

import com.fiw.synapse.emitter.AnalogLevelEmitterMenu;
import com.fiw.synapse.emitter.AnalogLevelEmitterPart;
import com.fiw.synapse.emitter.EmitterContent;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.BlockEntity;

import appeng.api.parts.IPartItem;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.networking.CableBusBlockEntity;

/** The Analog Level Emitter on a real network, read through redstone dust. */
final class EmitterTests {
	private static final AEItemKey COBBLE = AEItemKey.of(Items.COBBLESTONE);

	@SuppressWarnings("unchecked")
	static AnalogLevelEmitterPart place(GameTestHelper helper) {
		return AutomationNetwork.build(helper, (IPartItem<AnalogLevelEmitterPart>) EmitterContent.item.get());
	}

	/** Bounds 100 and 1100: 0 when empty, 8 at 600, 15 at 1100 and above. */
	static void followsStock(GameTestHelper helper) {
		AnalogLevelEmitterPart emitter = place(helper);

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					emitter.getConfig().addFilter(Items.COBBLESTONE);
					emitter.setBounds(100, 1100);
					check(helper, emitter.strength() == 0, "empty network gave " + emitter.strength());
					insert(helper, emitter, COBBLE, 600);
				})
				.thenWaitUntil(() -> check(helper, dust(helper) == 8,
						"at 600 the dust has " + dust(helper) + ", the part " + emitter.strength()))
				.thenExecute(() -> insert(helper, emitter, COBBLE, 500))
				.thenWaitUntil(() -> check(helper, dust(helper) == 15, "at 1100 the dust has " + dust(helper)))
				.thenExecute(() -> {
					emitter.setBounds(5000, 10_000);
					check(helper, emitter.strength() == 0, "below new bounds gave " + emitter.strength());
					checkSettingsAndMenu(helper, emitter);
				})
				.thenWaitUntil(() -> check(helper, dust(helper) == 0, "dust stayed at " + dust(helper)))
				.thenSucceed();
	}

	/** Other items do not move the signal, and with no item set the signal stays 0. */
	static void ignoresOtherItemsAndNoFilter(GameTestHelper helper) {
		AnalogLevelEmitterPart emitter = place(helper);

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					emitter.setBounds(0, 100);
					insert(helper, emitter, AEItemKey.of(Items.DIRT), 5000);
				})
				.thenIdle(10)
				.thenExecute(() -> {
					check(helper, emitter.strength() == 0, "no filter gave " + emitter.strength());
					check(helper, dust(helper) == 0, "no filter, dust " + dust(helper));
					emitter.getConfig().addFilter(Items.COBBLESTONE);
					insert(helper, emitter, AEItemKey.of(Items.DIRT), 5000);
				})
				.thenIdle(10)
				.thenExecute(() -> {
					check(helper, emitter.strength() == 0, "dirt moved a cobblestone emitter to " + emitter.strength());
					check(helper, dust(helper) == 0, "dirt, dust " + dust(helper));
				})
				.thenSucceed();
	}

	/** Bounds and the filter survive a save and load; the menu reads them. */
	private static void checkSettingsAndMenu(GameTestHelper helper, AnalogLevelEmitterPart emitter) {
		var registries = helper.getLevel().registryAccess();
		BlockEntity host = emitter.getBlockEntity();
		var loaded = (CableBusBlockEntity) BlockEntity.loadStatic(host.getBlockPos(), host.getBlockState(),
				host.saveWithFullMetadata(registries), registries);
		check(helper, loaded != null, "the cable did not load");
		var copy = (AnalogLevelEmitterPart) loaded.getPart(emitter.getSide());
		check(helper, copy.lower() == 5000 && copy.upper() == 10_000, "bounds " + copy.lower() + ", " + copy.upper());
		check(helper, COBBLE.equals(copy.watchedKey()), "filter " + copy.watchedKey());
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		player.setPos(host.getBlockPos().getX() + 0.5, host.getBlockPos().getY() + 1.0, host.getBlockPos().getZ() + 0.5);
		var menu = new AnalogLevelEmitterMenu(EmitterContent.menu.get(), 1, player.getInventory(), emitter);
		check(helper, menu.lower() == 5000 && menu.upper() == 10_000, "menu bounds " + menu.lower());
		menu.setUpper(20_000);
		check(helper, emitter.upper() == 20_000 && emitter.lower() == 5000, "menu did not set " + emitter.upper());
	}

	private EmitterTests() {
	}
}
