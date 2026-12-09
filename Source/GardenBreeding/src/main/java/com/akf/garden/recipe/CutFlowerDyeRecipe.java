package com.akf.garden.recipe;

import com.akf.garden.core.appearance.DyeMatch;
import com.akf.garden.core.appearance.VarietyKey;
import com.akf.garden.data.GardenColors;
import com.akf.garden.registry.ModDataComponents;
import com.akf.garden.registry.ModItems;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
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

	/**
	 * 染料の色（RGB）。Minecraft 26.3 の {@code DyeColor.getTextureDiffuseColor()} の値。26.4 でこのメソッドが
	 * 無くなったので、切り花から作る染料の色が変わらないように、表にして持つ。並びは {@code DyeColor.values()} と同じ。
	 */
	private static final String[] DYE_NAMES = {
			"white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
			"light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"};
	private static final int[] DYE_COLORS = {
			0xF9FFFE, 0xF9801D, 0xC74EBD, 0x3AB3DA, 0xFED83D, 0x80C71F, 0xF38BAA, 0x474F52,
			0x9D9D97, 0x169C9C, 0x8932B8, 0x3C44AA, 0x835432, 0x5E7C16, 0xB02E26, 0x1D1D21};

	/** その見た目の切り花からできる染料の色の名前（{@code red} など）。 */
	public static String dyeOf(VarietyKey key) {
		return DyeMatch.dyeOf(key.color(), key.depth(), GardenColors.get().rgb(key.color(), key.depth()), DYE_NAMES, DYE_COLORS);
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
