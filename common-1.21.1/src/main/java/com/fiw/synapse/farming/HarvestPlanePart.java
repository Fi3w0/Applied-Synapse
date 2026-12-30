package com.fiw.synapse.farming;

import com.fiw.synapse.PartAppearance;
import appeng.api.parts.IPartModel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.HolderLookup;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.core.HarvestArea;
import com.fiw.synapse.core.HarvestSettings;
import com.fiw.synapse.core.admin.FeatureId;
import com.fiw.synapse.grid.Ticking;
import com.fiw.synapse.milestone.Milestone;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridNodeListener;
import appeng.api.networking.security.IActionSource;
import appeng.api.networking.ticking.IGridTickable;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.networking.ticking.TickingRequest;
import appeng.api.parts.IPartCollisionHelper;
import appeng.api.parts.IPartItem;
import appeng.api.util.AECableType;
import appeng.core.definitions.AEItems;
import appeng.me.helpers.MachineSource;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocators;
import appeng.parts.automation.PlaneConnectionHelper;
import appeng.parts.automation.PlaneConnections;
import appeng.parts.automation.UpgradeablePart;

/**
 * A plane that harvests trees and crops, and nothing else, in a flat area in front of it. What it
 * takes depends on the modules in its upgrade slots; without one it does nothing.
 */
public class HarvestPlanePart extends UpgradeablePart implements IGridTickable {
	private static final PartAppearance MODELS = PartAppearance.plane();

	@Override
	public IPartModel getStaticModels() {
		return MODELS.select(isPowered(), isActive());
	}

	public static final int UPGRADE_SLOTS = 6;
	/** Ripe plants without room in the network that one look tries before it leaves the rest to the next. */
	private static final int MAX_WITHOUT_ROOM = 8;

	private final IActionSource actionSource = new MachineSource(this);
	/** Joins neighbouring Harvesting Planes into one face, as AE2's planes do. */
	private final PlaneConnectionHelper connections = new PlaneConnectionHelper(this);
	private final PlaneReach reach = new PlaneReach();
	private final FelledTree tree = new FelledTree(() -> getHost().markForSave());
	private final RejectedLogs rejectedLogs = new RejectedLogs();
	private final FallenDrops drops = new FallenDrops();
	private int cooldown;
	private int cursor;
	private long treeScans;
	/** Why the last ripe plant or log is still there; null while the plane gets on with its work. */
	@Nullable
	private BlockTaker.Result stuck;
	/** The last look over the area found nothing to take. */
	private boolean idle;

	public HarvestPlanePart(IPartItem<?> partItem) {
		super(partItem);
		getMainNode().addService(IGridTickable.class, this);
	}

	/** Number of full tree scans started by this plane (for tests and diagnostics). */
	public long treeScanCount() {
		return treeScans;
	}

	/** The network has no energy for the next plant. */
	public boolean lacksPower() {
		return isActive() && stuck == BlockTaker.Result.NO_POWER;
	}

	/** The network has no room for the next plant. */
	public boolean lacksRoom() {
		return isActive() && stuck == BlockTaker.Result.NO_ROOM;
	}

	/** The plane works, but nothing in its area is ready to be taken. */
	public boolean findsNothing() {
		return isActive() && idle && hasAnyModule();
	}

	@Override
	protected int getUpgradeSlots() {
		return UPGRADE_SLOTS;
	}

	private boolean hasAnyModule() {
		return isUpgradedWith(FarmingContent.treeFellerModule.get())
				|| isUpgradedWith(FarmingContent.cropHarvesterModule.get());
	}

	@Override
	public TickingRequest getTickingRequest(IGridNode node) {
		return new TickingRequest(1, 20, tree.isEmpty() && !hasAnyModule());
	}

	@Override
	public TickRateModulation tickingRequest(IGridNode node, int ticksSinceLastCall) {
		if (cooldown > 0) {
			cooldown -= ticksSinceLastCall;
			if (cooldown > 0) {
				return TickRateModulation.URGENT;
			}
		}
		if (!isActive() || !(getLevel() instanceof ServerLevel level)) {
			return TickRateModulation.IDLE;
		}
		if (!level.shouldTickBlocksAt(getBlockEntity().getBlockPos())) {
			// The field can still be loaded where the plane no longer is. AE2 goes on there, but what the drive
			// beside the plane takes in then is not saved.
			return TickRateModulation.IDLE;
		}
		if (tree.isEmpty() && !hasAnyModule()) {
			return TickRateModulation.SLEEP;
		}
		boolean took = harvest(level, node);
		idle = !took && stuck == null;
		if (!took) {
			return tree.isEmpty() && !hasAnyModule() ? TickRateModulation.SLEEP : TickRateModulation.IDLE;
		}
		cooldown = FarmingContent.settings.get().interval(getInstalledUpgrades(AEItems.SPEED_CARD));
		return TickRateModulation.URGENT;
	}

