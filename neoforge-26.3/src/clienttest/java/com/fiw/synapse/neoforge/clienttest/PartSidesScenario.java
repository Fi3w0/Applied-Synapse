package com.fiw.synapse.neoforge.clienttest;

import java.util.List;
import java.util.Set;

import com.fiw.synapse.bus.BusContent;
import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.crafting.WatchdogContent;
import com.fiw.synapse.emitter.EmitterContent;
import com.fiw.synapse.farming.FarmingContent;
import com.fiw.synapse.terminal.TerminalContent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;

import appeng.api.parts.IPartHost;
import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.util.AEColor;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEParts;

/**
 * Every cable part of ours on five faces of a covered cable, floor and ceiling included. The pictures show
 * the models turned; the check is that the crosshair on a part's middle finds that part.
 */
final class PartSidesScenario implements ClientScenario {
	private static final int APART = 6;

	@Override
	public String name() {
		return "part_sides";
	}

	@Override
	public void run(TestClient test) {
		List<Item> parts = List.of(BusContent.importBus.get(), BusContent.exportBus.get(), BusContent.storageBus.get(),
				FarmingContent.plane.get().asItem(), EmitterContent.item.get(), WatchdogContent.item.get(),
				TerminalContent.emitterTerminal.get(), CommunityContent.item.get());
		// The power comes in from the side that is left free: below, then above.
		for (Direction free : List.of(Direction.DOWN, Direction.UP)) {
			test.onServer(server -> build(server, parts, free));
			for (int i = 0; i < parts.size(); i++) {
				BlockPos cable = cable(i, free);
				for (Direction side : Direction.values()) {
					if (side != free) {
						test.waitServer(parts.get(i) + " active on " + side,
								server -> {
									var node = ((IPartHost) server.overworld().getBlockEntity(cable)).getPart(side)
											.getGridNode();
									return node != null && node.isActive();
								});
					}
				}
				boolean above = free == Direction.DOWN;
				look(test, cable, 1.7, above ? 1.5 : -1.5, 1.7);
				test.screenshot(BuiltInRegistries.ITEM.getKey(parts.get(i)).getPath() + (above ? "_above" : "_below"));
				Direction end = free.getOpposite();
				look(test, cable, 0.01, above ? 2.0 : -2.0, 0.01);
				Direction found = test.client(() -> test.minecraft.hitResult instanceof BlockHitResult hit
						&& test.minecraft.level.getBlockEntity(hit.getBlockPos()) instanceof IPartHost host
						&& host.selectPartWorld(hit.getLocation()).part != null
								? host.selectPartWorld(hit.getLocation()).side : null);
				test.check(found == end, parts.get(i) + " on " + end + ": the crosshair finds " + found);
			}
		}
	}

	private static BlockPos cable(int i, Direction free) {
		return new BlockPos(i * APART, 105, free == Direction.DOWN ? 0 : 20);
	}

	/** Flying, the eyes at this offset from the cable's middle and turned to it. */
	private static void look(TestClient test, BlockPos cable, double x, double y, double z) {
		float yaw = (float) Math.toDegrees(Math.atan2(x, -z));
		float pitch = (float) Math.toDegrees(Math.atan2(y, Math.hypot(x, z)));
		test.onServer(server -> {
			var player = PartRig.player(server);
			player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
			player.getAbilities().flying = true;
			player.onUpdateAbilities();
			player.teleportTo(server.overworld(), cable.getX() + 0.5 + x, cable.getY() + 0.5 + y - player.getEyeHeight(),
					cable.getZ() + 0.5 + z, Set.of(), yaw, pitch, true);
		});
		test.waitTicks(10);
	}

	private static void build(MinecraftServer server, List<Item> parts, Direction free) {
		var level = server.overworld();
		for (int i = 0; i < parts.size(); i++) {
			BlockPos cable = cable(i, free);
			level.setBlockAndUpdate(cable, Blocks.AIR.defaultBlockState());
			PartHelper.setPart(level, cable, null, null, AEParts.COVERED_CABLE.item(AEColor.TRANSPARENT));
			level.setBlockAndUpdate(cable.relative(free), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
			for (Direction side : Direction.values()) {
				if (side != free) {
					PartHelper.setPart(level, cable, side, null, (IPartItem<?>) parts.get(i));
				}
			}
		}
	}
}
