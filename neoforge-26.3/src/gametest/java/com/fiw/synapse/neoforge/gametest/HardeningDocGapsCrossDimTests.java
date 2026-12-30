package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.util.List;

import com.fiw.synapse.grid.GridLink;
import com.fiw.synapse.grid.PartTarget;
import com.fiw.synapse.p2p.P2PCollector;
import com.fiw.synapse.p2p.P2PContent;
import com.fiw.synapse.p2p.P2PEntry;
import com.fiw.synapse.p2p.P2PManagerCardItem;
import com.fiw.synapse.p2p.P2PManagerMenu;
import com.fiw.synapse.terminal.EmitterCollector;
import com.fiw.synapse.terminal.EmitterEntry;
import com.fiw.synapse.terminal.EmitterTerminalMenu;
import com.fiw.synapse.terminal.EmitterTerminalPart;
import com.fiw.synapse.terminal.TerminalContent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

import appeng.api.networking.IGrid;
import appeng.api.parts.PartHelper;
import appeng.api.util.AEColor;
import appeng.blockentity.qnb.QuantumBridgeBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.parts.automation.StorageLevelEmitterPart;
import appeng.parts.p2p.RedstoneP2PTunnelPart;

/**
 * Hardening round 16: cross-dimensional Emitter Terminal and P2P Manager Card over a real AE2
 * Quantum Bridge linking the Overworld and Nether.
 */
final class HardeningDocGapsCrossDimTests {
	private HardeningDocGapsCrossDimTests() {
	}

