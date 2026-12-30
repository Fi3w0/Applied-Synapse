package com.fiw.synapse.neoforge.clienttest;

import java.util.Set;
import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;

import appeng.api.parts.IPart;
import appeng.api.parts.IPartHost;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.util.AEColor;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;

/**
 * A small powered network for part scenarios: creative energy cell, drive with a cell, one
 * glass cable with the part on its south face, and the player two blocks south looking at it.
 */
final class PartRig {
	static final BlockPos CABLE = new BlockPos(0, 100, 0);

	static void build(MinecraftServer server, Supplier<? extends Item> part) {
		ServerLevel level = server.overworld();
		for (BlockPos pos : BlockPos.betweenClosed(CABLE.offset(-3, -1, -2), CABLE.offset(3, -1, 4))) {
			level.setBlockAndUpdate(pos, Blocks.SMOOTH_STONE.defaultBlockState());
		}
		level.setBlockAndUpdate(CABLE.west(2), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
		level.setBlockAndUpdate(CABLE.west(), AEBlocks.DRIVE.block().defaultBlockState());
		if (level.getBlockEntity(CABLE.west()) instanceof DriveBlockEntity drive) {
			drive.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
		}
		PartHelper.setPart(level, CABLE, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		PartHelper.setPart(level, CABLE, Direction.SOUTH, null, (IPartItem<?>) part.get());
		lookAt(server, 35.0F);
	}

	/** The same network with another part, or with a part where a block of ours stood. */
	static void swap(TestClient test, Supplier<? extends Item> part) {
		test.onServer(server -> {
			server.overworld().setBlockAndUpdate(CABLE, Blocks.AIR.defaultBlockState());
			build(server, part);
		});
		test.waitServer("the part on the network", server -> part(server) != null
				&& part(server).getGridNode() != null && part(server).getGridNode().isActive());
	}

	/** A card in the main hand, with nothing but air in front of it. */
	static void hold(MinecraftServer server, ItemStack card) {
		lookAt(server, -60.0F);
		player(server).getInventory().setSelectedSlot(0);
		player(server).getInventory().setItem(0, card);
	}

	/** Two blocks south of the cable, facing north; 35 degrees down hits the part's middle. */
	static void lookAt(MinecraftServer server, float pitch) {
		player(server).teleportTo(server.overworld(), CABLE.getX() + 0.5, CABLE.getY(), CABLE.getZ() + 2.5,
				Set.of(), 180.0F, pitch, true);
	}

	static IPart part(MinecraftServer server) {
		if (server.overworld().getBlockEntity(CABLE) instanceof IPartHost host) {
			return host.getPart(Direction.SOUTH);
		}
		return null;
	}

	static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private PartRig() {
	}
}
