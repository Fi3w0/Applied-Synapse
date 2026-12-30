package com.fiw.synapse.neoforge.clienttest;

import com.fiw.synapse.AppliedSynapse;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;

/** Every item's tooltip without a world: the game asks for them when it reloads resources in the main menu. */
final class MenuTooltipsScenario implements ClientScenario {
	@Override
	public String name() {
		return "menu_tooltips";
	}

	@Override
	public boolean ownWorld() {
		return false;
	}

	@Override
	public void run(TestClient test) {
		int asked = test.client(() -> (int) BuiltInRegistries.ITEM.stream()
				.filter(item -> BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(AppliedSynapse.MOD_ID))
				.filter(item -> !item.getDefaultInstance().getTooltipLines(Item.TooltipContext.EMPTY, null, TooltipFlag.Default.ADVANCED).isEmpty())
				.count());
		test.check(asked > 30, "only " + asked + " tooltips");
	}
}
