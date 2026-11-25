package com.akf.garden.recipe;

import com.akf.garden.core.appearance.ColorMap;
import com.akf.garden.core.appearance.DyeMatch;
import com.akf.garden.core.appearance.VarietyKey;
import com.akf.garden.registry.ModDataComponents;
import com.akf.garden.registry.ModItems;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * 切り花 1 → 染料 1（設計書 5.3.1）。染料の色は、切り花の見た目のキー（{@code ak_garden:variety}）の色と濃さから
 * 決める（{@link DyeMatch}）。付加情報で結果が変わるので、自前のレシピの型にする（レシピの本には出ない）。
 */
public class CutFlowerDyeRecipe extends CustomRecipe {
	public static final CutFlowerDyeRecipe INSTANCE = new CutFlowerDyeRecipe();
	public static final MapCodec<CutFlowerDyeRecipe> MAP_CODEC = MapCodec.unit(INSTANCE);
	public static final StreamCodec<RegistryFriendlyByteBuf, CutFlowerDyeRecipe> STREAM_CODEC = StreamCodec.unit(INSTANCE);
	public static final RecipeSerializer<CutFlowerDyeRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

	@Override
	public boolean matches(CraftingInput input, Level level) {
		return flower(input) != null;
	}

	@Override
	public ItemStack assemble(CraftingInput input) {
		VarietyKey key = flower(input);
		if (key == null) return ItemStack.EMPTY;
		return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(dyeOf(key) + "_dye")));
	}

	/** その見た目の切り花からできる染料の色の名前（{@code red} など）。 */
	public static String dyeOf(VarietyKey key) {
		DyeColor[] dyes = DyeColor.values();
		String[] names = new String[dyes.length];
		int[] colors = new int[dyes.length];
		for (int i = 0; i < dyes.length; i++) {
			names[i] = dyes[i].getSerializedName();
			colors[i] = dyes[i].getTextureDiffuseColor() & 0xFFFFFF;
		}
		return DyeMatch.dyeOf(key.color(), key.depth(), ColorMap.DEFAULT.rgb(key.color(), key.depth()), names, colors);
	}

	/** 作業台に切り花がちょうど1つだけある時、その見た目のキー。 */
	private static VarietyKey flower(CraftingInput input) {
		if (input.ingredientCount() != 1) return null;
		for (ItemStack stack : input.items()) {
			if (stack.isEmpty()) continue;
			if (!stack.is(ModItems.CUT_FLOWER)) return null;
			return VarietyKey.parse(stack.get(ModDataComponents.VARIETY));
		}
		return null;
	}

	@Override
	public RecipeSerializer<CutFlowerDyeRecipe> getSerializer() {
		return SERIALIZER;
	}
}
