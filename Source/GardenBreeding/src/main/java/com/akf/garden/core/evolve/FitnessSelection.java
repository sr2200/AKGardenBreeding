package com.akf.garden.core.evolve;

import java.util.List;
import java.util.function.ToIntFunction;
import java.util.random.RandomGenerator;

/**
 * 適合度で選ぶ抽選（設計書 4.5.5）：点数の高いものほど選ばれやすい。重みは「点数 ^ 強さ」（点数が 0 でも 1 として、
 * いつも少しは選ばれる）。強さ 0 なら全部同じ重み、1 なら点数に比べた重み。
 */
public final class FitnessSelection {
	/** 選ばれやすさの強さの既定値。 */
	public static final double DEFAULT_STRENGTH = 1.0;

	private FitnessSelection() {
	}

	/** {@code candidates} から1つ選ぶ。空なら {@code null}。 */
	public static <T> T pick(List<T> candidates, ToIntFunction<T> score, double strength, RandomGenerator random) {
		if (candidates.isEmpty()) return null;
		double s = Double.isNaN(strength) ? DEFAULT_STRENGTH : Math.max(0, strength);
		double[] weights = new double[candidates.size()];
		double total = 0;
		for (int i = 0; i < weights.length; i++) {
			weights[i] = Math.pow(Math.max(1, score.applyAsInt(candidates.get(i))), s);
			total += weights[i];
		}
		double r = random.nextDouble() * total;
		for (int i = 0; i < weights.length; i++) {
			r -= weights[i];
			if (r < 0) return candidates.get(i);
		}
		return candidates.getLast();
	}
}
