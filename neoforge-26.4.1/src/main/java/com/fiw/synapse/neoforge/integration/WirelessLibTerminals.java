package com.fiw.synapse.neoforge.integration;

import com.fiw.synapse.AppliedSynapse;

import java.lang.reflect.Method;
import java.util.Arrays;

import net.minecraft.world.item.ItemStack;

/** Asks AE2WTLib which terminals an item is, a Universal Terminal being several. By name: it is not compiled against. */
public final class WirelessLibTerminals {
	private static final Method HAS_TERMINAL = find();

	/** @param kind the add-on's {@code WTDefinition} */
	public static boolean is(ItemStack terminal, Object kind) {
		if (terminal.isEmpty() || HAS_TERMINAL == null) {
			return false;
		}
		try {
			return (boolean) HAS_TERMINAL.invoke(null, terminal, kind);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException("AE2WTLib cannot say what " + terminal + " is", e);
		}
	}

	private static Method find() {
		try {
			return Arrays.stream(Class.forName("de.mari_023.ae2wtlib.api.terminal.WUTHandler").getMethods())
					.filter(method -> method.getName().equals("hasTerminal")
							&& method.getReturnType() == boolean.class && method.getParameterCount() == 2)
					.findFirst().orElseThrow();
		} catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
			AppliedSynapse.LOGGER.warn("AE2WTLib changed, its keys do not find a terminal in the ring: {}", e.toString());
			return null;
		}
	}

	private WirelessLibTerminals() {
	}
}
