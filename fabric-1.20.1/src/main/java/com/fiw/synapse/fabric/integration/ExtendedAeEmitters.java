package com.fiw.synapse.fabric.integration;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.emitter.BoundedEmitter;
import com.github.glodblock.extendedae.common.parts.PartThresholdLevelEmitter;

import appeng.api.stacks.AEKey;
import appeng.parts.AEBasePart;

/**
 * ExtendedAE's Threshold Level Emitter, the only class that touches it: on from the upper bound,
 * off again below the lower one.
 */
record ExtendedAeEmitters(PartThresholdLevelEmitter part) implements BoundedEmitter {
	@Nullable
	static BoundedEmitter of(AEBasePart part) {
		return part instanceof PartThresholdLevelEmitter emitter ? new ExtendedAeEmitters(emitter) : null;
	}

	@Override
	@Nullable
	public AEKey watchedKey() {
		return part.getConfig().getKey(0);
	}

	@Override
	public long lower() {
		return part.getLowerValue();
	}

	@Override
	public long upper() {
		return part.getUpperValue();
	}

	/** Crossed bounds switch this emitter off for good, so the lower one never passes the upper. */
	@Override
	public void setBounds(long lower, long upper) {
		long top = Math.max(0, upper);
		long bottom = com.fiw.synapse.Numbers.clamp(lower, 0, top);
		// Each call updates the redstone: go through bounds that are never crossed.
		if (top < part.getLowerValue()) {
			part.setLowerValue(bottom);
			part.setUpperValue(top);
		} else {
			part.setUpperValue(top);
			part.setLowerValue(bottom);
		}
	}
}
