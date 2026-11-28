package com.akf.garden.core.inherit;

/**
 * 交叉の決まり（設計書 4.3）。
 *
 * @param gapRate 遺伝子と遺伝子の間（隙間）1つごとに、切れる確率（0〜0.5。既定 0.15）。
 *                0.5 で、どの遺伝子も別の染色体と同じように分かれる
 */
public record CrossoverSettings(double gapRate) {
	public static final double MAX_GAP_RATE = 0.5;
	public static final CrossoverSettings DEFAULT = new CrossoverSettings(0.15);

	public CrossoverSettings {
		gapRate = Double.isNaN(gapRate) ? 0.15 : Math.max(0, Math.min(MAX_GAP_RATE, gapRate));
	}

	/** 間の隙間が {@code gaps} 個ある2つの遺伝子が、子に渡る1組で分かれる確率。 */
	public double splitChance(int gaps) {
		return (1 - Math.pow(1 - 2 * gapRate, gaps)) / 2;
	}
}