	static void crossDimensionEmitterAndP2P(GameTestHelper helper) {
		ServerLevel overworld = helper.getLevel();
		ServerLevel nether = overworld.getServer().getLevel(Level.NETHER);
		check(helper, nether != null, "no nether level");

		// Overworld side: 3x3 Quantum Ring centered at (2, 2, 2) in XY plane, powered + cable with Emitter Terminal & P2P.
		BlockPos owCenter = helper.absolutePos(new BlockPos(2, 2, 2));
		buildQuantumBridge(overworld, owCenter);
		BlockPos owCell = owCenter.south().below();
		BlockPos owCable = owCenter.south();
		overworld.setBlockAndUpdate(owCell, AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
		PartHelper.setPart(overworld, owCable, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		EmitterTerminalPart terminal = PartHelper.setPart(overworld, owCable, Direction.EAST, null,
				TerminalContent.emitterTerminal.get());
		RedstoneP2PTunnelPart owTunnel = PartHelper.setPart(overworld, owCable, Direction.WEST, null,
				AEParts.REDSTONE_P2P_TUNNEL.asItem());

		// Nether side: centered inside chunk (25, 25) above the Nether roof (always air, deterministic across seeds).
		BlockPos neCenter = new BlockPos(408, 200, 408);
		ChunkPos neChunk = ChunkPos.containing(neCenter);
		boolean forced = nether.setChunkForced(neChunk.x(), neChunk.z(), true);
		// AE2 starts devices once their chunk ticks, which needs its neighbours generated. Game test
		// ticks run faster than that, so generate them here instead of waiting some ticks for them.
		for (int x = -2; x <= 2; x++) {
			for (int z = -2; z <= 2; z++) {
				nether.getChunk(neChunk.x() + x, neChunk.z() + z);
			}
		}
		buildQuantumBridge(nether, neCenter);
		BlockPos neCell = neCenter.south().below();
		BlockPos neCable = neCenter.south();
		nether.setBlockAndUpdate(neCell, AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
		PartHelper.setPart(nether, neCable, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		StorageLevelEmitterPart neEmitter = PartHelper.setPart(nether, neCable, Direction.EAST, null,
				AEParts.LEVEL_EMITTER.asItem());
		RedstoneP2PTunnelPart neTunnel = PartHelper.setPart(nether, neCable, Direction.WEST, null,
				AEParts.REDSTONE_P2P_TUNNEL.asItem());

		// Insert paired Quantum Entangled Singularities into both Link Chambers.
		ItemStack singularity = AEItems.QUANTUM_ENTANGLED_SINGULARITY.stack(1);
		QuantumBridgeBlockEntity.assignFrequency(singularity);
		((QuantumBridgeBlockEntity) overworld.getBlockEntity(owCenter)).getInternalInventory()
				.addItems(singularity.copy());
		((QuantumBridgeBlockEntity) nether.getBlockEntity(neCenter)).getInternalInventory()
				.addItems(singularity.copy());

		Runnable cleanup = () -> {
			clearQuantumBridge(nether, neCenter);
			nether.setBlockAndUpdate(neCell, Blocks.AIR.defaultBlockState());
			nether.setBlockAndUpdate(neCable, Blocks.AIR.defaultBlockState());
			if (forced) {
				nether.setChunkForced(neChunk.x(), neChunk.z(), false);
			}
		};

		helper.startSequence()
				.thenWaitUntil(() -> {
					var owNode = terminal.getGridNode();
					var neNode = neEmitter.getGridNode();
					var owQ = (QuantumBridgeBlockEntity) overworld.getBlockEntity(owCenter);
					var neQ = (QuantumBridgeBlockEntity) nether.getBlockEntity(neCenter);
					check(helper, owNode != null && neNode != null
							&& owNode.isActive() && neNode.isActive()
							&& owNode.getGrid() == neNode.getGrid(),
							"Overworld and Nether grids did not merge via Quantum Bridge"
									+ " owFormed=" + owQ.isFormed() + " neFormed=" + neQ.isFormed()
									+ " owFreq=" + owQ.getQEFrequency() + " neFreq=" + neQ.getQEFrequency()
									+ " owPow=" + owQ.isPowered() + " nePow=" + neQ.isPowered()
									+ " owNode=" + (owNode != null && owNode.isActive())
									+ " neNode=" + (neNode != null && neNode.isActive())
									+ " sameGrid=" + (owNode != null && neNode != null && owNode.getGrid() == neNode.getGrid()));
				})
				.thenExecute(() -> {
					try {
						IGrid grid = terminal.getGridNode().getGrid();
						List<EmitterEntry> emitters = EmitterCollector.collect(grid);
						check(helper, emitters.stream().anyMatch(
								e -> e.target().dimension().equals(Level.NETHER) && e.target().pos().equals(neCable)),
								"Nether emitter missing from Overworld EmitterCollector.collect: " + emitters);
						check(helper, P2PCollector.collect(grid).stream().anyMatch(
								e -> e.target().place().equals(GlobalPos.of(Level.NETHER, neCable))),
								"a Nether tunnel's row does not lead to the Nether");

						// Edit the Nether emitter across dimensions via the Overworld EmitterTerminalMenu.
						var player = helper.makeMockPlayer(GameType.SURVIVAL);
						var emitterMenu = new EmitterTerminalMenu(TerminalContent.emitterMenu.get(), 1,
								player.getInventory(), terminal);
						check(helper, emitterMenu.rename(new PartTarget(Level.NETHER, neCable, Direction.EAST), "Nether Gate"),
								"cross-dim emitter rename failed");
						check(helper, emitterMenu.setThreshold(new PartTarget(Level.NETHER, neCable, Direction.EAST), 321, 0),
								"cross-dim emitter threshold edit failed");
						check(helper, neEmitter.getCustomName() != null
								&& "Nether Gate".equals(neEmitter.getCustomName().getString()),
								"Nether emitter name not applied");
						check(helper, neEmitter.getReportingValue() == 321,
								"Nether emitter threshold not applied: " + neEmitter.getReportingValue());

						List<P2PEntry> tunnels = P2PCollector.collect(grid);
						check(helper, tunnels.stream().anyMatch(
								t -> t.target().dimension().equals(Level.OVERWORLD) && t.target().pos().equals(owCable)),
								"Overworld P2P tunnel missing: " + tunnels);
						check(helper, tunnels.stream().anyMatch(
								t -> t.target().dimension().equals(Level.NETHER) && t.target().pos().equals(neCable)),
								"Nether P2P tunnel missing from Overworld P2PCollector.collect: " + tunnels);

						// Link Overworld input -> Nether output and rename Nether tunnel across dimensions.
						ItemStack card = new ItemStack(P2PContent.managerCard.get());
						P2PManagerCardItem.setBinding(card, new GridLink(Level.OVERWORLD, owCable));
						player.setItemInHand(InteractionHand.MAIN_HAND, card);
						var p2pMenu = new P2PManagerMenu(2, player.getInventory());
						short freq = (short) 0x2B4D;
						check(helper, p2pMenu.moveInput(new PartTarget(Level.OVERWORLD, owCable, Direction.WEST), freq),
								"failed to assign Overworld P2P input");
						check(helper, p2pMenu.setOutputFrequency(new PartTarget(Level.NETHER, neCable, Direction.WEST), freq),
								"failed to bind Nether P2P output across dimensions");
						check(helper, p2pMenu.rename(new PartTarget(Level.NETHER, neCable, Direction.WEST), "Nether Link"),
								"failed to rename Nether P2P tunnel across dimensions");
						check(helper, neTunnel.getFrequency() == freq && neTunnel.getInput() == owTunnel,
								"Nether P2P tunnel did not link to Overworld input");
						check(helper, neTunnel.getCustomName() != null
								&& "Nether Link".equals(neTunnel.getCustomName().getString()),
								"Nether P2P tunnel custom name not applied");
					} finally {
						cleanup.run();
					}
				})
				.thenSucceed();
	}

	private static void buildQuantumBridge(ServerLevel level, BlockPos center) {
		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = -1; dy <= 1; dy++) {
				BlockPos pos = center.offset(dx, dy, 0);
				if (dx == 0 && dy == 0) {
					level.setBlockAndUpdate(pos, AEBlocks.QUANTUM_LINK.block().defaultBlockState());
				} else {
					level.setBlockAndUpdate(pos, AEBlocks.QUANTUM_RING.block().defaultBlockState());
				}
			}
		}
	}

	private static void clearQuantumBridge(ServerLevel level, BlockPos center) {
		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = -1; dy <= 1; dy++) {
				level.setBlockAndUpdate(center.offset(dx, dy, 0), Blocks.AIR.defaultBlockState());
			}
		}
	}
}
