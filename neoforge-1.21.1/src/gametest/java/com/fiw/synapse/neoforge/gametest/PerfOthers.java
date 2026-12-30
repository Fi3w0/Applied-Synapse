package com.fiw.synapse.neoforge.gametest;

import java.util.List;

import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.community.CommunityTerminalMenu;
import com.fiw.synapse.core.security.LogEntry;
import com.fiw.synapse.crafting.CraftingWatchdogPart;
import com.fiw.synapse.crafting.WatchdogContent;
import com.fiw.synapse.encrypted.CellOwner;
import com.fiw.synapse.encrypted.EncryptCellRecipe;
import com.fiw.synapse.encrypted.EncryptedContent;
import com.fiw.synapse.holo.HoloTerminalBlockEntity;
import com.fiw.synapse.ring.AimReader;
import com.fiw.synapse.security.GuardRules;
import com.fiw.synapse.security.MenuGuard;
import com.fiw.synapse.security.StationMenu;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.IPart;
import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageCells;
import appeng.api.util.AEColor;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.menu.me.common.MEStorageMenu;
import appeng.parts.reporting.ItemTerminalPart;

/** The rows of the performance report for terminals, cells, guards and the crosshair, next to AE2's own where it has one. */
final class PerfOthers {
	private static final BlockPos DRIVE = new BlockPos(6, 1, 1);

	/** Places what these rows need; the devices are online some ticks later. */
	static void place(PerfBase base) {
		part(base, 10, AEParts.TERMINAL.get());
		part(base, 12, (IPartItem<?>) WatchdogContent.item.get());
		ItemStack plain = AEItems.ITEM_CELL_64K.stack();
		fill(StorageCells.getCellInventory(plain, null));
		ItemStack sealed = EncryptCellRecipe.INSTANCE.assemble(CraftingInput.of(2, 1,
				List.of(plain, AEItems.ENGINEERING_PROCESSOR.stack())), base.helper.getLevel().registryAccess());
		sealed.set(EncryptedContent.owner.get(), new CellOwner(base.station.trust().owner(), "PerfOwner"));
		var cells = drive(base).getInternalInventory();
		cells.setItemDirect(8, sealed);
		cells.setItemDirect(9, plain);
	}

	static void report(PerfBase base, ServerPlayer owner, PerfMeter meter) {
		var terminal = (ItemTerminalPart) at(base, 10);
		var plain = new MEStorageMenu(MEStorageMenu.TYPE, 1, owner.getInventory(), terminal);
		meter.measure("AE2 terminal, one tick", plain::broadcastChanges);
		var community = new CommunityTerminalMenu(
				(MenuType<CommunityTerminalMenu>) CommunityContent.menu.get(), 2,
				owner.getInventory(), base.community);
		meter.measure("community terminal, one tick", community::broadcastChanges);
		var holo = HoloTerminalBlockEntity.class.cast(base.helper.getBlockEntity(new BlockPos(10, 1, 1)));
		var held = new MEStorageMenu(MEStorageMenu.TYPE, 3, owner.getInventory(), holo);
		meter.measure("holo terminal screen, one tick", held::broadcastChanges);
		meter.measure("security, an open screen in a tick",
				() -> check(MenuGuard.mayOpen(owner, plain) && MenuGuard.onUsableDevice(owner, plain)));
		BlockPos chest = base.helper.absolutePos(new BlockPos(-1, 1, 2));
		meter.measure("security, a block placed beside", () -> check(GuardRules.mayPlaceAt(owner, owner.level(), chest)));
		cells(base, meter);
		var watchdog = (CraftingWatchdogPart) at(base, 12);
		meter.measure("crafting watchdog, nothing crafting",
				() -> watchdog.tickingRequest(watchdog.getGridNode(), 20));
		aim(base, owner, meter);
		var station = (StationMenu) base.station.createMenu(4, owner.getInventory(), owner);
		int[] at = new int[1];
		meter.measure("security log, a line", () -> base.station.record(LogEntry.move(at[0]++ * 60_000L,
				owner.getUUID(), "Visitor", LogEntry.Action.TAKE, AEItemKey.of(Items.IRON_INGOT), 1)));
		meter.measure("station screen, one tick", station::broadcastChanges);
	}

	private static void cells(PerfBase base, PerfMeter meter) {
		var source = IActionSource.empty();
		MEStorage sealed = drive(base).getOriginalCellInventory(8);
		MEStorage plain = drive(base).getOriginalCellInventory(9);
		AEItemKey key = AEItemKey.of(Items.STONE);
		check(sealed.extract(key, 1, Actionable.SIMULATE, source) == 1);
		meter.measure("encrypted cell, extract", () -> sealed.extract(key, 64, Actionable.SIMULATE, source));
		meter.measure("AE2 cell, extract", () -> plain.extract(key, 64, Actionable.SIMULATE, source));
		meter.measure("encrypted cell, list", sealed::getAvailableStacks);
		meter.measure("AE2 cell, list", plain::getAvailableStacks);
	}

	private static void aim(PerfBase base, ServerPlayer owner, PerfMeter meter) {
		var before = owner.position();
		BlockPos target = base.helper.absolutePos(new BlockPos(5, 1, 0));
		owner.setPos(target.getX() + 0.5, target.getY() + 1.3, target.getZ() + 0.3);
		owner.lookAt(EntityAnchorArgument.Anchor.EYES, target.getCenter());
		owner.setYHeadRot(owner.getYRot());
		meter.measure("crosshair at a cable", () -> AimReader.read(owner, base.grid()));
		owner.setPos(before);
	}

	private static void fill(MEStorage cell) {
		for (int i = 1; i <= 60; i++) {
			cell.insert(AEItemKey.of(BuiltInRegistries.ITEM.byId(i)), 1000, Actionable.MODULATE, IActionSource.empty());
		}
	}

	private static DriveBlockEntity drive(PerfBase base) {
		return DriveBlockEntity.class.cast(base.helper.getBlockEntity(DRIVE));
	}

	private static void part(PerfBase base, int z, IPartItem<?> item) {
		PartHelper.setPart(base.helper.getLevel(), base.helper.absolutePos(new BlockPos(0, 1, z)), Direction.WEST, null, item);
	}

	private static IPart at(PerfBase base, int z) {
		return PartHelper.getPart(base.helper.getLevel(), base.helper.absolutePos(new BlockPos(0, 1, z)), Direction.WEST);
	}

	private static void check(boolean good) {
		if (!good) {
			throw new IllegalStateException("the base of the report is not what it should be");
		}
	}

	private PerfOthers() {
	}
}
