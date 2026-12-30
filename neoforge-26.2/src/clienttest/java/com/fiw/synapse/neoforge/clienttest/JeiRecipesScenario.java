package com.fiw.synapse.neoforge.clienttest;

import java.util.List;

import com.fiw.synapse.AppliedSynapse;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

import net.neoforged.fml.ModList;

/** A picture of every crafting recipe of this mod as JEI shows it, to look at the costs side by side. */
final class JeiRecipesScenario implements ClientScenario {
	@Override
	public String name() {
		return "jei_recipes";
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
		List<ItemStack> crafted = test.client(() -> BuiltInRegistries.ITEM.stream()
				.filter(item -> BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(AppliedSynapse.MOD_ID))
				.map(ItemStack::new).filter(stack -> JeiView.making(stack) > 0).toList());
		test.check(crafted.size() >= 30, "JEI shows only " + crafted.size() + " of our recipes");
		test.input.move(1, 1);
		for (ItemStack stack : crafted) {
			test.client(() -> JeiView.showMaking(stack));
			test.waitTicks(4);
			test.screenshot(BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath());
		}
		test.client(() -> test.minecraft.gui.setScreen(null));
	}
}
