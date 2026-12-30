package com.fiw.synapse.integration;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.ring.terminal.RingTerminalLocator;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Map;
import java.util.function.BiConsumer;

import org.jetbrains.annotations.Nullable;

import appeng.api.implementations.menuobjects.ItemMenuHost;
import appeng.items.tools.powered.WirelessTerminalItem;
import appeng.menu.ISubMenu;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * AE2WTLib's terminals in the ring, a Universal Terminal being several. By name: it is not compiled against.
 * Loaded only next to that mod.
 */
public final class WirelessLibTerminals {
	@Nullable
	private static final WirelessLibTerminals LIB = find();

	private final Method hasTerminal;
	private final Method currentTerminal;
	private final Method open;
	private final Map<?, ?> kinds;
	private final Method hostFactory;
	private final Method createHost;

	private WirelessLibTerminals() throws ReflectiveOperationException {
		Class<?> handler = Class.forName("de.mari_023.ae2wtlib.wut.WUTHandler");
		hasTerminal = method(handler, "hasTerminal", 2);
		currentTerminal = method(handler, "getCurrentTerminal", 1);
		open = method(handler, "open", 3);
		kinds = (Map<?, ?>) handler.getField("wirelessTerminals").get(null);
		hostFactory = method(Class.forName("de.mari_023.ae2wtlib.wut.WTDefinition"), "wTMenuHostFactory", 0);
		createHost = method(hostFactory.getReturnType(), "create", 4);
	}

	private static Method method(Class<?> owner, String name, int parameters) {
		return Arrays.stream(owner.getMethods())
				.filter(method -> method.getName().equals(name) && method.getParameterCount() == parameters)
				.findFirst().orElseThrow();
	}

	@Nullable
	private static WirelessLibTerminals find() {
		try {
			return new WirelessLibTerminals();
		} catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
			AppliedSynapse.LOGGER.warn("AE2WTLib changed, its terminals do not work in the ring: {}", e.toString());
			return null;
		}
	}

	public static void register() {
		RingTerminalLocator.addonHost = WirelessLibTerminals::host;
	}

	/** @param kind the add-on's name of a terminal */
	public static boolean is(ItemStack terminal, String kind) {
		return LIB != null && !terminal.isEmpty() && (boolean) call(LIB.hasTerminal, null, terminal, kind);
	}

	@Nullable
	private static ItemMenuHost host(Player player, ItemStack terminal) {
		if (LIB == null || !(terminal.getItem() instanceof WirelessTerminalItem)) {
			return null;
		}
		Object kind = LIB.kinds.get(call(LIB.currentTerminal, null, terminal));
		if (kind == null) {
			return null;
		}
		BiConsumer<Player, ISubMenu> back = (user, menu) -> call(LIB.open, null, user, RingTerminalLocator.INSTANCE, true);
		return (ItemMenuHost) call(LIB.createHost, call(LIB.hostFactory, kind), player, null, terminal, back);
	}

	private static Object call(Method method, @Nullable Object owner, Object... arguments) {
		try {
			return method.invoke(owner, arguments);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException("AE2WTLib cannot do " + method.getName(), e);
		}
	}
}
