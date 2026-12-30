package com.fiw.synapse.scanner;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.ItemTagData;
import com.fiw.synapse.bus.ImportRefusal;
import com.fiw.synapse.core.scanner.ScannerSettings;
import com.fiw.synapse.grid.GridLink;

import net.minecraft.world.item.Item;

import appeng.parts.automation.IOBusPart;

/** Registry holders and server settings of the Network Scanner, filled by the loader module. */
public final class ScannerContent {
	public static Supplier<Item> scanner;
	public static final ItemTagData<GridLink> link = ItemTagData.lenient("scanner_link", GridLink.CODEC,
			GridLink.NOWHERE);
	public static Supplier<ScannerSettings> settings = () -> ScannerSettings.DEFAULTS;

	public static final List<Function<Object, @Nullable ProviderState>> OTHER_PROVIDERS = new CopyOnWriteArrayList<>();

	public static final List<Function<IOBusPart, @Nullable Supplier<ImportRefusal.Spare>>> OTHER_IMPORTS =
			new CopyOnWriteArrayList<>();

	private ScannerContent() {
	}
}
