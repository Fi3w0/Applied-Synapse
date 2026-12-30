package com.fiw.synapse.neoforge.clienttest;

import java.util.List;
import java.util.Set;

import com.fiw.synapse.anchor.AnchorContent;
import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.card.CardContent;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.filter.FilterContent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;

import appeng.api.parts.IPartHost;
import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.util.AEColor;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEParts;

/**
 * The textured parts on powered cables (Rule Import, Export and Storage Bus, Harvesting Plane)
 * and every textured item in the hotbar, for a screenshot. Fails if a part was not placed.
 */
final class PartLooksScenario implements ClientScenario {
	private static final BlockPos FIRST = new BlockPos(0, 101, 0);

	@Override
	public String name() {
		return "part_looks";
	}

	@Override
	public void run(TestClient test) {
		test.onServer(PartLooksScenario::build);
		test.waitServer("four powered parts", server -> {
			for (int i = 0; i < 4; i++) {
				if (!(server.overworld().getBlockEntity(FIRST.east(i)) instanceof IPartHost host)) {
					return false;
				}
				var part = host.getPart(Direction.SOUTH);
				var node = part == null ? null : part.getGridNode();
				if (node == null || !node.isActive()) {
					return false;
				}
			}
			return true;
		});
		test.waitTicks(40);
		test.input.move(1, 1);
		test.screenshot("world");
	}

	private static void build(MinecraftServer server) {
		var level = server.overworld();
		for (BlockPos pos : BlockPos.betweenClosed(FIRST.offset(-3, -2, -2), FIRST.offset(6, -2, 5))) {
			level.setBlockAndUpdate(pos, Blocks.SMOOTH_STONE.defaultBlockState());
		}
		level.setBlockAndUpdate(FIRST.west(), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
		List<IPartItem<?>> parts = List.of(BusContent.importBus.get(), BusContent.exportBus.get(),
				BusContent.storageBus.get(), FarmingContent.plane.get());
		for (int i = 0; i < parts.size(); i++) {
			BlockPos pos = FIRST.east(i);
			PartHelper.setPart(level, pos, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
			PartHelper.setPart(level, pos, Direction.SOUTH, null, parts.get(i));
		}
		var player = PartRig.player(server);
		List<ItemLike> hotbar = List.of(FilterContent.item.get(), CardContent.regulator.get(),
				FarmingContent.treeFellerModule.get(), FarmingContent.cropHarvesterModule.get(),
				FarmingContent.rangeCard.get(), AnchorContent.anchorChecker.get(), BusContent.importBus.get(),
				BusContent.exportBus.get(), BusContent.storageBus.get());
		for (int i = 0; i < hotbar.size(); i++) {
			player.getInventory().setItem(i, new ItemStack(hotbar.get(i)));
		}
		player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(FarmingContent.plane.get()));
		player.getInventory().setSelectedSlot(8);
		player.teleportTo(level, FIRST.getX() + 2, FIRST.getY() - 1, FIRST.getZ() + 3.2, Set.of(), 180.0F, 15.0F, true);
	}
}
