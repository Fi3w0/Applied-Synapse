package com.fiw.synapse.gametest;

import appeng.api.config.Actionable;
import appeng.blockentity.misc.InscriberBlockEntity;
import appeng.blockentity.networking.EnergyCellBlockEntity;
import appeng.blockentity.networking.WirelessBlockEntity;
import appeng.core.definitions.AEBlocks;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.CreativeModeTab;
import io.netty.buffer.Unpooled;
import appeng.api.inventories.InternalInventory;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.features.GridLinkables;
import appeng.api.features.Locatables;
import appeng.api.networking.security.IActionHost;
import net.minecraft.core.NonNullList;
import net.minecraft.gametest.framework.GameTestAssertException;
import appeng.api.exceptions.FailedConnectionException;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridNodeListener;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.IntStream;
import java.util.List;
import appeng.core.sync.packets.GuiDataSyncPacket;
import appeng.core.sync.packets.CraftingJobStatusPacket;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.IGrid;
import appeng.api.networking.GridHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.CompoundTag;
import com.fiw.synapse.stock.StoredContents;
import com.fiw.synapse.stock.StockKeeperBlockEntity;
import com.fiw.synapse.stock.StockContent;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;

import com.fiw.synapse.AppliedSynapse;
import com.mojang.authlib.GameProfile;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.BlockEntity;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.implementations.items.IAEItemPowerStorage;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.GenericStack;
import appeng.core.sync.BasePacket;
import appeng.core.sync.BasePacketHandler;

/** What the tests of newer versions use and 1.20.1 has in another shape. */
public final class TestCompat {
	/** What a network counts for a thousandth of a bucket: 1 on Forge, 81 on Fabric. */
	public static final int MB = AEFluidKey.AMOUNT_BUCKET / 1000;
	private static final AtomicLong FREQUENCY = new AtomicLong();

	@SuppressWarnings("unchecked")
	public static <T extends BlockEntity> T at(GameTestHelper helper, BlockPos pos) {
		return (T) helper.getBlockEntity(pos);
	}

	/** A player who is in no list of players, in this game mode. AE2 serves nobody but players of a server. */
	public static ServerPlayer player(GameTestHelper helper, GameType mode) {
		var server = helper.getLevel().getServer();
		TestProfiles.ready(server);
		ServerPlayer player = new ServerPlayer(server, helper.getLevel(), new GameProfile(UUID.randomUUID(), "test-mock-player"), null) {
			@Override
			public boolean isSpectator() {
				return mode == GameType.SPECTATOR;
			}

			@Override
			public boolean isCreative() {
				return mode.isCreative();
			}

		};
		player.connection = TestConnections.silent(player);
		player.setPos(0, 0, 0);
		noSpawnProtection(player);
		mode.updatePlayerAbilities(player.getAbilities());
		return player;
	}

