package com.fiw.synapse.forge.integration;

import java.util.List;
import java.util.Set;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import net.minecraftforge.fml.loading.LoadingModList;

/** Names the Advanced AE mixins only when that mod is there: each would warn about its missing class otherwise. */
public final class AdvancedAeMixins implements IMixinConfigPlugin {
	@Override
	public List<String> getMixins() {
		return LoadingModList.get().getModFileById("advanced_ae") == null ? List.of()
				: List.of("AdvancedAeCrafterMixin", "AdvancedAeJobAccessor", "AdvancedAeJobMixin");
	}

	@Override
	public void onLoad(String mixinPackage) {
	}

	@Override
	public String getRefMapperConfig() {
		return null;
	}

	@Override
	public boolean shouldApplyMixin(String target, String mixin) {
		return true;
	}

	@Override
	public void acceptTargets(Set<String> mine, Set<String> others) {
	}

	@Override
	public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {
	}

	@Override
	public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {
	}
}
