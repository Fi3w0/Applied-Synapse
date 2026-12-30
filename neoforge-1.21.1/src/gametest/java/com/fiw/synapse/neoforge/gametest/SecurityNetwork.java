package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;

import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.security.SecurityContent;
import com.fiw.synapse.security.SecurityStationBlockEntity;

import com.mojang.authlib.GameProfile;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;

import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import appeng.api.networking.IGrid;
import appeng.api.parts.IPart;
import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEKey;
import appeng.api.util.AEColor;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;

/**
 * A small network for the security tests: creative energy, a drive with a 64k cell, a cable at
 * {@link #CABLE} carrying a part on its north side, and optionally a Security Station east of it.
 */
final class SecurityNetwork {
	static final BlockPos ENERGY = new BlockPos(0, 1, 1);
	static final BlockPos DRIVE = new BlockPos(1, 1, 1);
	static final BlockPos CABLE = new BlockPos(2, 1, 1);
	static final BlockPos STATION = new BlockPos(3, 1, 1);
	static final int BOOT_TICKS = 40;

	private SecurityNetwork() {
	}

	/** A player who is not an operator, for owners, trusted players and strangers. */
	static FakePlayer player(GameTestHelper helper, String name) {
		return FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), name));
	}

	/** The network without a station; the part is placed by nobody, like one placed before the station. */
	static <T extends IPart> T build(GameTestHelper helper, IPartItem<T> partItem) {
		return build(helper, partItem, null);
	}

	static <T extends IPart> T build(GameTestHelper helper, IPartItem<T> partItem, @Nullable Player placer) {
		helper.setBlock(ENERGY, AEBlocks.CREATIVE_ENERGY_CELL.block());
		helper.setBlock(DRIVE, AEBlocks.DRIVE.block());
		DriveBlockEntity.class.cast(helper.getBlockEntity(DRIVE)).getInternalInventory()
				.setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		BlockPos cable = helper.absolutePos(CABLE);
		PartHelper.setPart(helper.getLevel(), cable, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		T part = PartHelper.setPart(helper.getLevel(), cable, Direction.NORTH, placer, partItem);
		check(helper, part != null, "the part was not placed");
		return part;
	}

	/** Places a station east of the cable, owned by the given player, as a player placing it would. */
	static SecurityStationBlockEntity station(GameTestHelper helper, BlockPos pos, Player owner) {
		helper.setBlock(pos, SecurityContent.block.get());
		SecurityStationBlockEntity station = SecurityStationBlockEntity.class.cast(helper.getBlockEntity(pos));
		station.placedBy(owner);
		return station;
	}

	/** A cable placed by a player at a spot next to the network. */
	static IPart cable(GameTestHelper helper, BlockPos pos, Player placer) {
		var part = PartHelper.setPart(helper.getLevel(), helper.absolutePos(pos), null, placer,
				AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		check(helper, part != null, "the cable was not placed");
		return part;
	}

	static IGrid grid(GameTestHelper helper, IPart part) {
		return AutomationNetwork.grid(helper, part);
	}

	static void insert(GameTestHelper helper, IPart part, AEKey key, long amount) {
		BusNetwork.insert(helper, part, key, amount);
	}

	static long stored(GameTestHelper helper, IPart part, AEKey key) {
		return BusNetwork.stored(helper, part, key);
	}
}
