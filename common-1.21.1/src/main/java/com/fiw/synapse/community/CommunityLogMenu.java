package com.fiw.synapse.community;

import java.util.List;

import com.fiw.synapse.core.security.LogEntry;
import com.fiw.synapse.machine.PartMenu;
import com.fiw.synapse.security.LogCodecs;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;

import appeng.api.stacks.AEKey;
import appeng.menu.ISubMenu;
import appeng.menu.guisync.GuiSync;
import appeng.menu.guisync.PacketWritable;
import appeng.menu.implementations.MenuTypeBuilder;

/** Who took or put in what through a Community Terminal, and what the viewer may still take today. */
public class CommunityLogMenu extends PartMenu<CommunityTerminalPart> implements ISubMenu {
	/**
	 * @param limited whether the viewer's takes count against the limits
	 * @param taken   units the viewer took today
	 */
	public record View(List<LogEntry<AEKey>> lines, long perItem, long total, long taken, boolean limited)
			implements PacketWritable {
		public static final View EMPTY = new View(List.of(), 0, 0, 0, false);

		public View(RegistryFriendlyByteBuf buffer) {
			this(LogCodecs.ENTRIES_STREAM.decode(buffer), buffer.readVarLong(), buffer.readVarLong(),
					buffer.readVarLong(), buffer.readBoolean());
		}

		@Override
		public void writeToPacket(RegistryFriendlyByteBuf buffer) {
			LogCodecs.ENTRIES_STREAM.encode(buffer, lines);
			buffer.writeVarLong(perItem);
			buffer.writeVarLong(total);
			buffer.writeVarLong(taken);
			buffer.writeBoolean(limited);
		}
	}

	/** The whole log goes out when a line changes, and on a busy network one does every tick. */
	private static final int REFRESH_TICKS = 10;

	@GuiSync(1)
	public View view = View.EMPTY;
	private int wait;

	public CommunityLogMenu(MenuType<CommunityLogMenu> type, int id, Inventory inventory,
			CommunityTerminalPart terminal) {
		super(type, id, inventory, terminal);
	}

	public static MenuType<CommunityLogMenu> buildType(ResourceLocation id) {
		return MenuTypeBuilder.create(CommunityLogMenu::new, CommunityTerminalPart.class).buildUnregistered(id);
	}

	@Override
	public void broadcastChanges() {
		if (isServerSide() && --wait < 0) {
			wait = REFRESH_TICKS - 1;
			var limits = part.limits();
			view = new View(part.logLines(), limits.perItem(), limits.total(), part.takenToday(getPlayer()),
					part.isLimited(getPlayer()));
		}
		super.broadcastChanges();
	}

	@Override
	public CommunityTerminalPart getHost() {
		return part;
	}
}
