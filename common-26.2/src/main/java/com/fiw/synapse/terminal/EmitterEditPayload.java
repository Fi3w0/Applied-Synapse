package com.fiw.synapse.terminal;

import java.util.List;

import com.fiw.synapse.AppliedSynapse;
import com.fiw.synapse.codec.EnumCodecs;
import com.fiw.synapse.core.DeviceText;
import com.fiw.synapse.grid.PartTarget;
import com.fiw.synapse.machine.OpenMenu;
import com.fiw.synapse.machine.PlayerPayload;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;

/** Client to server: rename, edit one emitter, bulk-set thresholds, or refresh the list. */
public record EmitterEditPayload(int containerId, Op op, List<PartTarget> targets, String text, long value,
		long upperValue) implements PlayerPayload {
	public static final Type<EmitterEditPayload> TYPE = new Type<>(AppliedSynapse.id("emitter_edit"));
	public static final StreamCodec<RegistryFriendlyByteBuf, EmitterEditPayload> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, EmitterEditPayload::containerId,
			EnumCodecs.of(Op.class), EmitterEditPayload::op,
			PartTarget.STREAM_CODEC.apply(ByteBufCodecs.list(EmitterListPayload.MAX_ENTRIES)),
			EmitterEditPayload::targets,
			ByteBufCodecs.stringUtf8(DeviceText.MAX_NAME_LENGTH), EmitterEditPayload::text,
			ByteBufCodecs.VAR_LONG, EmitterEditPayload::value,
			ByteBufCodecs.VAR_LONG, EmitterEditPayload::upperValue,
			EmitterEditPayload::new);

	/** In place of a bound its sender did not touch: another player may just have set it. */
	public static final long KEEP = -1;

	public enum Op {
		RENAME, SET_THRESHOLD, BULK_THRESHOLD, REFRESH
	}

	public static EmitterEditPayload rename(int containerId, PartTarget target, String name) {
		return new EmitterEditPayload(containerId, Op.RENAME, List.of(target), DeviceText.cleanName(name), 0, 0);
	}

	public static EmitterEditPayload setThreshold(int containerId, PartTarget target, long value, long upperValue) {
		return new EmitterEditPayload(containerId, Op.SET_THRESHOLD, List.of(target), "", value, upperValue);
	}

	public static EmitterEditPayload bulkThreshold(int containerId, List<PartTarget> targets, long value) {
		return new EmitterEditPayload(containerId, Op.BULK_THRESHOLD, List.copyOf(targets), "", value, 0);
	}

	public static EmitterEditPayload refresh(int containerId) {
		return new EmitterEditPayload(containerId, Op.REFRESH, List.of(), "", 0, 0);
	}

	@Override
	public Type<EmitterEditPayload> type() {
		return TYPE;
	}

	@Override
	public void apply(Player player) {
		EmitterTerminalMenu menu = OpenMenu.of(player, EmitterTerminalMenu.class, containerId);
		if (menu == null) {
			return;
		}
		switch (op) {
			case RENAME -> targets.stream().findFirst().ifPresent(target -> menu.rename(target, text));
			case SET_THRESHOLD -> targets.stream().findFirst()
					.ifPresent(target -> menu.setThreshold(target, value, upperValue));
			case BULK_THRESHOLD -> menu.bulkSetThreshold(targets, value);
			case REFRESH -> menu.snapshot().refresh();
		}
	}
}
