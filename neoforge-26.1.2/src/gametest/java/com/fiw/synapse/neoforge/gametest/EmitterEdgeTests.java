package com.fiw.synapse.neoforge.gametest;

import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.BOOT_TICKS;
import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.CABLE;
import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.check;
import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.dust;
import static com.fiw.synapse.neoforge.gametest.AutomationNetwork.insert;

import com.fiw.synapse.emitter.AnalogLevelEmitterMenu;
import com.fiw.synapse.emitter.AnalogLevelEmitterPart;
import com.fiw.synapse.emitter.EmitterContent;
import com.mojang.authlib.GameProfile;

import java.util.UUID;

import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.network.connection.ConnectionType;

import appeng.api.parts.IPartHost;
import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.util.AEColor;
import appeng.blockentity.networking.CableBusBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEParts;
import appeng.core.network.serverbound.GuiActionPacket;
import appeng.core.network.serverbound.InventoryActionPacket;
import appeng.helpers.InventoryAction;

/** Edge-case game tests for the ME Analog Level Emitter. */
final class EmitterEdgeTests {
	private static final AEItemKey COBBLE = AEItemKey.of(Items.COBBLESTONE);
	private static final BlockPos CELL = new BlockPos(0, 1, 1);

	/** Equal, zero, reversed, huge and negative-packet/NBT bounds. */
	static void boundsEdges(GameTestHelper helper) {
		AnalogLevelEmitterPart emitter = EmitterTests.place(helper);

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					emitter.getConfig().addFilter(Items.COBBLESTONE);

					// Equal zero bounds: stock 0 already hits upper == 0 -> strength 15.
					emitter.setBounds(0, 0);
					check(helper, emitter.strength() == 15, "0..0 at stock 0 gave " + emitter.strength());
				})
				.thenWaitUntil(() -> check(helper, dust(helper) == 15, "0..0 dust " + dust(helper)))
				.thenExecute(() -> {
					// Equal non-zero bounds (64, 64): 63 -> 0, 64 -> 15.
					emitter.setBounds(64, 64);
					insert(helper, emitter, COBBLE, 63);
				})
				.thenWaitUntil(() -> check(helper, dust(helper) == 0, "64..64 at 63 dust " + dust(helper)))
				.thenExecute(() -> insert(helper, emitter, COBBLE, 1))
				.thenWaitUntil(() -> check(helper, dust(helper) == 15, "64..64 at 64 dust " + dust(helper)))
				.thenExecute(() -> {
					// Reversed bounds (1000, 500): acts as plain emitter at upper (500).
					emitter.setBounds(1000, 500);
					insert(helper, emitter, COBBLE, 435); // total 499
				})
				.thenWaitUntil(() -> check(helper, dust(helper) == 0, "1000..500 at 499 dust " + dust(helper)))
				.thenExecute(() -> insert(helper, emitter, COBBLE, 1)) // total 500
				.thenWaitUntil(() -> check(helper, dust(helper) == 15, "1000..500 at 500 dust " + dust(helper)))
				.thenExecute(() -> {
					// Huge bounds (0, Long.MAX_VALUE): positive stock gives 1, survives NBT save/load.
					emitter.setBounds(0, Long.MAX_VALUE);
					check(helper, emitter.strength() == 1, "0..MAX at 500 gave " + emitter.strength());
					emitter.setBounds(Long.MAX_VALUE - 1, Long.MAX_VALUE);
					check(helper, emitter.strength() == 0, "MAX-1..MAX at 500 gave " + emitter.strength());

					var registries = helper.getLevel().registryAccess();
					BlockEntity host = emitter.getBlockEntity();
					CompoundTag saved = host.saveWithFullMetadata(registries);
					var loaded = (CableBusBlockEntity) BlockEntity.loadStatic(host.getBlockPos(),
							host.getBlockState(), saved, registries);
					check(helper, loaded != null, "cable failed to load");
					var copy = (AnalogLevelEmitterPart) loaded.getPart(emitter.getSide());
					check(helper, copy.lower() == Long.MAX_VALUE - 1 && copy.upper() == Long.MAX_VALUE,
							"huge bounds lost on reload: " + copy.lower() + ", " + copy.upper());

					// Corrupted NBT with negative bounds and out-of-range strength must clamp safely.
					CompoundTag corrupted = saved.copy();
					CompoundTag north = corrupted.getCompoundOrEmpty("north");
					north.putLong("lower", -100L);
					north.putLong("upper", -50L);
					north.putInt("strength", 99);
					corrupted.put("north", north);
					var clampedHost = (CableBusBlockEntity) BlockEntity.loadStatic(host.getBlockPos(),
							host.getBlockState(), corrupted, registries);
					var clamped = (AnalogLevelEmitterPart) clampedHost.getPart(emitter.getSide());
					check(helper, clamped.lower() == 0 && clamped.upper() == 0,
							"negative NBT bounds not clamped: " + clamped.lower() + ", " + clamped.upper());
					check(helper, clamped.strength() >= 0 && clamped.strength() <= 15,
							"out-of-range NBT strength: " + clamped.strength());

					// Negative packet values through real GuiActionPacket must clamp host AND menu.
					ServerPlayer player = positionedPlayer(helper, host.getBlockPos());
					emitter.setBounds(100, 200);
					AnalogLevelEmitterMenu menu = openEmitterMenu(player, 1, emitter);
					sendLongAction(helper, player, menu.containerId, "setLower", -500L);
					sendLongAction(helper, player, menu.containerId, "setUpper", Long.MIN_VALUE);
					check(helper, emitter.lower() == 0 && emitter.upper() == 0,
							"negative packet corrupted emitter: " + emitter.lower() + ", " + emitter.upper());
					check(helper, menu.lower() == 0 && menu.upper() == 0,
							"negative packet desynced menu: " + menu.lower() + ", " + menu.upper());
				})
				.thenSucceed();
	}

	/** Unpowered placement, power loss while emitting, reload without power, and recovery. */
	static void offlineAndUnpowered(GameTestHelper helper) {
		// 1. Place an emitter on a cable with NO energy cell: must stay 0 even with bounds (0, 0).
		BlockPos loneCable = new BlockPos(2, 1, 4);
		BlockPos loneDust = loneCable.north();
		helper.setBlock(loneDust.below(), Blocks.STONE);
		helper.setBlock(loneDust, Blocks.REDSTONE_WIRE);
		var level = helper.getLevel();
		PartHelper.setPart(level, helper.absolutePos(loneCable), null, null,
				AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
		@SuppressWarnings("unchecked")
		AnalogLevelEmitterPart unpowered = PartHelper.setPart(level, helper.absolutePos(loneCable), Direction.NORTH,
				null, (IPartItem<AnalogLevelEmitterPart>) EmitterContent.item.get());
		check(helper, unpowered != null, "unpowered emitter not placed");

		// 2. Place a powered emitter on the main test network.
		AnalogLevelEmitterPart[] powered = { EmitterTests.place(helper) };

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					unpowered.getConfig().addFilter(Items.COBBLESTONE);
					unpowered.setBounds(0, 0);
					check(helper, unpowered.strength() == 0, "unpowered emitter gave " + unpowered.strength());

					powered[0].getConfig().addFilter(Items.COBBLESTONE);
					powered[0].setBounds(0, 100);
					insert(helper, powered[0], COBBLE, 100);
				})
				.thenWaitUntil(() -> check(helper, dust(helper) == 15, "powered dust " + dust(helper)))
				.thenExecute(() -> {
					// Cut power: emitter and dust must drop to 0 immediately (even before any reboot).
					helper.setBlock(CELL, Blocks.AIR);
				})
				.thenIdle(5)
				.thenExecute(() -> check(helper, powered[0].strength() == 0 && dust(helper) == 0,
						"power loss left strength=" + powered[0].strength() + " dust=" + dust(helper)))
				.thenExecute(() -> {
					// Restore power briefly so it emits 15, then save, cut power, and reload the cable
					// with saved strength=15 onto the unpowered network.
					helper.setBlock(CELL, AEBlocks.CREATIVE_ENERGY_CELL.block());
				})
				.thenWaitUntil(() -> check(helper, dust(helper) == 15, "did not recover power: " + dust(helper)))
				.thenExecute(() -> {
					var registries = level.registryAccess();
					BlockPos absCable = helper.absolutePos(CABLE);
					BlockEntity old = level.getBlockEntity(absCable);
					CompoundTag saved = old.saveWithFullMetadata(registries);
					helper.setBlock(CELL, Blocks.AIR);
					level.removeBlockEntity(absCable);
					BlockEntity loaded = BlockEntity.loadStatic(absCable, level.getBlockState(absCable), saved,
							registries);
					level.setBlockEntity(loaded);
					powered[0] = (AnalogLevelEmitterPart) ((IPartHost) loaded).getPart(Direction.NORTH);
				})
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					check(helper, powered[0].strength() == 0 && dust(helper) == 0,
							"unpowered reload kept stale strength=" + powered[0].strength() + " dust=" + dust(helper));
					// Restore power again: must recover to 15.
					helper.setBlock(CELL, AEBlocks.CREATIVE_ENERGY_CELL.block());
				})
				.thenWaitUntil(() -> check(helper, powered[0].strength() == 15 && dust(helper) == 15,
						"did not recover after reload: strength=" + powered[0].strength() + " dust=" + dust(helper)))
				.thenSucceed();
	}

	/** Forged packets from players without menu access, out of reach, spectator, or after part removal. */
	static void forgedPackets(GameTestHelper helper) {
		AnalogLevelEmitterPart emitter = EmitterTests.place(helper);

		helper.startSequence()
				.thenIdle(BOOT_TICKS)
				.thenExecute(() -> {
					emitter.setBounds(100, 500);
					BlockPos pos = emitter.getBlockEntity().getBlockPos();

					// 1. Intruder with no open emitter menu cannot alter bounds.
					TestServerPlayer intruder = positionedPlayer(helper, pos);
					sendLongAction(helper, intruder, intruder.containerMenu.containerId, "setLower", 999L);
					check(helper, emitter.lower() == 100, "player without menu mutated emitter");

					// 2. Player with open menu, wrong containerId -> rejected.
					TestServerPlayer player = positionedPlayer(helper, pos);
					AnalogLevelEmitterMenu menu = openEmitterMenu(player, 1, emitter);
					int cid = menu.containerId;
					sendLongAction(helper, player, cid + 99, "setUpper", 777L);
					check(helper, emitter.upper() == 500, "wrong containerId mutated emitter");

					// 3. Player moves 50 blocks away (out of reach) and sends forged packets -> rejected.
					player.setPos(pos.getX() + 50.5, pos.getY(), pos.getZ() + 0.5);
					check(helper, !menu.stillValid(player),
							"menu stayed valid 50 blocks away");
					sendLongAction(helper, player, cid, "setUpper", 42L);
					check(helper, emitter.upper() == 500,
							"out-of-reach forged packet mutated emitter to " + emitter.upper());
					new InventoryActionPacket(InventoryAction.SET_FILTER, 0, new ItemStack(Items.DIAMOND))
							.handleOnServer(player);
					check(helper, emitter.watchedKey() == null,
							"out-of-reach SET_FILTER mutated emitter filter to " + emitter.watchedKey());

					// 4. Spectator in range cannot open or mutate via forged packet.
					player.setPos(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
					player.spectator = true;
					check(helper, !emitter.onUseWithoutItem(player, Vec3.ZERO),
							"spectator was allowed to use emitter");
					check(helper, !menu.stillValid(player),
							"menu stayed valid for spectator");
					sendLongAction(helper, player, cid, "setLower", 7L);
					check(helper, emitter.lower() == 100,
							"spectator forged packet mutated emitter to " + emitter.lower());
					new InventoryActionPacket(InventoryAction.SET_FILTER, 0, new ItemStack(Items.DIAMOND))
							.handleOnServer(player);
					check(helper, emitter.watchedKey() == null,
							"spectator SET_FILTER mutated emitter filter");

					// 5. Part removed while menu is open: immediate forged packet must be rejected.
					player.spectator = false;
					AnalogLevelEmitterMenu openMenu = openEmitterMenu(player, 2, emitter);
					emitter.getHost().removePart(emitter);
					check(helper, !openMenu.stillValid(player),
							"menu stayed valid after part removal");
					sendLongAction(helper, player, openMenu.containerId, "setUpper", 123L);
					check(helper, emitter.upper() == 500,
							"forged packet mutated removed emitter to " + emitter.upper());
					new InventoryActionPacket(InventoryAction.SET_FILTER, 0, new ItemStack(Items.DIAMOND))
							.handleOnServer(player);
					check(helper, emitter.watchedKey() == null,
							"SET_FILTER mutated removed emitter filter");
				})
				.thenSucceed();
	}

	private static AnalogLevelEmitterMenu openEmitterMenu(ServerPlayer player, int id,
			AnalogLevelEmitterPart emitter) {
		var menu = new AnalogLevelEmitterMenu(EmitterContent.menu.get(), id, player.getInventory(), emitter);
		player.containerMenu = menu;
		return menu;
	}

	static final class TestServerPlayer extends ServerPlayer {
		boolean spectator;

		TestServerPlayer(GameTestHelper helper) {
			super(helper.getLevel().getServer(), helper.getLevel(),
					new GameProfile(UUID.randomUUID(), "edge-tester"), ClientInformation.createDefault());
		}

		@Override
		public boolean isSpectator() {
			return spectator;
		}
	}

	static TestServerPlayer positionedPlayer(GameTestHelper helper, BlockPos pos) {
		TestServerPlayer player = new TestServerPlayer(helper);
		player.setPos(Vec3.atCenterOf(pos).add(0, 1, 0));
		return player;
	}

	static void sendLongAction(GameTestHelper helper, ServerPlayer player, int containerId, String action,
			long value) {
		RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(),
				helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);
		ByteBufCodecs.LONG.encode(buf, value);
		byte[] bytes = new byte[buf.readableBytes()];
		buf.readBytes(bytes);
		new GuiActionPacket(containerId, action, bytes).handleOnServer(player);
	}

	private EmitterEdgeTests() {
	}
}
