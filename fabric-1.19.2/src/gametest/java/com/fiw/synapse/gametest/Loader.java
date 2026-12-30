package com.fiw.synapse.gametest;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.fabric.Payloads;
import com.fiw.synapse.fabric.SynapseTab;
import com.fiw.synapse.fabric.security.SecurityEvents;
import com.fiw.synapse.machine.NetworkBlockEntity;
import com.fiw.synapse.security.GuardRules;
import com.mojang.authlib.GameProfile;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.CommonLifecycleEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.item.InventoryStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.fabricmc.loader.api.FabricLoader;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;

import appeng.api.stacks.AEFluidKey;
import appeng.blockentity.AEBaseBlockEntity;
import appeng.blockentity.storage.SkyStoneTankBlockEntity;
import appeng.core.sync.BasePacket;

import team.reborn.energy.api.EnergyStorage;

/** What the tests need from Fabric. The Forge module has a class of the same name with the same methods. */
public final class Loader implements ModInitializer {
	/** The namespace of the tags all mods share. */
	public static final String TAGS = "c";
	/** The tag of all mods' wrenches. */
	static final String WRENCHES = "wrenches";
	/** Whether an item that a player drops is still to be put into the world by whoever made up that player. */
	static final boolean DROPS_ARE_LOOSE = true;
	/** Fluids are counted finer here than in thousandths of a bucket. */
	private static final int PER_THOUSANDTH = AEFluidKey.AMOUNT_BUCKET / 1000;
	private static final Set<BlockPos> PROTECTED = new HashSet<>();

