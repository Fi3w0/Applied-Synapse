package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.StockKeeperTests.check;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.community.CommunityContent;
import com.fiw.synapse.community.CommunityTerminalPart;
import com.fiw.synapse.crafting.queue.CraftingQueueBlockEntity;
import com.fiw.synapse.crafting.queue.CraftingQueueContent;
import com.fiw.synapse.crafting.queue.CraftingQueueMenu;
import com.fiw.synapse.ring.CraftDonePayload;
import com.fiw.synapse.ring.RingCard;
import com.fiw.synapse.ring.RingContent;
import com.fiw.synapse.security.GuardRules;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;

import appeng.api.config.Actionable;
import appeng.api.features.GridLinkables;
import appeng.api.parts.IPartItem;
import appeng.api.stacks.AEItemKey;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.core.network.clientbound.CraftingJobStatusPacket;
import appeng.parts.reporting.ItemTerminalPart;

import com.fiw.synapse.ring.MeRingItem;

/** Hardening round 33: notices of queued crafts, the daily log file, and strangers at a Community Terminal. */
final class HardeningRound33SecurityTests {
	private static final AEItemKey STONE = AEItemKey.of(Items.STONE);
	private static final AEItemKey COBBLE = AEItemKey.of(Items.COBBLESTONE);

	private HardeningRound33SecurityTests() {
	}

