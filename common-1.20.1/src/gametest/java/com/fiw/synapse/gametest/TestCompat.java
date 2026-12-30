package com.fiw.synapse.gametest;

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
import net.minecraft.world.inventory.TransientCraftingContainer;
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
	private static final String LINK = "accessPoint";

	@SuppressWarnings("unchecked")
	public static <T extends BlockEntity> T at(GameTestHelper helper, BlockPos pos) {
		return (T) helper.getBlockEntity(pos);
	}

	/** A player who is in no list of players, in this game mode. */
	public static Player player(GameTestHelper helper, GameType mode) {
		Player player = new Player(helper.getLevel(), BlockPos.ZERO, 0, new GameProfile(UUID.randomUUID(), "test-mock-player")) {
			@Override
			public boolean isSpectator() {
				return mode == GameType.SPECTATOR;
			}

			@Override
			public boolean isCreative() {
				return mode.isCreative();
			}

			@Override
			public boolean isLocalPlayer() {
				return true;
			}

			@Override
			public ItemEntity drop(ItemStack stack, boolean scattered, boolean named) {
				ItemEntity dropped = super.drop(stack, scattered, named);
				if (Loader.DROPS_ARE_LOOSE && dropped != null) {
					level().addFreshEntity(dropped);
				}
				return dropped;
			}
		};
		mode.updatePlayerAbilities(player.getAbilities());
		return player;
	}

	public static CraftingContainer grid(int width, int height, List<ItemStack> items) {
		CraftingContainer grid = new TransientCraftingContainer(new AbstractContainerMenu(null, -1) {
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

	/** Links a wireless terminal or ring to an access point, as putting it into one does. */
	public static void link(ItemStack stack, GlobalPos to) {
		stack.getOrCreateTag().put(LINK, GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, to).result().orElseThrow());
	}

	public static void unlink(ItemStack stack) {
		stack.removeTagKey(LINK);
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
		return grid.getItems();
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
		var node = GridHelper.createManagedNode(provider, (owner, changed) -> {
		});
		node.setInWorldNode(false).setIdlePowerUsage(0).addService(ICraftingProvider.class, provider);
		node.create(level, null);
		GridHelper.createConnection(node.getNode(), grid.getPivot());
		return node::destroy;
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