	@Override
	public void onInitialize() {
		HandingBush.register((id, block) -> Registry.register(Registry.BLOCK, id, block));
		OddItems.register((id, item) -> Registry.register(Registry.ITEM, id, item));
		SwitchableInventory.register();
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, entity) -> !PROTECTED.contains(pos));
	}

	/** Tests next to add-ons that only this loader has. */
	static void addonTests(Map<String, Consumer<GameTestHelper>> tests) {
	}

	/** The mod's creative tab. */
	static CreativeModeTab tab() {
		return SynapseTab.TAB;
	}

	public static boolean loaded(String mod) {
		return FabricLoader.getInstance().isModLoaded(mod);
	}

	static String version(String mod) {
		return FabricLoader.getInstance().getModContainer(mod).orElseThrow().getMetadata().getVersion().getFriendlyString();
	}

	/** A folder inside this mod's jar or build output. */
	static Path resources(String folder) {
		return FabricLoader.getInstance().getModContainer(AppliedSynapse.MOD_ID).orElseThrow().findPath(folder)
				.orElseGet(() -> Path.of(folder));
	}

	/** The one player without a connection of this name. */
	static ServerPlayer player(ServerLevel level, GameProfile profile) {
		return new TestPlayer(level, profile);
	}

	/** Whether something forbids this click on a block. */
	static boolean refusesClick(Player player, BlockHitResult hit) {
		return UseBlockCallback.EVENT.invoker().interact(player, player.level, InteractionHand.MAIN_HAND, hit)
				== InteractionResult.FAIL;
	}

	/** Whether something forbids using the item in the hand. */
	static boolean refusesItem(Player player) {
		return UseItemCallback.EVENT.invoker().interact(player, player.level, InteractionHand.MAIN_HAND).getResult()
				== InteractionResult.FAIL;
	}

	/** What the item in the hand does before the block clicked gets its turn. */
	static InteractionResult useFirst(Player player, BlockHitResult hit) {
		return UseBlockCallback.EVENT.invoker().interact(player, player.level, InteractionHand.MAIN_HAND, hit);
	}

	/** Tells a block entity that its chunk goes away. */
	static void unloaded(BlockEntity entity) {
		if (entity instanceof NetworkBlockEntity machine) {
			machine.onChunkUnloaded();
		} else if (entity instanceof AEBaseBlockEntity) {
			try {
				var unloaded = AEBaseBlockEntity.class.getDeclaredMethod("onChunkUnloaded");
				unloaded.setAccessible(true);
				unloaded.invoke(entity);
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		}
	}

	static ResourceLocation ae2Channel() {
		return BasePacket.CHANNEL;
	}

	/** Tells everybody that this menu, already the player's, has opened. */
	static void opened(ServerPlayer player, AbstractContainerMenu menu) {
		SecurityEvents.menuOpened(player);
	}

	static boolean mayDestroy(Mob wither, BlockPos pos) {
		return !GuardRules.isShielded(wither.level, pos);
	}

	/** Tags changed, as a client is told: listeners of the server form would expect a full reload. */
	static void tagsChanged(RegistryAccess registries) {
		CommonLifecycleEvents.TAGS_LOADED.invoker().onTagsLoaded(registries, true);
	}

	/** The same as the server hears it. */
	static void serverTagsChanged(RegistryAccess registries) {
		CommonLifecycleEvents.TAGS_LOADED.invoker().onTagsLoaded(registries, false);
	}

	/** Another mod protects this block from being broken, from now on. */
	static void forbidBreaking(BlockPos pos) {
		PROTECTED.add(pos);
	}

	/** Another mod claims this spot until what comes back is run. */
	static Runnable forbidPlacing(BlockPos pos) {
		boolean[] claimed = { true };
		UseBlockCallback.EVENT.register((player, level, hand, hit) ->
				claimed[0] && hit.getBlockPos().relative(hit.getDirection()).equals(pos) ? InteractionResult.FAIL
						: InteractionResult.PASS);
		return () -> claimed[0] = false;
	}

	/** Lets a player reach blocks this far away. False when the loader has no such thing. */
	static boolean reach(Player player, double blocks) {
		return false;
	}

	/** What an energy cable of another mod can put into this item, or -1 when it cannot reach it. */
	static long charge(ItemStack stack, int amount) {
		var inventory = new SimpleContainer(stack);
		var slot = InventoryStorage.of(inventory, null).getSlot(0);
		var energy = EnergyStorage.ITEM.find(stack, ContainerItemContext.ofSingleSlot(slot));
		if (energy == null) {
			return -1;
		}
		try (Transaction transaction = Transaction.openOuter()) {
			long taken = energy.insert(amount, transaction);
			transaction.commit();
			stack.setTag(inventory.getItem(0).getTag());
			return taken;
		}
	}

	/** Puts thousandths of a bucket into a tank; returns how many went in. */
	static int fill(SkyStoneTankBlockEntity tank, Fluid fluid, int amount) {
		try (Transaction transaction = Transaction.openOuter()) {
			long filled = tank.getStorage().insert(FluidVariant.of(fluid), (long) amount * PER_THOUSANDTH, transaction);
			transaction.commit();
			return (int) (filled / PER_THOUSANDTH);
		}
	}

	static void drain(SkyStoneTankBlockEntity tank, Fluid fluid, int amount) {
		try (Transaction transaction = Transaction.openOuter()) {
			tank.getStorage().extract(FluidVariant.of(fluid), (long) amount * PER_THOUSANDTH, transaction);
			transaction.commit();
		}
	}

	static int amount(SkyStoneTankBlockEntity tank, Fluid fluid) {
		return tank.getStorage().variant.isOf(fluid) ? (int) (tank.getStorage().amount / PER_THOUSANDTH) : 0;
	}

	/** One of AE2's packets, as a client writes it. */
	static FriendlyByteBuf written(BasePacket packet) {
		return new FriendlyByteBuf(packet.getPayload().copy());
	}

	/** Puts a ring into Curios' slot; -1 without Curios. */
	static int wearInCurios(Player player, ItemStack stack) throws ReflectiveOperationException {
		return -1;
	}

	/** One of our packets, read from what the server sent. */
	@Nullable
	static Object ours(FriendlyByteBuf data) {
		return Payloads.read(data);
	}
}
