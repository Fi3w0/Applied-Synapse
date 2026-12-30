package com.fiw.synapse.mixin;

import java.util.Collection;
import java.util.List;
import java.util.Set;

import com.fiw.synapse.admin.FeatureToggleManager;
import com.fiw.synapse.core.admin.FeatureId;
import com.fiw.synapse.stock.DecompressionPattern;
import com.fiw.synapse.stock.StockKeeperBlockEntity;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.IGrid;
import appeng.api.stacks.AEKey;
import appeng.api.storage.AEKeyFilter;
import appeng.me.service.CraftingService;

/**
 * Keeps autocrafting from making an item an admin switched off. AE2 finds a pattern's recipe by
 * its id, so {@link RecipeManagerMixin} does not reach it, and AE2 has no API to refuse a pattern.
 * Only new jobs are stopped: one already running ends normally instead of holding its items.
 */
@Mixin(CraftingService.class)
abstract class CraftingServiceMixin {
	@Shadow
	@Final
	private IGrid grid;

	@Inject(remap = false, method = "getCraftingFor", at = @At("HEAD"), cancellable = true)
	private void applied_synapse$noPatterns(AEKey what, CallbackInfoReturnable<Collection<IPatternDetails>> info) {
		if (!FeatureToggleManager.mayCraft(what)) {
			info.setReturnValue(List.of());
		}
	}

	/** A switched-off Stock Keeper takes no new unpacking jobs. */
	@Inject(remap = false, method = "getCraftingFor", at = @At("RETURN"), cancellable = true)
	private void applied_synapse$noUnpacking(AEKey what, CallbackInfoReturnable<Collection<IPatternDetails>> info) {
		if (!FeatureToggleManager.isEnabled(FeatureId.ME_STOCK_KEEPER)
				&& info.getReturnValue().stream().anyMatch(DecompressionPattern.class::isInstance)) {
			info.setReturnValue(info.getReturnValue().stream()
					.filter(pattern -> !(pattern instanceof DecompressionPattern)).toList());
		}
	}

	/** AE2 builds a new set for each call, so it can be edited. */
	@Inject(remap = false, method = "getCraftables", at = @At("RETURN"))
	private void applied_synapse$notListed(AEKeyFilter filter, CallbackInfoReturnable<Set<AEKey>> info) {
		if (FeatureToggleManager.hasAnyDisabled()) {
			info.getReturnValue().removeIf(key -> !FeatureToggleManager.mayCraft(key));
		}
		if (!FeatureToggleManager.isEnabled(FeatureId.ME_STOCK_KEEPER)) {
			CraftingService service = (CraftingService) (Object) this;
			// Each open terminal asks on every tick, so only what a keeper unpacks is looked up.
			for (StockKeeperBlockEntity keeper : grid.getMachines(StockKeeperBlockEntity.class)) {
				for (IPatternDetails pattern : keeper.getAvailablePatterns()) {
					AEKey key = pattern.getPrimaryOutput().what();
					if (info.getReturnValue().contains(key) && !service.canEmitFor(key)
							&& service.getCraftingFor(key).isEmpty()) {
						info.getReturnValue().remove(key);
					}
				}
			}
		}
	}
}
