package com.akf.garden.item;

import com.akf.garden.component.BouquetData;
import com.akf.garden.core.appearance.SpecialTint;
import com.akf.garden.core.appearance.VarietyKey;
import com.akf.garden.core.show.BouquetScoring;
import com.akf.garden.core.show.MarketValue;
import com.akf.garden.data.GardenColors;
import com.akf.garden.data.NamedVarieties;
import com.akf.garden.network.SyncedRegistry;
import com.akf.garden.registry.ModDataComponents;
import com.akf.garden.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * 花束・花冠・花瓶の花の並びの扱い（設計書 5.10）：切り花との行き来、組み合わせの種類と点、説明、値付け。サーバーとクライアントの両方で使う。
 */
public final class Bouquets {
	private Bouquets() {
	}

	/** 切り花の並びから、花束の付加情報を作る。切り花でない品や、キーの読めない切り花は飛ばす。 */
	public static BouquetData of(List<ItemStack> cutFlowers) {
		List<BouquetData.Flower> flowers = new ArrayList<>();
		for (ItemStack stack : cutFlowers) {
			if (!stack.is(ModItems.CUT_FLOWER)) continue;
			String variety = stack.get(ModDataComponents.VARIETY);
			if (variety == null || VarietyKey.parse(variety) == null) continue;
			flowers.add(new BouquetData.Flower(variety, stack.getOrDefault(ModDataComponents.REGISTERED, 0)));
		}
		return new BouquetData(flowers);
	}

	/** 花1本を切り花に戻す（花瓶の中身を数える時など）。 */
	public static ItemStack cutFlower(BouquetData.Flower flower) {
		ItemStack stack = new ItemStack(ModItems.CUT_FLOWER);
		stack.set(ModDataComponents.VARIETY, flower.variety());
		if (flower.registered() > 0) stack.set(ModDataComponents.REGISTERED, flower.registered());
		return stack;
	}

	/** 点の計算に渡す形にする（読めないキーは飛ばす）。 */
	public static List<BouquetScoring.Flower> scoring(BouquetData data) {
		List<BouquetScoring.Flower> out = new ArrayList<>();
		for (BouquetData.Flower f : data.flowers()) {
			VarietyKey key = f.key();
			if (key == null) continue;
			NamedVarieties.Named named = NamedVarieties.nameFor(key);
			out.add(new BouquetScoring.Flower(key, named == null ? null : named.id().toString(), f.registered() > 0));
		}
		return out;
	}

	public static BouquetScoring.Style style(BouquetData data) {
		return BouquetScoring.style(scoring(data), GardenColors.get());
	}

	public static int score(BouquetData data) {
		return BouquetScoring.score(scoring(data), GardenColors.get());
	}

	/** 市場で売る時の倍率（設計書 11.3）。 */
	public static double marketValue(BouquetData data) {
		List<BouquetScoring.Flower> flowers = scoring(data);
		double[] factors = new double[flowers.size()];
		for (int i = 0; i < factors.length; i++) {
			BouquetScoring.Flower f = flowers.get(i);
			factors[i] = MarketValue.cutFlower(BouquetScoring.rarity(f.key(), GardenColors.get()), f.registered());
		}
		return MarketValue.bouquet(factors, BouquetScoring.score(flowers, GardenColors.get()));
	}

	/** {@code index} 本目の花の着色の色（0xRRGGBB）。その花が無ければ {@code -1}。 */
	public static int petalColor(BouquetData data, int index, float shift) {
		if (data == null || index < 0 || index >= data.flowers().size()) return -1;
		VarietyKey key = data.flowers().get(index).key();
		if (key == null) return -1;
		return SpecialTint.apply(GardenColors.get().rgb(key.color(), key.depth()), key.special(), shift);
	}

	/** 説明：点（{@code withScore} の時）と、入っている花（1本1行。名前付き品種なら名前、登録品種なら名簿の名前）。 */
	public static void describe(BouquetData data, boolean withScore, Consumer<Component> tooltip) {
		if (data == null) return;
		if (withScore) tooltip.accept(Component.translatable("tooltip.ak_garden.bouquet.score", score(data)).withStyle(ChatFormatting.GRAY));
		for (BouquetData.Flower f : data.flowers()) {
			VarietyKey key = f.key();
			if (key == null) continue;
			MutableComponent line = Component.literal(" ").append(FlowerText.describe(key)).withStyle(ChatFormatting.GRAY);
			NamedVarieties.Named named = NamedVarieties.nameFor(key);
			if (named != null) line.append(" ").append(named.name().copy().withStyle(ChatFormatting.GOLD));
			MutableComponent label = f.registered() > 0 ? SyncedRegistry.label(f.registered()) : null;
			if (label != null) line.append(" ").append(label);
			tooltip.accept(line);
		}
	}
}
