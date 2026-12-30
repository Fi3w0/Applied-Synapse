package com.fiw.synapse.bus;

import java.util.function.Supplier;

import com.fiw.synapse.ItemTagData;
import com.fiw.synapse.core.RuleBusSettings;
import com.mojang.serialization.Codec;

import net.minecraft.world.inventory.MenuType;

import appeng.items.parts.PartItem;

/** Registered objects and settings of the Rule buses. The loader module fills these in. */
public final class BusContent {
	public static Supplier<PartItem<RuleExportBusPart>> exportBus;
	public static Supplier<PartItem<RuleImportBusPart>> importBus;
	public static Supplier<PartItem<RuleStorageBusPart>> storageBus;
	public static Supplier<MenuType<RuleBusMenu>> menu;
	public static final ItemTagData<Boolean> exportedBound = new ItemTagData<>("exported_priority_bound", Codec.BOOL);
	public static FacedNetwork.Factory facedNetwork;
	public static Supplier<RuleBusSettings> settings = () -> RuleBusSettings.DEFAULT;

	private BusContent() {
	}
}