	/** Takes at most one block. What the network has no room for stays, and does not hold up the rest. */
	private boolean harvest(ServerLevel level, IGridNode node) {
		stuck = null;
		if (!FeatureToggleManager.isEnabled(FeatureId.HARVESTING_PLANE)) {
			return false;
		}
		boolean feller = fellsTrees();
		boolean harvester = harvestsCrops();
		if (feller) {
			tree.isIn(level);
		} else {
			tree.abandon();
		}
		if (!feller && !harvester) {
			return false;
		}
		collectDrops(level, node, feller);
		boolean replant = harvester && FeatureToggleManager.isEnabled(FeatureId.REPLANT_MODULE)
				&& isUpgradedWith(FarmingContent.replantModule.get());
		HarvestSettings settings = FarmingContent.settings.get();
		int range = range();
		BlockTaker taker = null;
		if (!tree.isEmpty()) {
			taker = makeTaker(level, node, settings, range);
			var result = fell(level, node, taker);
			if (took(result) || result == BlockTaker.Result.NO_POWER) {
				return stuck == null;
			}
			// One tree at a time: the crops go on while this one waits for room.
			feller &= result != BlockTaker.Result.NO_ROOM;
		}

		Direction side = getSide();
		BlockPos front = getBlockEntity().getBlockPos().relative(side);
		var area = HarvestArea.offsets(side.getStepX(), side.getStepZ(), settings.radius(range));
		long now = level.getGameTime();
		Set<BlockPos> rejected = null;
		int withoutRoom = 0;
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int i = 0; i < area.size(); i++) {
			int index = Math.floorMod(cursor + i, area.size());
			pos.setWithOffset(front, area.get(index).x(), 0, area.get(index).z());
			if (!level.isLoaded(pos)) {
				continue;
			}
			BlockState state = level.getBlockState(pos);
			if (state.is(BlockTags.LOGS)) {
				if (feller && TreeScanner.isTreeLog(state)) {
					if (rejectedLogs.contains(pos, now)) {
						continue;
					}
					if (rejected == null) {
						rejected = new HashSet<>();
					} else if (rejected.contains(pos)) {
						continue;
					}
					treeScans++;
					List<BlockPos> scanned = TreeScanner.scan(level, pos.immutable(), settings, rejected);
					if (!scanned.isEmpty()) {
						tree.start(level, scanned, state.getBlock());
						// Move on, so a tree the server protects cannot hold up the rest.
						cursor = index + 1;
						if (taker == null) {
							taker = makeTaker(level, node, settings, range);
						}
						return took(fell(level, node, taker));
					}
					rejectedLogs.add(rejected, front, settings.radius(range), now);
				}
				continue;
			}
			rejectedLogs.forget(pos);
			CropRules.Target crop = harvester ? CropRules.find(level, pos, state) : null;
			if (crop != null) {
				if (taker == null) {
					taker = makeTaker(level, node, settings, range);
				}
				var result = switch (crop.way()) {
					case PICK -> taker.pick(crop.pos());
					case BREAK -> taker.breakBlock(crop.pos());
					case TOP -> taker.harvest(crop.pos(), false);
					case WHOLE -> taker.harvest(crop.pos(), replant);
				};
				if (took(result)) {
					cursor = index + 1;
					return true;
				}
				if (result == BlockTaker.Result.NO_POWER) {
					return false;
				}
				if (result == BlockTaker.Result.NO_ROOM && ++withoutRoom == MAX_WITHOUT_ROOM) {
					cursor = index + 1;
					return false;
				}
			}
		}
		return false;
	}

	/** What decaying leaves dropped around the trees. */
	private void collectDrops(ServerLevel level, IGridNode node, boolean feller) {
		HarvestSettings settings = FarmingContent.settings.get();
		if (feller && settings.dropRadius() > 0 && drops.due(level.getGameTime())) {
			Direction side = getSide();
			FallenDrops.collect(level, getBlockEntity().getBlockPos().relative(side), side, settings.radius(range()),
					settings, makeTaker(level, node, settings, range()));
		}
	}

	/** Takes the next block of the tree; the end of it is a milestone of the plane's owner. */
	private BlockTaker.Result fell(ServerLevel level, IGridNode node, BlockTaker taker) {
		var result = tree.fell(level, taker);
		if (tree.finished()) {
			Milestone.TIMBER.reach(level.getServer(), node.getOwningPlayerProfileId());
		}
		return result;
	}

	private boolean took(BlockTaker.Result result) {
		if (result.waits()) {
			stuck = result;
		} else if (result == BlockTaker.Result.TAKEN) {
			stuck = null;
		}
		return result == BlockTaker.Result.TAKEN;
	}

	private boolean fellsTrees() {
		return FeatureToggleManager.isEnabled(FeatureId.TREE_FELLER_MODULE)
				&& isUpgradedWith(FarmingContent.treeFellerModule.get());
	}

	private boolean harvestsCrops() {
		return FeatureToggleManager.isEnabled(FeatureId.CROP_HARVESTER_MODULE)
				&& isUpgradedWith(FarmingContent.cropHarvesterModule.get());
	}

	private int range() {
		return FeatureToggleManager.isItemEnabled(FarmingContent.rangeCard.get())
				? getInstalledUpgrades(FarmingContent.rangeCard.get())
				: 0;
	}

	/** Whether this plane harvests the plant this block belongs to, now or once it is grown, for the ring's crosshair. */
	public boolean tends(ServerLevel level, BlockPos pos, HarvestSettings settings) {
		if (getLevel() != level || !FeatureToggleManager.isEnabled(FeatureId.HARVESTING_PLANE)) {
			return false;
		}
		tree.isIn(level);
		if (tree.contains(pos)) {
			return true;
		}
		// Every plane of the network is asked, and nearly all of them are somewhere else.
		if (!PlaneReach.mayReach(getBlockEntity().getBlockPos(), pos, settings.radius(range()))) {
			return false;
		}
		BlockPos front = getBlockEntity().getBlockPos().relative(getSide());
		// A trunk is remembered by its log in the area, whichever log of it is looked at.
		return !rejectedLogs.contains(pos.atY(front.getY()), level.getGameTime())
				&& reach.tends(level, pos, front, getSide(), settings, range(), fellsTrees(), harvestsCrops());
	}

	private BlockTaker makeTaker(ServerLevel level, IGridNode node, HarvestSettings settings, int range) {
		return new BlockTaker(level, node.getGrid(), actionSource, node.getOwningPlayerProfileId(),
				settings.energy(getInstalledUpgrades(AEItems.SPEED_CARD), range));
	}

	@Override
	public void upgradesChanged() {
		cooldown = 0;
		rejectedLogs.clear();
		Ticking.alert(getMainNode());
	}

	@Override
	protected void onMainNodeStateChanged(IGridNodeListener.State reason) {
		super.onMainNodeStateChanged(reason);
		if (getMainNode().hasGridBooted()) {
			Ticking.alert(getMainNode());
		}
	}

	@Override
	public boolean onUseWithoutItem(Player player, Vec3 pos) {
		if (!isClientSide()) {
			MenuOpener.open(FarmingContent.menu.get(), player, MenuLocators.forPart(this));
		}
		return true;
	}

	@Override
	public void readFromNBT(CompoundTag input, HolderLookup.Provider registries) {
		super.readFromNBT(input, registries);
		tree.read(input, registries, getBlockEntity().getBlockPos());
	}

	@Override
	public void writeToNBT(CompoundTag output, HolderLookup.Provider registries) {
		super.writeToNBT(output, registries);
		tree.write(output, registries, getBlockEntity().getBlockPos());
	}

	/** For the model: which edges touch another Harvesting Plane on the same side. */
	public PlaneConnections getConnections() {
		return connections.getConnections();
	}

	/** A neighbour along the plane changed: rejoin; the block in front changed: look again. */
	@Override
	public void onUpdateShape(Direction side) {
		if (side.equals(getSide())) {
			if (!isClientSide()) {
				rejectedLogs.clear();
				Ticking.alert(getMainNode());
			}
		} else if (side.getAxis() != getSide().getAxis()) {
			connections.updateConnections();
		}
	}

	@Override
	public void getBoxes(IPartCollisionHelper collision) {
		if (collision.isBBCollision()) {
			collision.addBox(0, 0, 14, 16, 16, 15.5);
			return;
		}
		connections.getBoxes(collision);
	}

	@Override
	public float getCableConnectionLength(AECableType cable) {
		return 1;
	}
}
