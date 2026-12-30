package com.fiw.synapse.p2p;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.codec.EnumCodecs;
import com.fiw.synapse.core.DeviceText;
import com.fiw.synapse.core.p2p.P2PFrequency;
import com.fiw.synapse.grid.PartTarget;
import com.fiw.synapse.machine.OpenMenu;
import com.fiw.synapse.machine.PlayerPayload;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Client to server: edit a tunnel on the open P2P Manager Card screen, or refresh the list. */
public record P2PActionPayload(int containerId, Op op, PartTarget target, short frequency, String text)
		implements PlayerPayload {
	public static final Type<P2PActionPayload> TYPE = new Type<>(AppliedSynapse.id("p2p_action"));
	public static final StreamCodec<RegistryFriendlyByteBuf, P2PActionPayload> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, P2PActionPayload::containerId,
			EnumCodecs.of(Op.class), P2PActionPayload::op,
			PartTarget.STREAM_CODEC, P2PActionPayload::target,
			ByteBufCodecs.SHORT, P2PActionPayload::frequency,
			ByteBufCodecs.stringUtf8(DeviceText.MAX_NAME_LENGTH), P2PActionPayload::text,
			P2PActionPayload::new);

	public enum Op {
		RENAME, SET_OUTPUT, MOVE_INPUT, NEW_INPUT, UNBIND, REFRESH
	}

	public static P2PActionPayload rename(int containerId, PartTarget target, String name) {
		return new P2PActionPayload(containerId, Op.RENAME, target, P2PFrequency.UNBOUND, DeviceText.cleanName(name));
	}

	public static P2PActionPayload setOutput(int containerId, PartTarget target, short freq) {
		return new P2PActionPayload(containerId, Op.SET_OUTPUT, target, freq, "");
	}

	public static P2PActionPayload moveInput(int containerId, PartTarget target, short freq) {
		return new P2PActionPayload(containerId, Op.MOVE_INPUT, target, freq, "");
	}

	public static P2PActionPayload newInput(int containerId, PartTarget target) {
		return new P2PActionPayload(containerId, Op.NEW_INPUT, target, P2PFrequency.UNBOUND, "");
	}

	public static P2PActionPayload unbind(int containerId, PartTarget target) {
		return new P2PActionPayload(containerId, Op.UNBIND, target, P2PFrequency.UNBOUND, "");
	}

	public static P2PActionPayload refresh(int containerId) {
		return new P2PActionPayload(containerId, Op.REFRESH, new PartTarget(Level.OVERWORLD, BlockPos.ZERO, Direction.DOWN),
				P2PFrequency.UNBOUND, "");
	}

	@Override
	public Type<P2PActionPayload> type() {
		return TYPE;
	}

	@Override
	public void apply(Player player) {
		P2PManagerMenu menu = OpenMenu.of(player, P2PManagerMenu.class, containerId);
		if (menu == null) {
			return;
		}
		switch (op) {
			case RENAME -> menu.rename(target, text);
			case SET_OUTPUT -> menu.setOutputFrequency(target, frequency);
			case MOVE_INPUT -> menu.moveInput(target, frequency);
			case NEW_INPUT -> menu.newInput(target);
			case UNBIND -> menu.unbind(target);
			case REFRESH -> menu.snapshot().refresh();
		}
	}
}
