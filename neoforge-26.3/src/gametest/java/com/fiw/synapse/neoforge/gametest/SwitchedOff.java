package com.fiw.synapse.neoforge.gametest;

import com.fiw.synapse.admin.FeatureToggleManager;

/** Runs checks with one admin switch off. Within one tick, because switches are global and other tests run too. */
final class SwitchedOff {
	static void during(String feature, Runnable checks) {
		try {
			FeatureToggleManager.setEnabled(feature, false);
			checks.run();
		} finally {
			FeatureToggleManager.setEnabled(feature, true);
		}
	}

	private SwitchedOff() {
	}
}
