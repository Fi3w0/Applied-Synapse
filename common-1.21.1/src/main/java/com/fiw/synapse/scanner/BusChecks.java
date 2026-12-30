package com.fiw.synapse.scanner;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.bus.ExternalTarget;
import com.fiw.synapse.bus.ImportRefusal;
import com.fiw.synapse.bus.RuleIOBusPart;
import com.fiw.synapse.bus.RuleImportBusPart;
import com.fiw.synapse.bus.ScratchCounter;
import com.fiw.synapse.core.scanner.ProblemKind;
import com.fiw.synapse.core.scanner.ScannerSettings;
import com.fiw.synapse.scanner.Devices.Device;
import com.fiw.synapse.tooltip.TimeText;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

import appeng.api.config.Settings;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.core.definitions.AEItems;
import appeng.parts.AEBasePart;
import appeng.parts.automation.IOBusPart;
import appeng.parts.automation.ImportBusPart;
import appeng.util.Platform;
import appeng.util.prioritylist.IPartitionList;

/**
 * Stuck buses: a Rule bus holding items it could not deliver, and an import bus (AE2's, ours or an add-on's)
 * whose network takes none of what waits in front of it. An export bus facing a full inventory
 * is not a problem: keeping a machine or chest full is its normal state.
 */
public final class BusChecks {
	/**
	 * Import buses looked at again in one scan, those longest ago first. Each look tries every slot of the
	 * inventory in front, so hundreds of buses at once would hold up the tick. The rest keep their last answer.
	 */
	public static final int LOOKS = 32;
	private static long partitionBuilds;

	/** Number of AE2 ImportBus partition lists built during scans (for tests and diagnostics). */
	public static long partitionBuildCount() {
		return partitionBuilds;
	}

	private record Stuck(Component name, @Nullable AEKey refused) {
	}

	/** @param wishes what an AE2-style bus takes, made only when something waits; null for a Rule Import Bus */
	private record Waiting(Device device, IGridNode node, AEBasePart bus, @Nullable Supplier<ImportRefusal.Spare> wishes,
			ImportLook look) {
	}

	/** What the scanner keeps of one import bus between scans. */
	static final class ImportLook {
		/** The inventory an AE2 bus faces, with AE2's capability caches. */
		private final ExternalTarget target = new ExternalTarget();
		private long scan;
		@Nullable
		private AEKey refused;
	}

	private final NetworkRecord record;
	private final AskedOnce network;
	private final Map<Device, Stuck> stuck = new HashMap<>();
	private final List<Waiting> imports = new ArrayList<>();
	private final ScratchCounter scratch = new ScratchCounter();

	BusChecks(NetworkRecord record, IGrid grid) {
		this.record = record;
		this.network = new AskedOnce(grid.getStorageService().getInventory());
	}

	void check(GlobalPos pos, IGridNode node, Object owner) {
		if (owner instanceof RuleIOBusPart bus && bus.isHoldingBack()) {
			stuck.put(Device.of(pos, bus), new Stuck(Devices.name(node), null));
			return;
		}
		if (owner instanceof RuleImportBusPart bus) {
			waiting(pos, node, bus, null);
		} else if (owner instanceof IOBusPart bus) {
			var wishes = bus instanceof ImportBusPart importer ? wishes(importer) : wishesOfOthers(bus);
			if (wishes != null) {
				waiting(pos, node, bus, wishes);
			}
		}
	}

	private void waiting(GlobalPos pos, IGridNode node, AEBasePart bus, @Nullable Supplier<ImportRefusal.Spare> wishes) {
		imports.add(new Waiting(Device.of(pos, bus), node, bus, wishes,
				record.imports.computeIfAbsent(bus, unused -> new ImportLook())));
	}

	@Nullable
	private static Supplier<ImportRefusal.Spare> wishesOfOthers(IOBusPart bus) {
		for (var other : ScannerContent.OTHER_IMPORTS) {
			var wishes = other.apply(bus);
			if (wishes != null) {
				return wishes;
			}
		}
		return null;
	}

