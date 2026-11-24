package com.akf.garden.core.inherit;

/**
 * 突然変異の確率（遺伝子1つあたり。設計書 4.4）。
 *
 * @param flip  入れ替わり：見た目の遺伝子が反対になる（既定 0.5%）
 * @param drift 少しのずれ：適応の遺伝子が ±1 変わる（既定 2%）
 * @param rare  まれな遺伝子：特別の遺伝子が n から G か Lu に変わる（既定 0.05%）
 */
public record MutationRates(double flip, double drift, double rare) {
	public static final MutationRates DEFAULT = new MutationRates(0.005, 0.02, 0.0005);
	public static final MutationRates NONE = new MutationRates(0, 0, 0);

	public MutationRates {
		flip = clamp(flip);
		drift = clamp(drift);
		rare = clamp(rare);
	}

	private static double clamp(double p) {
		return Double.isNaN(p) ? 0 : Math.max(0, Math.min(1, p));
	}

	/** 倍率を掛けた確率（1 を超えない）。 */
	public MutationRates scaled(double multiplier) {
		return new MutationRates(flip * multiplier, drift * multiplier, rare * multiplier);
	}
}