	/** Who queued a craft gets AE2's notices when it starts and ends, and the ring's popup when it is done. */
	static void queuedCraftNotices(GameTestHelper helper) {
		ItemTerminalPart terminal = CraftHistoryTests.build(helper);
		BlockPos queuePos = SecurityNetwork.DRIVE.above();
		BlockPos access = SecurityNetwork.ENERGY.above();
		helper.setBlock(queuePos, CraftingQueueContent.block.get());
		helper.setBlock(access, AEBlocks.WIRELESS_ACCESS_POINT.block().defaultBlockState()
				.setValue(BlockStateProperties.FACING, Direction.UP));
		List<CustomPacketPayload> sent = new ArrayList<>();
		ServerPlayer player = TestConnections.join(helper, "Queue33", sent::add);
		player.setPos(Vec3.atCenterOf(helper.absolutePos(access)).add(0, 1, 0));
		helper.startSequence()
				.thenIdle(SecurityNetwork.BOOT_TICKS)
				.thenExecute(() -> {
					ItemStack ring = new ItemStack(RingContent.ring.get());
					GridLinkables.get(ring.getItem()).link(ring,
							GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(access)));
					MeRingItem.cards(ring).addItems(new ItemStack(RingContent.card(RingCard.HUD)));
					((MeRingItem) ring.getItem()).injectAEPower(ring, Double.MAX_VALUE, Actionable.MODULATE);
					RingContent.slot.set(player, ring);
					SecurityNetwork.insert(helper, terminal, COBBLE, 10);
					var queue = CraftingQueueBlockEntity.class.cast(helper.getBlockEntity(queuePos));
					check(helper, new CraftingQueueMenu(1, player.getInventory(), queue).enqueue(STONE, 2),
							"the queue refused the job");
				})
				.thenWaitUntil(() -> check(helper, statuses(sent).contains(CraftingJobStatusPacket.Status.STARTED),
						"no notice of the start: " + statuses(sent)))
				.thenIdle(20)
				.thenExecute(() -> {
					check(helper, statuses(sent).size() == 1, "early notices " + statuses(sent));
					// The machine gives the stone back.
					SecurityNetwork.insert(helper, terminal, STONE, 2);
				})
				.thenWaitUntil(() -> check(helper, statuses(sent).contains(CraftingJobStatusPacket.Status.FINISHED),
						"no notice of the end: " + statuses(sent)))
				.thenExecute(() -> {
					var popups = sent.stream().filter(CraftDonePayload.class::isInstance)
							.map(CraftDonePayload.class::cast).toList();
					player.level().getServer().getPlayerList().remove(player);
					check(helper, popups.size() == 1 && popups.getFirst().output().what().equals(STONE)
							&& popups.getFirst().output().amount() == 2, "ring popups " + popups);
				})
				.thenSucceed();
	}

	private static List<CraftingJobStatusPacket.Status> statuses(List<CustomPacketPayload> sent) {
		return sent.stream().filter(CraftingJobStatusPacket.class::isInstance)
				.map(packet -> ((CraftingJobStatusPacket) packet).status()).toList();
	}

	/** A logged take is one tab separated line in today's file, under the header, within a few seconds. */
	static void accessLogReachesTheDailyFile(GameTestHelper helper) {
		ItemTerminalPart terminal = SecurityNetwork.build(helper, AEParts.TERMINAL.get());
		ServerPlayer owner = SecurityNetwork.player(helper, "File\t33");
		SecurityNetwork.station(helper, SecurityNetwork.STATION, owner);
		Path folder = helper.getLevel().getServer().getWorldPath(LevelResource.ROOT).resolve(AppliedSynapse.MOD_ID)
				.resolve("access_log");
		helper.startSequence()
				.thenIdle(SecurityNetwork.BOOT_TICKS)
				.thenExecute(() -> com.fiw.synapse.security.AccessRecorder.moved(terminal.getGridNode(), terminal, owner,
						com.fiw.synapse.core.security.LogEntry.Action.TAKE,
						new appeng.api.stacks.GenericStack(STONE, 33)))
				.thenWaitUntil(() -> {
					String line = find(folder, owner.getUUID().toString());
					check(helper, line != null, "nothing about the take in " + folder);
					String[] cells = line.split("\t", -1);
					check(helper, cells.length == 7 && cells[2].equals("File 33") && cells[4].equals("take")
							&& cells[5].equals("33") && cells[6].equals("minecraft:stone"), "written as " + line);
				})
				.thenSucceed();
	}

	/** The line with this text in a day's file that starts with a header of as many columns, or null. */
	@Nullable
	private static String find(Path folder, String text) {
		if (!Files.isDirectory(folder)) {
			return null;
		}
		try (var files = Files.list(folder)) {
			for (Path file : files.toList()) {
				List<String> lines = Files.readAllLines(file);
				if (file.getFileName().toString().matches("access-\\d{4}-\\d\\d-\\d\\d\\.log")
						&& !lines.isEmpty() && lines.getFirst().split("\t").length == 7) {
					for (String line : lines) {
						if (line.contains(text)) {
							return line;
						}
					}
				}
			}
			return null;
		} catch (IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
	}

	/** A stranger clicks a Community Terminal with a bare hand or food, never with a tool that changes parts. */
	@SuppressWarnings("unchecked")
	static void strangerUsesCommunityWithoutTools(GameTestHelper helper) {
		ServerPlayer owner = SecurityNetwork.player(helper, "Owner33");
		ServerPlayer stranger = SecurityNetwork.player(helper, "Stranger33");
		SecurityNetwork.build(helper, (IPartItem<CommunityTerminalPart>) CommunityContent.item.get(), owner);
		SecurityNetwork.station(helper, SecurityNetwork.STATION, owner);
		helper.startSequence().thenIdle(SecurityNetwork.BOOT_TICKS).thenExecute(() -> {
			BlockPos cable = helper.absolutePos(SecurityNetwork.CABLE);
			Vec3 screen = new Vec3(cable.getX() + 0.5, cable.getY() + 0.5, cable.getZ() + 0.02);
			for (Item item : List.of(Items.AIR, Items.BREAD)) {
				check(helper, GuardRules.mayUse(stranger, helper.getLevel(), cable, screen, new ItemStack(item)),
						"refused with " + item);
			}
			for (Item item : List.of(AEItems.CERTUS_QUARTZ_WRENCH.asItem(), AEItems.NETWORK_TOOL.asItem(),
					AEItems.MEMORY_CARD.asItem())) {
				check(helper, !GuardRules.mayUse(stranger, helper.getLevel(), cable, screen, new ItemStack(item)),
						"allowed with " + item);
				check(helper, GuardRules.mayUse(owner, helper.getLevel(), cable, screen, new ItemStack(item)),
						"the owner was refused with " + item);
			}
		}).thenSucceed();
	}
}