	/** A player who just came takes no damage for three seconds. */
	private static void noSpawnProtection(ServerPlayer player) {
		try {
			var time = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			time.setAccessible(true);
			time.setInt(player, 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	public static CraftingContainer grid(int width, int height, List<ItemStack> items) {
		CraftingContainer grid = new CraftingContainer(new AbstractContainerMenu(null, -1) {
			@Override
			public ItemStack quickMoveStack(Player player, int slot) {
				return ItemStack.EMPTY;
			}

			@Override
			public boolean stillValid(Player player) {
				return true;
			}

			@Override
			public void slotsChanged(net.minecraft.world.Container container) {
			}
		}, width, height);
		for (int i = 0; i < items.size(); i++) {
			grid.setItem(i, items.get(i));
		}
		return grid;
	}

	public static ItemStack name(ItemStack stack, Component name) {
		return stack.setHoverName(name);
	}

	/** The name given in an anvil, or null. */
	public static Component nameOf(ItemStack stack) {
		return stack.hasCustomHoverName() ? stack.getHoverName() : null;
	}

	public static void unlink(ItemStack stack) {
		GridLinkables.get(stack.getItem()).unlink(stack);
	}

	/** What a server sees of this player, for tooltips. */
	public static ServerPlayer seen(Player player) {
		return player instanceof ServerPlayer server ? server
				: Loader.player((ServerLevel) player.level, player.getGameProfile());
	}

	public static double charge(ItemStack stack) {
		return stack.getItem() instanceof IAEItemPowerStorage power ? power.getAECurrentPower(stack) : 0;
	}

	public static <T> T last(List<T> list) {
		return list.get(list.size() - 1);
	}

	/** What a finished calculation gave. */
	public static <T> T now(Future<T> done) {
		if (!done.isDone()) {
			throw new IllegalStateException("not done yet");
		}
		try {
			return done.get();
		} catch (InterruptedException | ExecutionException e) {
			throw new IllegalStateException(e);
		}
	}

	public static ItemStack processing(List<GenericStack> in, List<GenericStack> out) {
		return PatternDetailsHelper.encodeProcessingPattern(in.toArray(GenericStack[]::new),
				out.toArray(GenericStack[]::new));
	}

	/** The packet of ours or AE2's in what the server sent, or null. */
	public static Object payload(Packet<?> packet) {
		if (!(packet instanceof ClientboundCustomPayloadPacket custom)) {
			return null;
		}
		var data = new FriendlyByteBuf(custom.getData().copy());
		if (custom.getIdentifier().equals(AppliedSynapse.id("main"))) {
			return Loader.ours(data);
		}
		return custom.getIdentifier().equals(Loader.ae2Channel())
				? BasePacketHandler.PacketTypes.getPacket(data.readInt()).parsePacket(data) : null;
	}

	/** Gives the server one of AE2's packets as if this player had sent it. */
	public static void send(BasePacket packet, ServerPlayer from) {
		var data = Loader.written(packet);
		BasePacketHandler.PacketTypes.getPacket(data.readInt()).parsePacket(data).serverPacketData(from);
	}

	/** Tells a placed block what its item carried, as placing that item does. */
	public static void placedFrom(BlockEntity entity, ItemStack stack) {
		entity.getBlockState().getBlock().setPlacedBy(entity.getLevel(), entity.getBlockPos(), entity.getBlockState(),
				null, stack);
	}

	/** What a Stock Keeper gives its item when broken, or null. */
	public static StoredContents contents(StockKeeperBlockEntity keeper) {
		ItemStack item = new ItemStack(StockContent.block.get());
		keeper.writeContentsToItem(item);
		return StockContent.storedContents.get(item);
	}

	/** Makes a firework rocket fly this long, with a star or without. */
	public static void rocket(ItemStack rocket, int flight, boolean star) {
		CompoundTag fireworks = rocket.getOrCreateTagElement("Fireworks");
		fireworks.putByte("Flight", (byte) flight);
		if (star) {
			CompoundTag explosion = new CompoundTag();
			explosion.putByte("Type", (byte) 4);
			explosion.putIntArray("Colors", new int[] { 0xFF0000 });
			ListTag explosions = new ListTag();
			explosions.add(explosion);
			fireworks.put("Explosions", explosions);
		}
	}

	public static List<ItemStack> items(CraftingContainer grid) {
		return IntStream.range(0, grid.getContainerSize()).mapToObj(grid::getItem).toList();
	}

	/** A click on a button of one of AE2's menus, as its screen sends it. */
	public static BasePacket action(int containerId, String name, String json) {
		return new GuiDataSyncPacket(containerId, data -> {
			data.writeUtf(name);
			if (json != null) {
				data.writeUtf(json);
			}
		});
	}

	/** Adds a crafting provider to a network without a block; run what comes back to take it away. */
	public static Runnable provide(IGrid grid, ServerLevel level, ICraftingProvider provider) {
		var node = GridHelper.createManagedNode(provider, new IGridNodeListener<ICraftingProvider>() {
			@Override
			public void onSecurityBreak(ICraftingProvider owner, IGridNode broken) {
			}

			@Override
			public void onSaveChanges(ICraftingProvider owner, IGridNode changed) {
			}
		});
		node.setInWorldNode(false).setIdlePowerUsage(0).addService(ICraftingProvider.class, provider);
		node.create(level, null);
		try {
			GridHelper.createGridConnection(node.getNode(), grid.getPivot());
		} catch (FailedConnectionException e) {
			throw new IllegalStateException(e);
		}
		return node::destroy;
	}

	public static void check(boolean condition, String message) {
		if (!condition) {
			throw new GameTestAssertException(message);
		}
	}

	/**
	 * Links a ring or wireless terminal to the network of the block here, an access point in most tests. The
	 * block stands in for AE2's Security Terminal, which would guard the network too.
	 */
	public static void link(ItemStack item, GameTestHelper helper, GlobalPos at) {
		link(item, helper.getLevel().getServer(), at);
	}

	public static void link(ItemStack item, MinecraftServer server, GlobalPos at) {
		ServerLevel level = server.getLevel(at.dimension());
		long key = at.pos().asLong();
		if (level.getBlockEntity(at.pos()) instanceof IActionHost block) {
			Locatables.securityStations().register(level, key, block);
		}
		GridLinkables.get(item.getItem()).link(item, key);
	}

	/** Places an access point with its antenna to this side; it joins the block behind it. */
	public static void accessPoint(Level level, BlockPos pos, Direction antenna) {
		level.setBlockAndUpdate(pos, AEBlocks.WIRELESS_ACCESS_POINT.block().defaultBlockState());
		((WirelessBlockEntity) level.getBlockEntity(pos)).setOrientation(antenna,
				antenna.getAxis() == Direction.Axis.Y ? Direction.NORTH : Direction.UP);
	}

	/** Lays an inscriber on its back: its top and bottom only take presses, a bus above or under it needs a side. */
	public static void lay(GameTestHelper helper, BlockPos pos) {
		((InscriberBlockEntity) helper.getBlockEntity(pos)).setOrientation(Direction.UP, Direction.NORTH);
	}

	/** Fills an energy cell, which has no node to take power through before its first tick, by its saved value. */
	public static void charge(GameTestHelper helper, BlockPos cell, double energy) {
		charge((EnergyCellBlockEntity) helper.getBlockEntity(cell), energy);
	}

	public static void charge(EnergyCellBlockEntity cell, double energy) {
		if (cell.getMainNode().getNode() != null) {
			cell.injectAEPower(energy, Actionable.MODULATE);
			return;
		}
		var saved = cell.saveWithoutMetadata();
		saved.putDouble("internalCurrentPower", Math.min(energy, cell.getAEMaxPower()));
		cell.load(saved);
	}

	public static void cancel(ICraftingCPU cpu) {
		((CraftingCPUCluster) cpu).cancel();
	}

	public static void clear(InternalInventory inventory) {
		for (int slot = 0; slot < inventory.size(); slot++) {
			inventory.setItemDirect(slot, ItemStack.EMPTY);
		}
	}

	/** Gives a stack of Quantum Entangled Singularities a frequency, as its explosion does. */
	public static void entangle(ItemStack singularities) {
		singularities.getOrCreateTag().putLong("freq", FREQUENCY.incrementAndGet());
	}

	/** How much a tag weighs in a packet. */
	public static int bytes(CompoundTag tag) {
		FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
		buffer.writeNbt(tag);
		return buffer.readableBytes();
	}

	/** Everything in a creative tab. */
	public static List<ItemStack> shown(CreativeModeTab tab) {
		NonNullList<ItemStack> shown = NonNullList.create();
		tab.fillItemList(shown);
		return shown;
	}

	/** AE2 keeps what this packet says to itself. */
	public static CraftingJobStatusPacket.Status status(CraftingJobStatusPacket packet) {
		try {
			var status = CraftingJobStatusPacket.class.getDeclaredField("status");
			status.setAccessible(true);
			return (CraftingJobStatusPacket.Status) status.get(packet);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private TestCompat() {
	}
}
