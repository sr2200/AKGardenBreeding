package com.akf.garden.data;

import com.akf.garden.core.fitness.FitnessCalculator;
import com.akf.garden.core.inherit.CrossoverSettings;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.Map;
import java.util.Optional;

/**
 * 系統ごとの決まり（データパック {@code data/<名前空間>/ak_garden/strain/<系統>.json}。設計書 4.5.2・9.4）。
 * 交叉の確率・切る所の数と、適合度の式の重みを、系統ごとに設定の値から上書きする。書いていない項目は設定の値のまま。
 * ファイルの名前（パス）が系統の名前。サーバーでだけ使う。
 */
public final class StrainRules {
	/** 適合度の式の重み（どれも省ける）。 */
	public record WeightsOverride(Optional<Integer> base, Optional<Integer> hardiness, Optional<Integer> lack, Optional<Integer> excess,
								  Optional<Integer> allowance) {
		public static final Codec<WeightsOverride> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.intRange(0, 100).optionalFieldOf("base").forGetter(WeightsOverride::base),
				Codec.intRange(0, 20).optionalFieldOf("hardiness").forGetter(WeightsOverride::hardiness),
				Codec.intRange(0, 50).optionalFieldOf("lack").forGetter(WeightsOverride::lack),
				Codec.intRange(0, 50).optionalFieldOf("excess").forGetter(WeightsOverride::excess),
				Codec.intRange(0, 6).optionalFieldOf("allowance").forGetter(WeightsOverride::allowance)
		).apply(i, WeightsOverride::new));

		FitnessCalculator.Weights over(FitnessCalculator.Weights w) {
			return new FitnessCalculator.Weights(base.orElse(w.base()), hardiness.orElse(w.hardiness()), lack.orElse(w.lack()),
					excess.orElse(w.excess()), allowance.orElse(w.allowance()));
		}
	}

	/** データパックの1ファイル。 */
	public record Definition(Optional<Double> crossoverRate, Optional<Integer> crossoverCutPoints, Optional<WeightsOverride> fitnessWeights) {
		public static final Codec<Definition> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.doubleRange(0, 1).optionalFieldOf("crossover_rate").forGetter(Definition::crossoverRate),
				Codec.intRange(1, 2).optionalFieldOf("crossover_cut_points").forGetter(Definition::crossoverCutPoints),
				WeightsOverride.CODEC.optionalFieldOf("fitness_weights").forGetter(Definition::fitnessWeights)
		).apply(i, Definition::new));

		CrossoverSettings crossover(CrossoverSettings base) {
			return new CrossoverSettings(crossoverRate.orElse(base.rate()), crossoverCutPoints.orElse(base.cutPoints()));
		}

		FitnessCalculator.Weights weights(FitnessCalculator.Weights base) {
			return fitnessWeights.map(w -> w.over(base)).orElse(base);
		}
	}

	private static volatile Map<String, Definition> rules = Map.of();

	private StrainRules() {
	}

	public static void replace(Map<String, Definition> loaded) {
		rules = Map.copyOf(loaded);
	}

	/** その系統の交叉の決まり（{@code base} は設定の値）。 */
	public static CrossoverSettings crossover(String strain, CrossoverSettings base) {
		Definition d = strain == null ? null : rules.get(strain);
		return d == null ? base : d.crossover(base);
	}

	/** その系統の適合度の式の重み（{@code base} は設定の値）。 */
	public static FitnessCalculator.Weights weights(String strain, FitnessCalculator.Weights base) {
		Definition d = strain == null ? null : rules.get(strain);
		return d == null ? base : d.weights(base);
	}
}
