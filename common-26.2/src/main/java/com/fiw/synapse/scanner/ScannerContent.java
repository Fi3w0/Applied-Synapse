package com.fiw.synapse.scanner;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.bus.ImportRefusal;
import com.fiw.synapse.core.scanner.ScannerSettings;
import com.fiw.synapse.grid.GridLink;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.Item;

import appeng.parts.automation.IOBusPart;

/** Registry holders and server settings of the Network Scanner, filled by the loader module. */
public final class ScannerContent {
	public static Supplier<Item> scanner;
	public static Supplier<DataComponentType<GridLink>> link;
	public static Supplier<ScannerSettings> settings = () -> ScannerSettings.DEFAULTS;

	/** Reads the pattern providers of other mods. Each returns null for any other device. */
	public static final List<Function<Object, @Nullable ProviderState>> OTHER_PROVIDERS = new CopyOnWriteArrayList<>();

	/**
	 * Reads the buses of other mods that import but are no AE2 import bus. Each returns what the bus would take,
	 * worked out only when something waits in front of it, or null for a bus it does not know.
	 */
	public static final List<Function<IOBusPart, @Nullable Supplier<ImportRefusal.Spare>>> OTHER_IMPORTS =
			new CopyOnWriteArrayList<>();

	private ScannerContent() {
	}
}
