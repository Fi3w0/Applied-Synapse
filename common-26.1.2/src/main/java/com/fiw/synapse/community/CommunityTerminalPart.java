package com.fiw.synapse.community;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.codec.SavedKeys;
import com.fiw.synapse.core.security.AccessLog;
import com.fiw.synapse.core.security.DailyLimits;
import com.fiw.synapse.core.security.LogEntry;
import com.fiw.synapse.security.GuardRules;
import com.fiw.synapse.security.LogCodecs;
import com.fiw.synapse.security.NetworkGuard;
import com.fiw.synapse.security.SecurityContent;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import appeng.api.networking.IGridNode;
import appeng.api.parts.IPartItem;
import appeng.api.stacks.AEKey;
import appeng.api.storage.MEStorage;
import appeng.parts.reporting.AbstractTerminalPart;
import appeng.util.ConfigInventory;

/**
 * A terminal that shows only the items its managers marked public. Anyone may take those,
 * within daily limits, put anything in, and request crafts of public items. Managers are the
 * owner and trusted players of a guarded network, or the player who placed the terminal on an
 * unguarded one; their own takes are not limited.
 */
public class CommunityTerminalPart extends AbstractTerminalPart {
	public static final int PUBLIC_SLOTS = 36;

	private final ConfigInventory publicConfig = ConfigInventory.configTypes(PUBLIC_SLOTS)
			.changeListener(this::publicChanged).build();
	/** The public list as a set, or null when it has to be made again: AE2 makes a new one for each question. */
	@Nullable
	private Set<AEKey> publicKeys;
	private final DailyLimits<AEKey> usage = new DailyLimits<>();
	private final AccessLog<AEKey> log;
	private DailyLimits.Limits limits = DailyLimits.Limits.NONE;

	public CommunityTerminalPart(IPartItem<?> partItem) {
		super(partItem);
		log = new AccessLog<>(() -> SecurityContent.settings.get().terminalLog(),
				() -> SecurityContent.settings.get().mergeMillis());
	}

	@Override
	public MenuType<?> getMenuType(Player player) {
		return CommunityContent.menu.get();
	}

	@Override
	public MEStorage getInventory() {
		return new CommunityStorage(this, super.getInventory());
	}

	public ConfigInventory publicConfig() {
		return publicConfig;
	}

	public Set<AEKey> publicKeys() {
		if (publicKeys == null) {
			publicKeys = Collections.unmodifiableSet(publicConfig.keySet());
		}
		return publicKeys;
	}

	public boolean isPublic(AEKey key) {
		return publicKeys().contains(key);
	}

	private void publicChanged() {
		publicKeys = null;
		saveChanges();
	}

	/** Who may change the public list and limits; their own takes are not limited. */
	public boolean mayManage(Player player) {
		IGridNode node = getMainNode().getNode();
		NetworkGuard guard = GuardRules.guardOf(node);
		if (guard != null && guard.isGuarded()) {
			return guard.mayUse(player.getUUID());
		}
		UUID placer = node == null ? null : node.getOwningPlayerProfileId();
		return placer == null || placer.equals(player.getUUID());
	}

	public boolean isLimited(Player player) {
		return limits.any() && !mayManage(player);
	}

	public DailyLimits.Limits limits() {
		return limits;
	}

	public void setLimits(DailyLimits.Limits limits) {
		this.limits = limits;
		saveChanges();
	}

	/** How much of {@code amount} the player may still take today. */
	public long allowance(Player player, AEKey key, long amount) {
		return usage.allowed(player.getUUID(), key, amount, key.getAmountPerUnit(), today(), limits);
	}

	/** Units the player took today in total. */
	public long takenToday(Player player) {
		return usage.totalToday(player.getUUID(), today());
	}

	void countTake(Player player, AEKey key, long amount) {
		usage.record(player.getUUID(), key, amount, key.getAmountPerUnit(), today());
		saveChanges();
	}

	public void record(LogEntry<AEKey> entry) {
		log.add(entry);
		saveChanges();
	}

	public List<LogEntry<AEKey>> logLines() {
		return log.lines();
	}

	/** Limits reset at midnight of the server's time zone, so sleeping does not reset them. */
	private static long today() {
		return LocalDate.now(ZoneId.systemDefault()).toEpochDay();
	}

	@Override
	public void readFromNBT(ValueInput input) {
		super.readFromNBT(input);
		publicConfig.readFromChildTag(input, "public");
		SavedKeys.clean(publicConfig);
		limits = new DailyLimits.Limits(input.getLongOr("limit_item", 0), input.getLongOr("limit_total", 0));
		usage.load(input.read("usage", CommunityUsage.CODEC).orElse(Map.of()), today());
		log.load(input.read("log", LogCodecs.ENTRIES).orElse(List.of()));
	}

	@Override
	public void writeToNBT(ValueOutput output) {
		super.writeToNBT(output);
		publicConfig.writeToChildTag(output, "public");
		output.putLong("limit_item", limits.perItem());
		output.putLong("limit_total", limits.total());
		output.store("usage", CommunityUsage.CODEC, usage.snapshot());
		output.store("log", LogCodecs.ENTRIES, log.lines());
	}
}