	/** New buses are all looked at, and after a longer pause more of the others, so no answer gets too old. */
	private void lookAtImports(long elapsed) {
		long scan = ++record.importScans;
		imports.sort(Comparator.comparingLong(waiting -> waiting.look().scan));
		long left = Math.max(LOOKS, LOOKS * elapsed / ScannerSettings.DEFAULT_SCAN_TICKS);
		for (Waiting waiting : imports) {
			ImportLook look = waiting.look();
			if (look.scan == 0 || left-- > 0) {
				look.scan = scan;
				look.refused = waiting.bus() instanceof RuleImportBusPart rule ? rule.refusedByNetwork(network)
						: refused((IOBusPart) waiting.bus(), waiting.wishes(), look.target);
			}
			if (look.refused != null && waiting.node().isActive()) {
				stuck.put(waiting.device(), new Stuck(Devices.name(waiting.node()), look.refused));
			}
		}
	}

	/** Adds the buses that have been stuck for at least the stuck time. */
	void finish(long elapsed, long stuckTicks, List<Problem> out) {
		lookAtImports(elapsed);
		record.stuckBuses.update(stuck.keySet(), elapsed);
		stuck.forEach((device, bus) -> {
			long held = record.stuckBuses.held(device);
			if (held >= stuckTicks) {
				out.add(new Problem(device.pos().dimension(), Devices.box(ProblemKind.BUS_STUCK, device.pos()), bus.name(),
						bus.refused() == null
								? Component.translatable("scanner.applied_synapse.detail.for_seconds", TimeText.ofTicks(held))
								: Component.translatable("scanner.applied_synapse.detail.import_refused",
										bus.refused().getDisplayName(), TimeText.ofTicks(held))));
			}
		});
	}

	@Nullable
	private AEKey refused(IOBusPart bus, Supplier<ImportRefusal.Spare> wishes, ExternalTarget target) {
		if (!bus.getMainNode().isActive() || !(bus.getLevel() instanceof ServerLevel level) || pausedByRedstone(bus)) {
			return null;
		}
		BlockPos host = bus.getBlockEntity().getBlockPos();
		if (!Platform.areBlockEntitiesTicking(level, host.relative(bus.getSide()))) {
			return null;
		}
		var sources = target.open(level, host, bus.getSide(), true);
		if (sources.isEmpty()) {
			return null;
		}
		return ImportRefusal.find(sources.values(), network, wishes, IActionSource.ofMachine(bus), scratch);
	}

	private static Supplier<ImportRefusal.Spare> wishes(ImportBusPart bus) {
		return () -> {
			partitionBuilds++;
			IPartitionList wanted = listed(bus);
			boolean inverted = bus.isUpgradedWith(AEItems.INVERTER_CARD);
			var types = bus.getKeyTypeSelection();
			return (key, present) -> types.isEnabled(key.getType())
					&& (wanted.isEmpty() || wanted.isListed(key)) != inverted ? present : 0;
		};
	}

	/** What is on a bus's filter, with its Fuzzy Card. */
	public static IPartitionList listed(IOBusPart bus) {
		var filter = IPartitionList.builder();
		filter.addAll(bus.getConfig().keySet());
		if (bus.isUpgradedWith(AEItems.FUZZY_CARD)) {
			filter.fuzzyMode(bus.getConfigManager().getSetting(Settings.FUZZY_MODE));
		}
		return filter.build();
	}

	/** AE2 keeps this to itself: with a Redstone Card the bus works only on the chosen signal. */
	private static boolean pausedByRedstone(IOBusPart bus) {
		if (!bus.isUpgradedWith(AEItems.REDSTONE_CARD)) {
			return false;
		}
		return switch (bus.getRSMode()) {
			case IGNORE -> false;
			case HIGH_SIGNAL -> !bus.getHost().hasRedstone();
			case LOW_SIGNAL -> bus.getHost().hasRedstone();
			case SIGNAL_PULSE -> true;
		};
	}
}
