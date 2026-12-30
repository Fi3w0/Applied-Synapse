package com.fiw.synapse.neoforge.clienttest;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.fiw.synapse.AppliedSynapse;

import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import net.neoforged.neoforge.client.model.data.ModelData;

import appeng.client.render.cablebus.CableBusBakedModel;
import appeng.core.definitions.AEBlocks;

/** Inspect what the client baked, including variants the camera never sees. */
final class BakedModelChecks {
	private BakedModelChecks() {
	}

	static void check(TestClient test, List<Item> items) {
		var client = test.minecraft;
		var blocks = client.getBlockRenderer();
		var missing = client.getModelManager().getMissingModel();
		for (var item : items) {
			var model = client.getItemRenderer().getModel(new ItemStack(item), client.level, client.player, 0);
			checkModel(test, item.toString(), model, missing, null);
		}
		for (var block : BuiltInRegistries.BLOCK) {
			if (BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(AppliedSynapse.MOD_ID)) {
				for (var state : block.getStateDefinition().getPossibleStates()) {
					checkModel(test, state.toString(), blocks.getBlockModel(state), missing, state);
				}
			}
		}

		// AE2 19 keeps the layers on the cable bus model, not in the standalone model collection.
		var layers = partModels(blocks.getBlockModel(AEBlocks.CABLE_BUS.block().defaultBlockState()));
		var resources = client.getResourceManager().listResources("models/part",
				id -> id.getNamespace().equals(AppliedSynapse.MOD_ID) && id.getPath().endsWith(".json"));
		test.check(!resources.isEmpty(), "no part models");
		for (var file : resources.keySet()) {
			String path = file.getPath();
			var id = file.withPath(path.substring("models/".length(), path.length() - ".json".length()));
			checkModel(test, id.toString(), layers.get(id), missing, null);
		}
	}

	private static Map<?, ?> partModels(BakedModel cable) {
		try {
			var field = CableBusBakedModel.class.getDeclaredField("partModels");
			field.setAccessible(true);
			return (Map<?, ?>) field.get(cable);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void checkModel(TestClient test, String name, Object value, BakedModel missing, BlockState state) {
		test.check(value instanceof BakedModel && value != missing, "missing model for " + name);
		var model = (BakedModel) value;
		var random = RandomSource.create(42);
		var quads = new ArrayList<>(model.getQuads(state, null, random, ModelData.EMPTY, null));
		for (var side : Direction.values()) {
			quads.addAll(model.getQuads(state, side, random, ModelData.EMPTY, null));
		}
		test.check(!quads.isEmpty(), "empty model for " + name);
		for (var quad : quads) {
			test.check(!quad.getSprite().contents().name().equals(MissingTextureAtlasSprite.getLocation()),
					"missing sprite on " + name);
		}
	}
}
