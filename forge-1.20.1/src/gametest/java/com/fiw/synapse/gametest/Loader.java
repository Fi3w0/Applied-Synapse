package com.fiw.synapse.gametest;

import java.nio.file.Path;
import java.util.Map;
import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.forge.Payloads;
import com.mojang.authlib.GameProfile;

import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ServerboundCustomPayloadPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;

import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.event.TagsUpdatedEvent;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.registries.RegisterEvent;

import appeng.blockentity.storage.SkyStoneTankBlockEntity;
import appeng.core.sync.BasePacket;
import appeng.core.sync.network.NetworkHandler;

/** What the tests need from Forge. The Fabric module has a class of the same name with the same methods. */
@Mod.EventBusSubscriber(modid = AppliedSynapse.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class Loader {
	/** The namespace of the tags all mods share. */
	public static final String TAGS = "forge";
	/** The tag of all mods' wrenches. */
	static final String WRENCHES = "tools/wrench";
	/** Whether an item that a player drops is still to be put into the world by whoever made up that player. */
	static final boolean DROPS_ARE_LOOSE = false;
	@SubscribeEvent
	static void tests(RegisterGameTestsEvent event) {
		event.register(TestSuite.class);
		AllTests.register();
	}

	@SubscribeEvent
	static void things(RegisterEvent event) {
		event.register(Registries.BLOCK, helper -> HandingBush.register(helper::register));
		event.register(Registries.ITEM, helper -> OddItems.register(helper::register));
	}

	/** Tests next to add-ons that only this loader has. */
	static void addonTests(Map<String, Consumer<GameTestHelper>> tests) {
		if (loaded("extendedae")) {
			tests.put("addon_threshold_emitter", ExtendedAeTests::thresholdEmitterInTheTerminal);
			tests.put("addon_matrix_patterns", ExtendedAeTests::brokenPatternInTheAssemblerMatrix);
			tests.put("addon_tool_public_terminal", ExtendedAeTests::addonToolOnAPublicTerminal);
			tests.put("addon_packed_part_guarded", ExtendedAeTests::packedPartNextToAGuardedNetwork);
			tests.put("addon_wireless_connector_trusted", helper -> ExtendedAeLinkTests.trustedLinkJoins(helper,
					"wireless_connect"));
			tests.put("addon_wireless_hub_trusted", helper -> ExtendedAeLinkTests.trustedLinkJoins(helper,
					"wireless_hub"));
		}
		if (loaded("advanced_ae")) {
			AdvancedAeTests.all(tests);
		}
	}

	public static boolean loaded(String mod) {
		return ModList.get().isLoaded(mod);
	}

	static String version(String mod) {
		return ModList.get().getModContainerById(mod).orElseThrow().getModInfo().getVersion().toString();
	}

	/** A folder inside this mod's jar or build output. */
	static Path resources(String folder) {
		return ModList.get().getModFileById(AppliedSynapse.MOD_ID).getFile().findResource(folder);
	}

	/** The one player without a connection of this name. */
	static ServerPlayer player(ServerLevel level, GameProfile profile) {
		return FakePlayerFactory.get(level, profile);
	}

	/** Whether something forbids this click on a block. */
	static boolean refusesClick(Player player, BlockHitResult hit) {
		return ForgeHooks.onRightClickBlock(player, InteractionHand.MAIN_HAND, hit.getBlockPos(), hit).isCanceled();
	}

	/** Whether something forbids using the item in the hand. */
	static boolean refusesItem(Player player) {
		return ForgeHooks.onItemRightClick(player, InteractionHand.MAIN_HAND) != null;
	}

	/** What the item in the hand does before the block clicked gets its turn. */
	static InteractionResult useFirst(Player player, BlockHitResult hit) {
		return player.getMainHandItem().onItemUseFirst(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
	}

	/** Tells a block entity that its chunk goes away. */
	static void unloaded(BlockEntity entity) {
		entity.onChunkUnloaded();
	}

	static ResourceLocation ae2Channel() {
		return NetworkHandler.instance().getChannel();
	}

	/** Tells everybody that this menu, already the player's, has opened. */
	static void opened(ServerPlayer player, AbstractContainerMenu menu) {
		MinecraftForge.EVENT_BUS.post(new PlayerContainerEvent.Open(player, menu));
	}

	static boolean mayDestroy(Mob wither, BlockPos pos) {
		return ForgeEventFactory.onEntityDestroyBlock(wither, pos, wither.level().getBlockState(pos));
	}

	/** Tags changed, as a client is told: listeners of the server form would expect a full reload. */
	static void tagsChanged(RegistryAccess registries) {
		MinecraftForge.EVENT_BUS.post(new TagsUpdatedEvent(registries, true, true));
	}

	/** The same as the server hears it. */
	static void serverTagsChanged(RegistryAccess registries) {
		MinecraftForge.EVENT_BUS.post(new TagsUpdatedEvent(registries, false, false));
	}

	/** Another mod protects this block from being broken, from now on. */
	static void forbidBreaking(BlockPos pos) {
		MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, BlockEvent.BreakEvent.class, event -> {
			if (event.getPos().equals(pos)) {
				event.setCanceled(true);
			}
		});
	}

	/** Another mod claims this spot until what comes back is run. */
	static Runnable forbidPlacing(BlockPos pos) {
		Consumer<BlockEvent.EntityPlaceEvent> claim = event -> {
			if (event.getPos().equals(pos)) {
				event.setCanceled(true);
			}
		};
		MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, BlockEvent.EntityPlaceEvent.class, claim);
		return () -> MinecraftForge.EVENT_BUS.unregister(claim);
	}

	/** Lets a player reach blocks this far away. False when the loader has no such thing. */
	static boolean reach(Player player, double blocks) {
		player.getAttribute(ForgeMod.BLOCK_REACH.get()).setBaseValue(blocks);
		return true;
	}

	/** What an energy cable of another mod can put into this item, or -1 when it cannot reach it. */
	static long charge(ItemStack stack, int amount) {
		var energy = stack.getCapability(ForgeCapabilities.ENERGY).orElse(null);
		return energy == null ? -1 : energy.receiveEnergy(amount, false);
	}

	/** Puts thousandths of a bucket into a tank; returns how many went in. */
	static int fill(SkyStoneTankBlockEntity tank, Fluid fluid, int amount) {
		return tank.getStorage().fill(new FluidStack(fluid, amount), FluidAction.EXECUTE);
	}

	static void drain(SkyStoneTankBlockEntity tank, Fluid fluid, int amount) {
		tank.getStorage().drain(new FluidStack(fluid, amount), FluidAction.EXECUTE);
	}

	static int amount(SkyStoneTankBlockEntity tank, Fluid fluid) {
		return tank.getStorage().getFluid().getFluid() == fluid ? tank.getStorage().getFluidAmount() : 0;
	}

	/** One of AE2's packets, as a client writes it. */
	static FriendlyByteBuf written(BasePacket packet) {
		var vanilla = (ServerboundCustomPayloadPacket) packet.toPacket(NetworkDirection.PLAY_TO_SERVER);
		return new FriendlyByteBuf(vanilla.getData().copy());
	}

	/** Puts a ring into Curios' slot; -1 without Curios. */
	static int wearInCurios(Player player, ItemStack stack) throws ReflectiveOperationException {
		return CuriosAccess.insert(player, stack);
	}

	/** One of our packets, read from what the server sent. */
	@Nullable
	static Object ours(FriendlyByteBuf data) {
		return Payloads.read(data);
	}

	private Loader() {
	}
}
