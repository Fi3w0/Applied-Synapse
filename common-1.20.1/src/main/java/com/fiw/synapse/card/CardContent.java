package com.fiw.synapse.card;

import java.util.function.Supplier;

import com.fiw.synapse.ItemTagData;
import com.fiw.synapse.codec.LenientCodecs;
import com.fiw.synapse.core.RuleBusSettings;

import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;

/** Registered objects of the Regulator Card. The loader module fills these in. */
public final class CardContent {
	public static Supplier<Item> regulator;
	public static Supplier<MenuType<RegulatorMenu>> regulatorMenu;
	/** The same screen for a card installed in a Rule bus. */
	public static Supplier<MenuType<RegulatorMenu>> busRegulatorMenu;
	public static final ItemTagData<Integer> regulatorLimit = ItemTagData.lenient("regulator_limit",
			LenientCodecs.clampedInt(0, RegulatorCardItem.MAX_LIMIT), RuleBusSettings.DEFAULT.regulatorDefault());

	private CardContent() {
	}
}
