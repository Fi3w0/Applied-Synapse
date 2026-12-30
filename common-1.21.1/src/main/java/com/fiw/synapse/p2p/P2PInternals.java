package com.fiw.synapse.p2p;

import java.lang.reflect.Method;

import com.fiw.synapse.AppliedSynapse;

import appeng.parts.p2p.P2PTunnelPart;

/**
 * Isolated reflection bridge to AE2's package-private {@code P2PTunnelPart.setOutput(boolean)}.
 * Needed only to switch an existing tunnel between input and output roles (such as moving a P2P
 * input without destroying the part). If a future AE2 build changes it, only role switching turns
 * off with one warning in the log.
 */
final class P2PInternals {
	private static final Method SET_OUTPUT = findSetOutput();
	private static boolean warned;

	private P2PInternals() {
	}

	static boolean available() {
		return SET_OUTPUT != null;
	}

	static boolean setOutput(P2PTunnelPart<?> tunnel, boolean output) {
		if (SET_OUTPUT == null) {
			if (!warned) {
				warned = true;
				AppliedSynapse.LOGGER.warn(
						"P2P Manager Card cannot change input/output roles in this AE2 version");
			}
			return false;
		}
		try {
			SET_OUTPUT.invoke(tunnel, output);
			return true;
		} catch (ReflectiveOperationException e) {
			if (!warned) {
				warned = true;
				AppliedSynapse.LOGGER.warn("P2P Manager Card role change failed on this AE2 build", e);
			}
			return false;
		}
	}

	private static Method findSetOutput() {
		try {
			Method m = P2PTunnelPart.class.getDeclaredMethod("setOutput", boolean.class);
			m.setAccessible(true);
			return m;
		} catch (ReflectiveOperationException e) {
			AppliedSynapse.LOGGER.warn("Could not find P2PTunnelPart.setOutput(boolean): {}", e.toString());
			return null;
		}
	}
}
