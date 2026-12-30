package com.fiw.synapse.neoforge.gametest;

import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;

import com.fiw.synapse.bus.RuleBusMenu;
import com.fiw.synapse.bus.RuleBusPayload;
import com.fiw.synapse.card.RegulatorMenu;
import com.fiw.synapse.card.RegulatorPayload;
import com.fiw.synapse.community.CommunitySettingsMenu;
import com.fiw.synapse.community.CommunityTerminalMenu;
import com.fiw.synapse.core.filter.Rule;
import com.fiw.synapse.core.filter.RuleKind;
import com.fiw.synapse.crafting.CraftingWatchdogMenu;
import com.fiw.synapse.crafting.queue.CraftingQueueActionPayload;
import com.fiw.synapse.crafting.queue.CraftingQueueMenu;
import com.fiw.synapse.emitter.AnalogLevelEmitterMenu;
import com.fiw.synapse.filter.RuleFilterMenu;
import com.fiw.synapse.filter.RuleFilterPayload;
import com.fiw.synapse.grid.PartTarget;
import com.fiw.synapse.machine.PlayerPayload;
import com.fiw.synapse.neoforge.gametest.PlayersSite.Device;
import com.fiw.synapse.p2p.P2PActionPayload;
import com.fiw.synapse.p2p.P2PManagerMenu;
import com.fiw.synapse.security.StationMenu;
import com.fiw.synapse.security.StationPayloads;
import com.fiw.synapse.stock.StockKeeperMenu;
import com.fiw.synapse.stock.StockRulePayload;
import com.fiw.synapse.terminal.EmitterEditPayload;
import com.fiw.synapse.terminal.EmitterTerminalMenu;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Items;

import net.neoforged.neoforge.network.connection.ConnectionType;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.core.network.serverbound.GuiActionPacket;
import appeng.menu.implementations.PriorityMenu;

/** Random packets of this mod's screens, sensible and not, sent through their codecs as from a client. */
final class ForgedPackets {
	private static final int[] NUMBERS = { Integer.MIN_VALUE, -1, 0, 1, 5, 64, 1000, Integer.MAX_VALUE };
	private static final long[] LONG_NUMBERS = { Long.MIN_VALUE, -1, 0, 1, 20, 500, Integer.MAX_VALUE + 1L, Long.MAX_VALUE };
	private static final String[] TEXTS = { "", "minecraft:iron_ingot", "#c:ingots", "((", "§kname", "  " };
	private static final AEKey[] KEYS = { AEItemKey.of(Items.IRON_INGOT), AEItemKey.of(Items.GOLD_INGOT),
			AEItemKey.of(Items.IRON_BLOCK) };

	private final PlayersSite site;
	private final Random random;

	ForgedPackets(PlayersSite site, Random random) {
		this.site = site;
		this.random = random;
	}

	int number() {
		return NUMBERS[random.nextInt(NUMBERS.length)];
	}

	private boolean chance(int in) {
		return random.nextInt(in) == 0;
	}

	private long longNumber() {
		return LONG_NUMBERS[random.nextInt(LONG_NUMBERS.length)];
	}

	AEKey key() {
		return KEYS[random.nextInt(KEYS.length)];
	}

	private <E extends Enum<E>> E any(Class<E> type) {
		return type.getEnumConstants()[random.nextInt(type.getEnumConstants().length)];
	}

	private String text() {
		return TEXTS[random.nextInt(TEXTS.length)];
	}

	private PartTarget target() {
		Device device = random.nextInt(4) > 0 ? random.nextBoolean() ? Device.TUNNEL : Device.ANALOG : any(Device.class);
		return new PartTarget(site.level.dimension(), chance(8) ? new BlockPos(30_000_000, 5, 0)
				: site.helper.absolutePos(device.pos), device.side == null ? Direction.UP : device.side);
	}

