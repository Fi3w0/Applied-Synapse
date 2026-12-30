package com.fiw.synapse.client.holo;

import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.core.Direction;
import net.minecraft.util.FormattedCharSequence;

/** Extracted render state for one ME Holo Terminal's floating holographic projection. */
public final class HoloRenderState extends BlockEntityRenderState {
	public boolean active;
	public boolean lockdown;
	public Direction facing = Direction.NORTH;
	public FormattedCharSequence header;
	public int headerWidth;
	public FormattedCharSequence footer;
	public int footerWidth;
	HoloDraw draw;
}
