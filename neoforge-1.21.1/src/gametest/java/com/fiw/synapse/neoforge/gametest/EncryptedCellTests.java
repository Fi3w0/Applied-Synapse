package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.DRIVE;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.STATION;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.player;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.station;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.stored;

import java.util.List;

import com.fiw.synapse.encrypted.CellOwner;
import com.fiw.synapse.encrypted.EncryptCellRecipe;
import com.fiw.synapse.encrypted.EncryptedCellItem;
import com.fiw.synapse.encrypted.EncryptedContent;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.level.material.Fluids;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.StorageCells;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.blockentity.storage.IOPortBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.parts.reporting.ItemTerminalPart;

/** The Encrypted Storage Cell opens only on networks guarded by its owner, and never loses what it holds. */
final class EncryptedCellTests {
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);
	private static final AEItemKey GOLD = AEItemKey.of(Items.GOLD_INGOT);

	private EncryptedCellTests() {
	}

	/** In its owner's drive the cell binds to them and its items are on the network. */
	static void opensForOwner(GameTestHelper helper) {
		ServerPlayer owner = player(helper, "Owner");
		ItemTerminalPart terminal = network(helper, sealedWithIron(100));
		station(helper, STATION, owner);
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					ItemStack cell = drive(helper).getInternalInventory().getStackInSlot(1);
					CellOwner bound = cell.get(EncryptedContent.owner.get());
					check(helper, bound != null && bound.id().equals(owner.getUUID()), "bound to " + bound);
					check(helper, stored(helper, terminal, IRON) == 100, "the network sees "
							+ stored(helper, terminal, IRON));
				})
				.thenSucceed();
	}

	/** Bound to someone else, or on a network with no station, the cell shows and gives nothing. */
	static void lockedForOthers(GameTestHelper helper) {
		ServerPlayer owner = player(helper, "Owner");
		ServerPlayer other = player(helper, "Other");
		ItemStack sealed = sealedWithIron(100);
		sealed.set(EncryptedContent.owner.get(), new CellOwner(owner.getUUID(), "Owner"));
		ItemTerminalPart terminal = network(helper, sealed);
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					check(helper, stored(helper, terminal, IRON) == 0, "open without a station");
					station(helper, STATION, other);
				})
				.thenIdle(10)
				.thenExecute(() -> {
					check(helper, stored(helper, terminal, IRON) == 0, "open on another owner's network");
					long taken = SecurityNetwork.grid(helper, terminal).getStorageService().getInventory()
							.extract(IRON, 100, Actionable.MODULATE, IActionSource.empty());
					check(helper, taken == 0, "took " + taken + " from a locked cell");
					ItemStack cell = drive(helper).getInternalInventory().getStackInSlot(1);
					check(helper, cell.get(EncryptedContent.owner.get()).id().equals(owner.getUUID()),
							"the cell changed owner");
					check(helper, ironIn(unsealed(cell)) == 100, "the locked cell lost items");
				})
				.thenSucceed();
	}

	/** What moved while the cell sat in the drive leaves the drive with it: nothing lost or copied. */
	static void keepsChangesWhenPulled(GameTestHelper helper) {
		ServerPlayer owner = player(helper, "Owner");
		ItemTerminalPart terminal = network(helper, sealedWithIron(100));
		station(helper, STATION, owner);
		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					var network = SecurityNetwork.grid(helper, terminal).getStorageService().getInventory();
					long taken = network.extract(IRON, 30, Actionable.MODULATE, IActionSource.empty());
					check(helper, taken == 30, "took " + taken);
					SecurityNetwork.insert(helper, terminal, GOLD, 5);
					ItemStack cell = drive(helper).getInternalInventory().extractItem(1, 1, false);
					ItemStack plain = unsealed(cell);
					check(helper, ironIn(plain) == 70, "the pulled cell holds " + ironIn(plain) + " iron");
					// The other drive slot holds a plain cell, so the gold is in one of the two.
					long gold = stored(helper, terminal, GOLD)
							+ StorageCells.getCellInventory(plain, null).getAvailableStacks().get(GOLD);
					check(helper, gold == 5, "gold after pulling: " + gold);
				})
				.thenIdle(5)
				.thenExecute(() -> check(helper, stored(helper, terminal, IRON) == 0,
						"the network still sees a pulled cell"))
				.thenSucceed();
	}

	/** Sealing keeps every item; only the owner can take the cell back out; the recipe needs both parts. */
	static void sealAndUnseal(GameTestHelper helper) {
		ServerPlayer owner = player(helper, "Owner");
		ServerPlayer other = player(helper, "Other");
		ItemStack plain = cellWithIron(100);
		ItemStack processor = AEItems.ENGINEERING_PROCESSOR.stack();
		var input = CraftingInput.of(2, 1, List.of(plain, processor));
		check(helper, EncryptCellRecipe.INSTANCE.matches(input, helper.getLevel()), "the recipe does not match");
		ItemStack sealed = EncryptCellRecipe.INSTANCE.assemble(input, helper.getLevel().registryAccess());
		check(helper, ironIn(unsealed(sealed)) == 100, "sealing lost items");
		check(helper, !EncryptCellRecipe.INSTANCE.matches(CraftingInput.of(1, 1, List.of(plain)), helper.getLevel()),
				"a cell alone matched");
		check(helper, !EncryptCellRecipe.INSTANCE.matches(CraftingInput.of(2, 1, List.of(sealed, processor)),
				helper.getLevel()), "an encrypted cell was sealed again");

		sealed.set(EncryptedContent.owner.get(), new CellOwner(owner.getUUID(), "Owner"));
		other.setItemInHand(InteractionHand.MAIN_HAND, sealed.copy());
		other.setShiftKeyDown(true);
		sealed.getItem().use(helper.getLevel(), other, InteractionHand.MAIN_HAND);
		check(helper, other.getMainHandItem().getItem() instanceof EncryptedCellItem, "another player unsealed it");

		owner.setItemInHand(InteractionHand.MAIN_HAND, sealed.copy());
		owner.setShiftKeyDown(true);
		sealed.getItem().use(helper.getLevel(), owner, InteractionHand.MAIN_HAND);
		ItemStack back = owner.getMainHandItem();
		check(helper, back.is(AEItems.ITEM_CELL_1K.asItem()) && ironIn(back) == 100, "the owner got " + back);
		helper.succeed();
	}

	/** Fluid cells seal, open for their owner and unseal intact; an IO Port cannot drain a sealed cell. */
	static void fluidCellAndIoPortLocked(GameTestHelper helper) {
		AEFluidKey water = AEFluidKey.of(Fluids.WATER);
		ItemStack plainFluid = AEItems.FLUID_CELL_1K.stack();
		long inserted = StorageCells.getCellInventory(plainFluid, null).insert(water, 4_000, Actionable.MODULATE,
				IActionSource.empty());
		check(helper, inserted == 4_000, "test fluid cell took " + inserted);
		var input = CraftingInput.of(2, 1, List.of(plainFluid, AEItems.ENGINEERING_PROCESSOR.stack()));
		check(helper, EncryptCellRecipe.INSTANCE.matches(input, helper.getLevel()), "fluid cell recipe did not match");
		ItemStack sealedFluid = EncryptCellRecipe.INSTANCE.assemble(input, helper.getLevel().registryAccess());

		ServerPlayer owner = player(helper, "FluidOwner");
		ItemTerminalPart terminal = network(helper, sealedFluid);
		station(helper, STATION, owner);
		BlockPos ioPortPos = SecurityNetwork.CABLE.south();
		helper.setBlock(ioPortPos, AEBlocks.IO_PORT.block());
		ItemStack sealedForPort = sealedWithIron(100);
		sealedForPort.set(EncryptedContent.owner.get(), new CellOwner(owner.getUUID(), "FluidOwner"));

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					var ioPort = IOPortBlockEntity.class.cast(helper.getBlockEntity(ioPortPos));
					check(helper, ioPort.isActive(), "IO Port not active");
					ioPort.getInternalInventory().insertItem(0, sealedForPort, false);
				})
				.thenIdle(40)
				.thenExecute(() -> {
					check(helper, stored(helper, terminal, water) == 4_000,
							"guarded network saw " + stored(helper, terminal, water) + " mB water");
					check(helper, stored(helper, terminal, IRON) == 0,
							"IO Port drained " + stored(helper, terminal, IRON) + " iron from encrypted cell");
					var portInv = IOPortBlockEntity.class.cast(helper.getBlockEntity(ioPortPos)).getInternalInventory();
					ItemStack inPort = portInv.getStackInSlot(0);
					if (inPort.isEmpty()) {
						inPort = portInv.getStackInSlot(6);
					}
					check(helper, inPort.getItem() instanceof EncryptedCellItem && ironIn(unsealed(inPort)) == 100,
							"IO Port altered encrypted cell contents: " + inPort);

					ItemStack pulled = drive(helper).getInternalInventory().extractItem(1, 1, false);
					owner.setItemInHand(InteractionHand.MAIN_HAND, pulled);
					owner.setShiftKeyDown(true);
					pulled.getItem().use(helper.getLevel(), owner, InteractionHand.MAIN_HAND);
					ItemStack back = owner.getMainHandItem();
					check(helper, back.is(AEItems.FLUID_CELL_1K.asItem())
							&& StorageCells.getCellInventory(back, null).getAvailableStacks().get(water) == 4_000,
							"unsealed fluid cell lost water: " + back);
				})
				.thenSucceed();
	}

	static ItemTerminalPart network(GameTestHelper helper, ItemStack sealed) {
		ItemTerminalPart terminal = SecurityNetwork.build(helper, AEParts.TERMINAL.get());
		drive(helper).getInternalInventory().setItemDirect(1, sealed);
		return terminal;
	}

	private static DriveBlockEntity drive(GameTestHelper helper) {
		return DriveBlockEntity.class.cast(helper.getBlockEntity(DRIVE));
	}

	private static ItemStack cellWithIron(long amount) {
		ItemStack cell = AEItems.ITEM_CELL_1K.stack();
		long inserted = StorageCells.getCellInventory(cell, null).insert(IRON, amount, Actionable.MODULATE,
				IActionSource.empty());
		if (inserted != amount) {
			throw new IllegalStateException("the test cell took " + inserted);
		}
		return cell;
	}

	static ItemStack sealedWithIron(long amount) {
		return EncryptedCellItem.seal(cellWithIron(amount));
	}

	private static ItemStack unsealed(ItemStack sealed) {
		return sealed.get(EncryptedContent.sealedCell.get()).create();
	}

	private static long ironIn(ItemStack cell) {
		return StorageCells.getCellInventory(cell, null).getAvailableStacks().get(IRON);
	}
}
