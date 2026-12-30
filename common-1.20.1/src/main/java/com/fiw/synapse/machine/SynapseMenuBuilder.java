package com.fiw.synapse.machine;

import java.util.function.Consumer;
import java.util.function.Function;

import org.jetbrains.annotations.Nullable;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.Nameable;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;

import appeng.menu.AEBaseMenu;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocator;
import appeng.menu.locator.MenuLocators;

/**
 * Loader-neutral replacement for AE2 19's {@code MenuTypeBuilder.buildUnregistered(ResourceLocation)}
 * on AE2 15, keeping our menu registry ids in the {@code applied_synapse} namespace.
 */
public final class SynapseMenuBuilder<M extends AEBaseMenu, I> {
	@FunctionalInterface
	public interface MenuFactory<M extends AEBaseMenu, I> {
		M create(int id, Inventory playerInventory, I host);
	}

	@FunctionalInterface
	public interface TypedMenuFactory<M extends AEBaseMenu, I> {
		M create(MenuType<M> type, int id, Inventory playerInventory, I host);
	}

	@FunctionalInterface
	public interface InitialDataSerializer<I> {
		void write(I host, FriendlyByteBuf buffer);
	}

	@FunctionalInterface
	public interface InitialDataDeserializer<M extends AEBaseMenu, I> {
		void read(I host, M menu, FriendlyByteBuf buffer);
	}

	@FunctionalInterface
	public interface ClientFactory<M extends AEBaseMenu> {
		M create(int id, Inventory playerInventory, FriendlyByteBuf buffer);
	}

	@FunctionalInterface
	public interface MenuTypeFactory {
		<M extends AEBaseMenu> MenuType<M> create(ClientFactory<M> factory);
	}

	@FunctionalInterface
	public interface ScreenOpener {
		void open(ServerPlayer player, MenuProvider provider, Consumer<FriendlyByteBuf> writer);
	}

	private static MenuTypeFactory typeFactory;
	private static ScreenOpener screenOpener;

	public static void init(MenuTypeFactory factory, ScreenOpener opener) {
		typeFactory = factory;
		screenOpener = opener;
	}

	private final Class<I> hostInterface;
	private final TypedMenuFactory<M, I> factory;
	@Nullable
	private Function<I, Component> titleStrategy;
	@Nullable
	private InitialDataSerializer<I> initialDataSerializer;
	@Nullable
	private InitialDataDeserializer<M, I> initialDataDeserializer;
	private MenuType<M> menuType;

	private SynapseMenuBuilder(Class<I> hostInterface, TypedMenuFactory<M, I> factory) {
		this.hostInterface = hostInterface;
		this.factory = factory;
	}

	public static <C extends AEBaseMenu, I> SynapseMenuBuilder<C, I> create(MenuFactory<C, I> factory,
			Class<I> hostInterface) {
		return new SynapseMenuBuilder<>(hostInterface, (type, id, inv, host) -> factory.create(id, inv, host));
	}

	public static <C extends AEBaseMenu, I> SynapseMenuBuilder<C, I> create(TypedMenuFactory<C, I> factory,
			Class<I> hostInterface) {
		return new SynapseMenuBuilder<>(hostInterface, factory);
	}

	public SynapseMenuBuilder<M, I> withMenuTitle(Function<I, Component> strategy) {
		this.titleStrategy = strategy;
		return this;
	}

	public SynapseMenuBuilder<M, I> withInitialData(InitialDataSerializer<I> serializer,
			InitialDataDeserializer<M, I> deserializer) {
		this.initialDataSerializer = serializer;
		this.initialDataDeserializer = deserializer;
		return this;
	}

	public MenuType<M> buildUnregistered(ResourceLocation id) {
		this.menuType = typeFactory.create(this::fromNetwork);
		MenuOpener.addOpener(this.menuType, this::open);
		return this.menuType;
	}

	private M fromNetwork(int containerId, Inventory playerInv, FriendlyByteBuf buf) {
		MenuLocator locator = MenuLocators.readFromPacket(buf);
		boolean fromSubMenu = buf.readBoolean();
		I host = locator.locate(playerInv.player, hostInterface);
		if (host == null) {
			throw new IllegalStateException("Cannot locate menu host " + hostInterface.getName() + " at " + locator);
		}
		M menu = factory.create(menuType, containerId, playerInv, host);
		menu.setLocator(locator);
		menu.setReturnedFromSubScreen(fromSubMenu);
		if (initialDataDeserializer != null) {
			initialDataDeserializer.read(host, menu, buf);
		}
		return menu;
	}

	private boolean open(Player player, MenuLocator locator, boolean fromSubMenu) {
		if (!(player instanceof ServerPlayer serverPlayer)) {
			return false;
		}
		I host = locator.locate(player, hostInterface);
		if (host == null) {
			return false;
		}
		Component title = titleStrategy != null ? titleStrategy.apply(host)
				: host instanceof Nameable nameable && nameable.hasCustomName() ? nameable.getCustomName() : Component.empty();
		MenuProvider provider = new SimpleMenuProvider((id, inv, p) -> {
			M menu = factory.create(menuType, id, inv, host);
			menu.setLocator(locator);
			menu.setReturnedFromSubScreen(fromSubMenu);
			return menu;
		}, title);
		screenOpener.open(serverPlayer, provider, buf -> {
			MenuLocators.writeToPacket(buf, locator);
			buf.writeBoolean(fromSubMenu);
			if (initialDataSerializer != null) {
				initialDataSerializer.write(host, buf);
			}
		});
		return true;
	}
}
