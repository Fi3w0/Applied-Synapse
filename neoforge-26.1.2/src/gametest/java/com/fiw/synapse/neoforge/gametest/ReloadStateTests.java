package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;
import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.dust;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.CABLE;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.DRIVE;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.STATION;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.player;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.station;
import static com.fiw.synapse.neoforge.gametest.SecurityNetwork.stored;

import java.util.List;

import com.fiw.synapse.core.security.LogEntry;
import com.fiw.synapse.emitter.AnalogLevelEmitterPart;
import com.fiw.synapse.machine.MachineBlock;
import com.fiw.synapse.neoforge.ring.RingAttachments;
import com.fiw.synapse.ring.RingService;
import com.fiw.synapse.security.SecurityStationBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.IPartHost;
import appeng.api.stacks.AEItemKey;
import appeng.parts.reporting.TerminalPart;

/** What others see of our parts right after a load: signals, lamps, looks, logs and locks. */
final class ReloadStateTests {
	private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);
	private static final AEItemKey STONE = AEItemKey.of(Items.STONE);

	/**
	 * Respawning (or leaving the End) gives the player a new entity without the ring's look. A ring
	 * that is still worn must show again on it.
	 */
	static void ringLookAfterRespawn(GameTestHelper helper) {
		RingRig rig = RingRig.build(helper);
		var ring = rig.ring();
		Player before = rig.wearer(ring);
		RingService.update(before);
		check(helper, before.getData(RingAttachments.LOOK).worn(), "a worn ring does not show");
		Player after = rig.wearer(ring.copy());
		after.setUUID(before.getUUID());
		RingService.update(after);
		check(helper, after.getData(RingAttachments.LOOK).worn(), "the ring does not show after a respawn");
		RingService.forget(after);
		helper.succeed();
	}

	/** A reload is no change of stock: the signal must not drop on the way, or machines behind it fire. */
	static void emitterSignalHolds(GameTestHelper helper) {
		AnalogLevelEmitterPart emitter = EmitterTests.place(helper);
		AnalogLevelEmitterPart[] loaded = new AnalogLevelEmitterPart[1];
		StringBuilder seen = new StringBuilder();
		helper.onEachTick(() -> {
			if (loaded[0] != null) {
				seen.append(loaded[0].strength()).append('/').append(dust(helper)).append(' ');
			}
		});
		helper.startSequence()
				.thenIdle(AutomationNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					emitter.getConfig().addFilter(Items.IRON_INGOT);
					emitter.setBounds(0, 100);
					AutomationNetwork.insert(helper, emitter, IRON, 100);
				})
				.thenWaitUntil(() -> check(helper, dust(helper) == 15, "dust before the reload " + dust(helper)))
				.thenExecute(() -> loaded[0] = (AnalogLevelEmitterPart) ((IPartHost) ReloadBusTests.reload(helper,
						AutomationNetwork.CABLE)).getPart(Direction.NORTH))
				.thenIdle(AutomationNetwork.BOOT_TICKS)
				.thenExecute(() -> check(helper, seen.toString().replace("15/15 ", "").isEmpty(),
						"strength/dust after the reload: " + seen))
				.thenSucceed();
	}

	/** Saved lit, loaded where the power is gone meanwhile: the lamps go dark. */
	static void lampsGoDark(GameTestHelper helper) {
		List<Block> machines = BuiltInRegistries.BLOCK.stream()
				.filter(block -> block.defaultBlockState().hasProperty(MachineBlock.POWERED)
						&& BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals("applied_synapse"))
				.toList();
		check(helper, machines.size() == 5, "machines with lamps: " + machines);
		for (int i = 0; i < machines.size(); i++) {
			BlockPos pos = new BlockPos(2 * (i % 3), 1, 2 * (i / 3));
			helper.setBlock(pos, machines.get(i).defaultBlockState().setValue(MachineBlock.POWERED, true));
			ReloadBusTests.reload(helper, pos);
		}
		helper.startSequence()
				.thenIdle(60)
				.thenExecute(() -> {
					for (int i = 0; i < machines.size(); i++) {
						var state = helper.getBlockState(new BlockPos(2 * (i % 3), 1, 2 * (i / 3)));
						check(helper, !state.getValue(MachineBlock.POWERED), "still lit without power: " + state);
					}
				})
				.thenSucceed();
	}

	/** A player's job runs while the CPU and the station reload; the log line still ends as finished. */
	static void craftLogFinishesAfterReload(GameTestHelper helper) {
		ServerPlayer owner = player(helper, "Owner");
		TerminalPart terminal = CraftHistoryTests.build(helper);
		station(helper, STATION, owner);
		CraftHistoryTests.submit(helper, terminal, IActionSource.ofPlayer(owner, terminal))
				.thenWaitUntil(() -> check(helper, stationAt(helper).log().lines().size() == 1, "nothing logged"))
				.thenExecute(() -> {
					ReloadBusTests.reload(helper, CABLE.above());
					ReloadBusTests.reload(helper, STATION);
				})
				.thenIdle(SecurityNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					check(helper, stationAt(helper).log().lines().getFirst().state() == LogEntry.CraftState.REQUESTED,
							"after the reload: " + stationAt(helper).log().lines());
					SecurityNetwork.grid(helper, terminal).getStorageService().getInventory().insert(STONE, 1,
							Actionable.MODULATE, IActionSource.empty());
				})
				.thenWaitUntil(() -> check(helper,
						stationAt(helper).log().lines().getFirst().state() == LogEntry.CraftState.FINISHED,
						"the job never ended in the log: " + stationAt(helper).log().lines()))
				.thenExecute(() -> check(helper, stationAt(helper).log().lines().size() == 1,
						"lines " + stationAt(helper).log().lines()))
				.thenSucceed();
	}

	/** Taken from, then reloaded with its drive and station: the encrypted cell opens again, with what was left. */
	static void encryptedCellReopens(GameTestHelper helper) {
		TerminalPart terminal = EncryptedCellTests.network(helper, EncryptedCellTests.sealedWithIron(100));
		station(helper, STATION, player(helper, "Owner"));
		helper.startSequence()
				.thenIdle(SecurityNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					long taken = SecurityNetwork.grid(helper, terminal).getStorageService().getInventory().extract(IRON,
							30, Actionable.MODULATE, IActionSource.empty());
					check(helper, taken == 30, "took " + taken);
					ReloadBusTests.reload(helper, DRIVE);
					ReloadBusTests.reload(helper, STATION);
				})
				.thenIdle(SecurityNetwork.BOOT_TICKS)
				.thenExecute(() -> check(helper, stored(helper, terminal, IRON) == 70,
						"iron after the reload: " + stored(helper, terminal, IRON)))
				.thenSucceed();
	}

	/** A station whose saved trust list lacks a part keeps its owner: without one it guards nothing. */
	static void stationKeepsOwnerWithGaps(GameTestHelper helper) {
		ServerPlayer owner = player(helper, "Owner");
		ServerPlayer friend = player(helper, "Friend");
		SecurityStationBlockEntity station = station(helper, STATION, owner);
		station.addTrusted(friend.getUUID(), "Friend");
		var registries = helper.getLevel().registryAccess();
		CompoundTag full = station.saveWithFullMetadata(registries);

		CompoundTag noList = full.copy();
		noList.getCompoundOrEmpty("trust").remove("trusted");
		CompoundTag noNames = full.copy();
		noNames.getCompoundOrEmpty("trust").getCompoundOrEmpty("owner").remove("name");
		((ListTag) noNames.getCompoundOrEmpty("trust").get("trusted")).getCompoundOrEmpty(0).remove("name");
		for (CompoundTag saved : List.of(noList, noNames)) {
			var loaded = (SecurityStationBlockEntity) BlockEntity.loadStatic(station.getBlockPos(),
					station.getBlockState(), saved, registries);
			check(helper, loaded.trust() != null && loaded.trust().isOwner(owner.getUUID()),
					"no owner after loading " + saved.getCompoundOrEmpty("trust"));
			check(helper, saved == noList || loaded.trust().isTrusted(friend.getUUID()),
					"a trusted player without a name was dropped");
		}
		helper.succeed();
	}

	private static SecurityStationBlockEntity stationAt(GameTestHelper helper) {
		return helper.getBlockEntity(STATION, SecurityStationBlockEntity.class);
	}

	private ReloadStateTests() {
	}
}
