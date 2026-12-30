package com.fiw.synapse.stock;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

/** Copies a broken ME Stock Keeper's held contents onto the dropped item stack. */
public final class CopyStockContentsFunction extends LootItemConditionalFunction {
	public static final Serializer SERIALIZER = new Serializer();

	private CopyStockContentsFunction(LootItemCondition[] conditions) {
		super(conditions);
	}

	@Override
	public LootItemFunctionType getType() {
		return StockContent.copyStockContents.get();
	}

	@Override
	protected ItemStack run(ItemStack stack, LootContext context) {
		if (context.getParamOrNull(LootContextParams.BLOCK_ENTITY) instanceof StockKeeperBlockEntity keeper) {
			keeper.writeContentsToItem(stack);
		}
		return stack;
	}

	public static final class Serializer extends LootItemConditionalFunction.Serializer<CopyStockContentsFunction> {
		@Override
		public CopyStockContentsFunction deserialize(JsonObject json, JsonDeserializationContext context,
				LootItemCondition[] conditions) {
			return new CopyStockContentsFunction(conditions);
		}
	}
}
