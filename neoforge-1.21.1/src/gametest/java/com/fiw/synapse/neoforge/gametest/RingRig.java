package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import com.fiw.synapse.ring.MeRingItem;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.ring.RingService;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import appeng.api.config.Actionable;
import appeng.api.features.GridLinkables;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.networking.WirelessAccessPointBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;

/**
 * A small real network for ring tests: creative energy, a drive with a 64k cell, and an ME
 * Wireless Access Point on top of the energy cell (16 blocks of range).
 */
final class RingRig {
	static final BlockPos CELL = new BlockPos(1, 1, 1);
	static final BlockPos ACCESS_POINT = new BlockPos(1, 2, 1);
	static final BlockPos DRIVE = new BlockPos(2, 1, 1);
	static final int BOOT_TICKS = 40;

	final GameTestHelper helper;

	private RingRig(GameTestHelper helper) {
		this.helper = helper;
	}

	static RingRig build(GameTestHelper helper) {
		helper.setBlock(CELL, AEBlocks.CREATIVE_ENERGY_CELL.block());
		BlockState accessPoint = AEBlocks.WIRELESS_ACCESS_POINT.block().defaultBlockState();
		if (accessPoint.hasProperty(BlockStateProperties.FACING)) {
			accessPoint = accessPoint.setValue(BlockStateProperties.FACING, Direction.UP);
		}
		helper.setBlock(ACCESS_POINT, accessPoint);
		helper.setBlock(DRIVE, AEBlocks.DRIVE.block());
		DriveBlockEntity.class.cast(helper.getBlockEntity(DRIVE)).getInternalInventory()
				.setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		return new RingRig(helper);
	}

	IGrid grid() {
		var accessPoint = WirelessAccessPointBlockEntity.class.cast(helper.getBlockEntity(ACCESS_POINT));
		check(helper, accessPoint.isActive(), "the access point is not active");
		return accessPoint.getGrid();
	}

	void insert(Item item, long amount) {
		insert(AEItemKey.of(item), amount);
	}

	void insert(AEItemKey key, long amount) {
		long done = grid().getStorageService().getInventory().insert(key, amount, Actionable.MODULATE,
				IActionSource.empty());
		check(helper, done == amount, "inserted " + done + " of " + key);
	}

	long stored(Item item) {
		return stored(AEItemKey.of(item));
	}

	long stored(AEItemKey key) {
		return grid().getStorageService().getInventory().getAvailableStacks().get(key);
	}

	/** A charged ring linked to the rig's access point, with the given cards. */
	ItemStack ring(Item... cards) {
		ItemStack ring = new ItemStack(RingContent.ring.get());
		GridLinkables.get(ring.getItem()).link(ring,
				GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(ACCESS_POINT)));
		var upgrades = MeRingItem.cards(ring);
		for (Item card : cards) {
			ItemStack left = upgrades.addItems(new ItemStack(card));
			check(helper, left.isEmpty(), "the ring did not take " + card);
		}
		((MeRingItem) ring.getItem()).injectAEPower(ring, Double.MAX_VALUE, Actionable.MODULATE);
		return ring;
	}

	static Item card(RingCard card) {
		return RingContent.card(card);
	}

	/** A survival player next to the access point, wearing the ring in the ring slot. */
	Player wearer(ItemStack ring) {
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		BlockPos at = helper.absolutePos(new BlockPos(3, 1, 3));
		player.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		RingContent.slot.set(player, ring);
		return player;
	}

	/** As if a totem in the offhand had just saved the player. */
	static void totemUsed(Player player) {
		RingService.totemUsed(player, InteractionHand.OFF_HAND);
	}

	static double energy(ItemStack ring) {
		return ((MeRingItem) ring.getItem()).getAECurrentPower(ring);
	}

	static ItemStack worn(Player player) {
		return RingContent.slot.get(player);
	}
}
