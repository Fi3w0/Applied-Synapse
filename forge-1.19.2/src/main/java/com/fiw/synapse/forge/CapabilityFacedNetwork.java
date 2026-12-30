package com.fiw.synapse.forge;

import appeng.api.networking.security.IActionSource;
import appeng.api.storage.IStorageMonitorableAccessor;
import java.lang.ref.WeakReference;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.bus.FacedNetwork;

import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;

import appeng.api.storage.MEStorage;
import appeng.capabilities.Capabilities;
import appeng.parts.AEBasePart;
import appeng.parts.PartAdjacentApi;

/**
 * {@link FacedNetwork} on AE2's ME storage capability. Forge tells when an inventory that was handed out is no
 * longer good. It does not tell when a block gets one: such a block updates its neighbours, as AE2's own
 * storage bus expects too.
 */
final class CapabilityFacedNetwork implements FacedNetwork {
	private static final List<Capability<?>> INVENTORIES = List.of(ForgeCapabilities.ITEM_HANDLER,
			ForgeCapabilities.FLUID_HANDLER);

	/** Held by the faced block for as long as it stands, so it must not hold the part. */
	private static final class Watch {
		private final WeakReference<CapabilityFacedNetwork> bus;

		private Watch(CapabilityFacedNetwork bus) {
			this.bus = new WeakReference<>(bus);
		}

		private void gone() {
			CapabilityFacedNetwork faced = bus.get();
			if (faced != null && faced.watch == this) {
				faced.watch = null;
				faced.changed.run();
			}
		}
	}

	private final AEBasePart part;
	private final Runnable changed;
	private final PartAdjacentApi<IStorageMonitorableAccessor> storage;
	private final IActionSource source;
	@Nullable
	private MEStorage found;
	@Nullable
	private Watch watch;

	CapabilityFacedNetwork(AEBasePart part, Runnable changed) {
		this.part = part;
		this.changed = changed;
		this.storage = new PartAdjacentApi<>(part, Capabilities.STORAGE_MONITORABLE_ACCESSOR);
		this.source = IActionSource.ofMachine(part);
	}

	@Override
	public MEStorage find() {
		found = network();
		watchInventories();
		return found;
	}

	@Override
	public boolean isAnother() {
		return network() != found;
	}

	@Override
	public void watch() {
		watch = null;
	}

	@Nullable
	private MEStorage network() {
		IStorageMonitorableAccessor faced = storage.find();
		return faced == null ? null : faced.getInventory(source);
	}

	private void watchInventories() {
		if (watch != null) {
			return;
		}
		BlockEntity faced = part.getLevel().getBlockEntity(part.getBlockEntity().getBlockPos().relative(part.getSide()));
		if (faced == null) {
			return;
		}
		for (Capability<?> kind : INVENTORIES) {
			LazyOptional<?> inventory = faced.getCapability(kind, part.getSide().getOpposite());
			if (inventory.isPresent()) {
				if (watch == null) {
					watch = new Watch(this);
				}
				Watch mine = watch;
				inventory.addListener(gone -> mine.gone());
			}
		}
	}
}