	/** Sends one packet about the menu, that its screen could send; now and then one of any other screen. */
	String send(ServerPlayer player, AbstractContainerMenu menu) {
		int id = chance(12) ? number() : menu.containerId;
		boolean other = chance(10);
		int kind = random.nextInt(11);
		if (other ? kind == 0 : menu instanceof StockKeeperMenu) {
			var field = any(StockRulePayload.Field.class);
			// Throwing what is over the limit away is a rule like any other, but then items may go.
			int value = field == StockRulePayload.Field.VOID ? 0 : number();
			return sent(player, StockRulePayload.STREAM_CODEC, new StockRulePayload(id,
					chance(6) ? number() : random.nextInt(3), field, value, Optional.of(key())));
		} else if (other ? kind == 1 : menu instanceof CraftingQueueMenu) {
			var op = any(CraftingQueueActionPayload.Op.class);
			return sent(player, CraftingQueueActionPayload.STREAM_CODEC, new CraftingQueueActionPayload(id, op,
					chance(5) ? Optional.empty() : Optional.of(key()), longNumber()));
		} else if (other ? kind == 2 : menu instanceof StationMenu) {
			UUID who = site.players.get(random.nextInt(site.players.size())).getUUID();
			return chance(3)
					? sent(player, StationPayloads.SetLockdown.STREAM_CODEC, new StationPayloads.SetLockdown(id,
							random.nextBoolean()))
					: sent(player, StationPayloads.Change.STREAM_CODEC, new StationPayloads.Change(id,
							random.nextInt(3) > 0, who));
		} else if (other ? kind == 3 : menu instanceof RuleBusMenu) {
			// AE2 fails on the name of an action the open menu does not have.
			if (menu instanceof RuleBusMenu && player.containerMenu == menu && random.nextInt(4) == 0) {
				return action(player, id, "setBound", buffer().writeInt(number()));
			}
			return sent(player, RuleBusPayload.STREAM_CODEC, new RuleBusPayload(id, any(RuleBusPayload.Op.class)));
		} else if (other ? kind == 4 : menu instanceof RuleFilterMenu) {
			Rule rule = Rule.of(any(RuleKind.class), text(), random.nextBoolean());
			return sent(player, RuleFilterPayload.STREAM_CODEC, RuleFilterPayload.edit(id,
					any(RuleFilterPayload.Op.class), number(), rule));
		} else if (other ? kind == 5 : menu instanceof RegulatorMenu) {
			return sent(player, RegulatorPayload.STREAM_CODEC, new RegulatorPayload(id, number()));
		} else if (other ? kind == 6 : menu instanceof P2PManagerMenu) {
			return sent(player, P2PActionPayload.STREAM_CODEC, new P2PActionPayload(id, any(P2PActionPayload.Op.class),
					target(), (short) number(), text()));
		} else if (other ? kind == 7 : menu instanceof EmitterTerminalMenu) {
			return sent(player, EmitterEditPayload.STREAM_CODEC, new EmitterEditPayload(id,
					any(EmitterEditPayload.Op.class), List.of(target(), target()), text(), longNumber(), longNumber()));
		} else if (menu instanceof CommunitySettingsMenu) {
			return action(player, id, random.nextBoolean() ? "setPerItem" : "setTotal", varLong());
		} else if (menu instanceof CommunityTerminalMenu) {
			return action(player, id, random.nextBoolean() ? "openCommunityLog" : "openCommunitySettings", buffer());
		} else if (menu instanceof AnalogLevelEmitterMenu) {
			return action(player, id, random.nextBoolean() ? "setLower" : "setUpper", buffer().writeLong(longNumber()));
		} else if (menu instanceof CraftingWatchdogMenu) {
			return action(player, id, "setSeconds", buffer().writeInt(number()));
		} else if (menu instanceof PriorityMenu) {
			return action(player, id, "setPriority", buffer().writeInt(number()));
		}
		return "nothing";
	}

	private RegistryFriendlyByteBuf buffer() {
		return new RegistryFriendlyByteBuf(Unpooled.buffer(), site.level.registryAccess(), ConnectionType.NEOFORGE);
	}

	private ByteBuf varLong() {
		return buffer().writeVarLong(longNumber());
	}

	private <P extends PlayerPayload> String sent(ServerPlayer player,
			StreamCodec<? super RegistryFriendlyByteBuf, P> codec, P payload) {
		var buffer = buffer();
		codec.encode(buffer, payload);
		codec.decode(buffer).apply(player);
		return payload.toString();
	}

	private static String action(ServerPlayer player, int id, String name, ByteBuf argument) {
		String value = switch (name) {
			case "setPerItem", "setTotal" -> Long.toString(net.minecraft.network.VarLong.read(argument));
			case "setLower", "setUpper" -> Long.toString(argument.readLong());
			default -> argument.isReadable() ? Integer.toString(argument.readInt()) : null;
		};
		new GuiActionPacket(id, name, value).handleOnServer(player);
		return name;
	}
}
