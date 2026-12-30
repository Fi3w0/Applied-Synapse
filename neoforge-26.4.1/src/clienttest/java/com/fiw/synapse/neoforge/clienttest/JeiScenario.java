package com.fiw.synapse.neoforge.clienttest;

import com.fiw.synapse.client.StockKeeperScreen;
import com.fiw.synapse.encrypted.EncryptedCellItem;
import com.fiw.synapse.ring.RingContent;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import com.mojang.blaze3d.platform.InputConstants;

import net.neoforged.fml.ModList;

import appeng.api.stacks.AEItemKey;
import appeng.core.definitions.AEItems;

/** Next to JEI: it knows how an encrypted cell is made, and its items can be dropped on a rule. */
final class JeiScenario implements ClientScenario {
	@Override
	public String name() {
		return "jei";
	}

	/** Needs {@code CLIENTTEST_ARGS=-Paddons=jei,mezzconfig}. */
	@Override
	public boolean inAll() {
		return false;
	}

	@Override
	public void run(TestClient test) {
		test.check(ModList.get().isLoaded("jei"), "run with CLIENTTEST_ARGS=-Paddons=jei,mezzconfig");
		test.waitClient("JEI", JeiView::ready);
		dropOnARule(test);

		long rings = test.client(() -> JeiView.listed(RingContent.ring.get()));
		test.check(rings == 2, "JEI lists " + rings + " rings, not an empty and a charged one");
		ItemStack cell = AEItems.FLUID_CELL_16K.stack();
		long making = test.client(() -> JeiView.making(EncryptedCellItem.seal(cell)));
		test.check(making == 1, making + " recipes for an encrypted 16k fluid cell");
		long using = test.client(() -> JeiView.using(cell));
		test.check(using >= 1, "no recipe seals a 16k fluid cell");
		test.client(() -> JeiView.showMaking(EncryptedCellItem.seal(cell)));
		test.waitTicks(10);
		test.screenshot("encrypted_cell");
		test.input.key(InputConstants.KEY_ESCAPE);
	}

	private static void dropOnARule(TestClient test) {
		test.onServer(StockKeeperScenario::build);
		test.waitServer("the keeper on the network", server -> StockKeeperScenario.keeper(server).node().isActive());
		test.input.click(TestInput.RIGHT);
		test.waitClient("the Stock Keeper screen", () -> test.minecraft.gui.screen() instanceof StockKeeperScreen);
		test.waitTicks(10);
		int slots = test.client(() -> JeiView.drop(test.minecraft.gui.screen(), new ItemStack(Items.GOLD_INGOT)));
		test.check(slots == 9, "JEI can drop on " + slots + " slots");
		test.waitServer("a rule for gold", server -> AEItemKey.of(Items.GOLD_INGOT)
				.equals(StockKeeperScenario.keeper(server).rules().key(0)));
		test.input.move(1, 1);
		test.waitTicks(10);
		test.screenshot("rule");
		test.input.key(InputConstants.KEY_ESCAPE);
		test.waitClient("the screen to close", () -> test.minecraft.gui.screen() == null);
	}
}
