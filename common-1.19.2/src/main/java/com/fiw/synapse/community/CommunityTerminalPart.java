package com.fiw.synapse.community;

import com.fiw.synapse.grid.NodeOwner;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import com.fiw.synapse.PartAppearance;
import appeng.api.parts.IPartModel;
import com.fiw.synapse.SavedTags;
import net.minecraft.nbt.CompoundTag;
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
	private static final PartAppearance MODELS = PartAppearance.terminal("community_terminal");

	@Override
	public IPartModel getStaticModels() {
		return MODELS.select(isPowered(), isActive());
	}

	public static final int PUBLIC_SLOTS = 36;

	private final ConfigInventory publicConfig = ConfigInventory.configTypes(PUBLIC_SLOTS, this::publicChanged);
	/** The public list as a set, or null when it has to be made again: AE2 makes a new one for each question. */
	@Nullable
	private Set<AEKey> publicKeys;
	private final DailyLimits<AEKey> usage = new DailyLimits<>();
	private final AccessLog<AEKey> log;
	private DailyLimits.Limits limits = DailyLimits.Limits.NONE;

	private MEStorage storageOf;
	private CommunityStorage storage;

	public CommunityTerminalPart(IPartItem<?> partItem) {
		super(partItem);
		log = new AccessLog<>(() -> SecurityContent.settings.get().terminalLog(),
				() -> SecurityContent.settings.get().mergeMillis());
	}

	@Override
	public MenuType<?> getMenuType(Player player) {
		return CommunityContent.menu.get();
	}

	/** The same object as long as the network is the same: AE2 closes a screen whose storage was replaced. */
	@Override
	public MEStorage getInventory() {
		MEStorage network = super.getInventory();
		if (storage == null || network != storageOf) {
			storageOf = network;
			storage = new CommunityStorage(this, network);
		}
		return storage;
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
		UUID placer = node == null ? null : NodeOwner.of(node);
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
	public void readFromNBT(CompoundTag input) {
		// AE2 19 parses these IDs before it reads the terminal's view cells.
		var types = input.getList("enabledKeyTypes", Tag.TAG_STRING);
		if (types.stream().anyMatch(type -> ResourceLocation.tryParse(type.getAsString()) == null)) {
			input = input.copy();
			input.getList("enabledKeyTypes", Tag.TAG_STRING)
					.removeIf(type -> ResourceLocation.tryParse(type.getAsString()) == null);
		}
		super.readFromNBT(input);
		SavedKeys.readConfig(publicConfig, input, "public");
		limits = new DailyLimits.Limits(input.getLong("limit_item"), input.getLong("limit_total"));
		usage.load(SavedTags.read(input, "usage", CommunityUsage.CODEC).orElse(Map.of()), today());
		log.load(SavedTags.read(input, "log", LogCodecs.ENTRIES).orElse(List.of()));
	}

	@Override
	public void writeToNBT(CompoundTag output) {
		super.writeToNBT(output);
		publicConfig.writeToChildTag(output, "public");
		output.putLong("limit_item", limits.perItem());
		output.putLong("limit_total", limits.total());
		SavedTags.write(output, "usage", CommunityUsage.CODEC, usage.snapshot());
		SavedTags.write(output, "log", LogCodecs.ENTRIES, log.lines());
	}
}
