package com.akf.garden.recipe;

import com.akf.garden.core.show.BouquetScoring;
import com.akf.garden.item.Bouquets;
import com.akf.garden.registry.ModDataComponents;
import com.akf.garden.registry.ModItems;
import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/**
 * 花束（切り花 3〜5・紙 1）と花冠（切り花 4・糸 1）のレシピ（設計書 5.10）。形なし。入れた切り花の見た目のキーで結果の付加情報が変わるので、
 * 自前のレシピの型にする（レシピの本には出ない）。
 */
public class BouquetRecipe extends CustomRecipe {
	public static final BouquetRecipe BOUQUET = new BouquetRecipe(false);
	public static final BouquetRecipe CROWN = new BouquetRecipe(true);
	public static final RecipeSerializer<BouquetRecipe> BOUQUET_SERIALIZER = serializer(BOUQUET);
	public static final RecipeSerializer<BouquetRecipe> CROWN_SERIALIZER = serializer(CROWN);

	private final boolean crown;

	private BouquetRecipe(boolean crown) {
		this.crown = crown;
	}

	private static RecipeSerializer<BouquetRecipe> serializer(BouquetRecipe instance) {
		return new RecipeSerializer<>(MapCodec.unit(instance), StreamCodec.<RegistryFriendlyByteBuf, BouquetRecipe>unit(instance));
	}

	private Item binder() {
		return crown ? Items.STRING : Items.PAPER;
	}

	@Override
	public boolean matches(CraftingInput input, Level level) {
		return flowers(input) != null;
	}

	@Override
	public ItemStack assemble(CraftingInput input) {
		List<ItemStack> flowers = flowers(input);
		if (flowers == null) return ItemStack.EMPTY;
		ItemStack out = new ItemStack(crown ? ModItems.FLOWER_CROWN : ModItems.BOUQUET);
		out.set(ModDataComponents.BOUQUET, Bouquets.of(flowers));
		return out;
	}

	/** 作業台の切り花（左上からの順）。材料がそろっていなければ {@code null}。 */
	private List<ItemStack> flowers(CraftingInput input) {
		List<ItemStack> flowers = new ArrayList<>();
		int binders = 0;
		for (ItemStack stack : input.items()) {
			if (stack.isEmpty()) continue;
			if (stack.is(binder())) binders++;
			else if (stack.is(ModItems.CUT_FLOWER) && stack.get(ModDataComponents.VARIETY) != null) flowers.add(stack);
			else return null;
		}
		if (binders != 1) return null;
		int min = crown ? BouquetScoring.CROWN_FLOWERS : BouquetScoring.MIN_FLOWERS;
		int max = crown ? BouquetScoring.CROWN_FLOWERS : BouquetScoring.MAX_FLOWERS;
		if (flowers.size() < min || flowers.size() > max) return null;
		return Bouquets.of(flowers).flowers().size() == flowers.size() ? flowers : null;
	}

	@Override
	public RecipeSerializer<BouquetRecipe> getSerializer() {
		return crown ? CROWN_SERIALIZER : BOUQUET_SERIALIZER;
	}
}
