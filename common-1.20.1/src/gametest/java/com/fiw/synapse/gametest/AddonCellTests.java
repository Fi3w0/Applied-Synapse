package com.fiw.synapse.gametest;

import static com.fiw.synapse.gametest.AutomationNetwork.check;
import static com.fiw.synapse.gametest.SecurityNetwork.BOOT_TICKS;
import static com.fiw.synapse.gametest.SecurityNetwork.DRIVE;
import static com.fiw.synapse.gametest.SecurityNetwork.STATION;
import static com.fiw.synapse.gametest.SecurityNetwork.stored;

import java.util.List;

import com.fiw.synapse.encrypted.EncryptedContent;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.StorageCells;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEItems;

/** Add-on cells that keep their items their own way, some outside the item, sealed in an Encrypted Storage Cell. */
final class AddonCellTests {
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);

	/** Sealed with some iron in it (or none), used in a drive, pulled, put back and unsealed: every item is there. */
	static void sealedCellKeepsItems(GameTestHelper helper, String cellId, long before) {
		var item = BuiltInRegistries.ITEM.getOptional(new ResourceLocation(cellId));
		check(helper, item.isPresent(), "there is no " + cellId);
		ItemStack plain = new ItemStack(item.get());
		if (before > 0) {
			long took = StorageCells.getCellInventory(plain, null).insert(IRON, before, Actionable.MODULATE,
					IActionSource.empty());
			check(helper, took == before, "the plain cell took " + took);
		}
		var input = TestCompat.grid(2, 1, List.of(plain, AEItems.ENGINEERING_PROCESSOR.stack()));
		check(helper, EncryptedCellTests.RECIPE.matches(input, helper.getLevel()), "the recipe does not take " + cellId);

		var terminal = EncryptedCellTests.network(helper, EncryptedCellTests.RECIPE.assemble(input, helper.getLevel().registryAccess()));
		station(helper);
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					check(helper, stored(helper, terminal, IRON) == before, "before: " + stored(helper, terminal, IRON));
					// Out with the plain cell, so the iron can only go into the sealed one.
					drive(helper).getInternalInventory().setItemDirect(0, ItemStack.EMPTY);
				})
				.thenIdle(5)
				.thenExecute(() -> SecurityNetwork.insert(helper, terminal, IRON, 50))
				.thenExecute(() -> {
					ItemStack pulled = drive(helper).getInternalInventory().extractItem(1, 1, false);
					check(helper, inside(pulled) == before + 50, "pulled with " + inside(pulled));
					drive(helper).getInternalInventory().setItemDirect(2, pulled.copy());
				})
				.thenIdle(5)
				.thenExecute(() -> {
					check(helper, stored(helper, terminal, IRON) == before + 50, "put back: "
							+ stored(helper, terminal, IRON));
					long taken = SecurityNetwork.grid(helper, terminal).getStorageService().getInventory()
							.extract(IRON, 20, Actionable.MODULATE, IActionSource.empty());
					check(helper, taken == 20, "took " + taken);
					ItemStack pulled = drive(helper).getInternalInventory().extractItem(2, 1, false);
					check(helper, inside(pulled) == before + 30, "unsealed with " + inside(pulled));
				})
				.thenSucceed();
	}

	private static void station(GameTestHelper helper) {
		SecurityNetwork.station(helper, STATION, SecurityNetwork.player(helper, "CellOwner"));
	}

	private static DriveBlockEntity drive(GameTestHelper helper) {
		return DriveBlockEntity.class.cast(TestCompat.at(helper, DRIVE));
	}

	private static long inside(ItemStack sealed) {
		ItemStack cell = EncryptedContent.sealedCell.get(sealed).create();
		return StorageCells.getCellInventory(cell, null).getAvailableStacks().get(IRON);
	}

	private AddonCellTests() {
	}
}
