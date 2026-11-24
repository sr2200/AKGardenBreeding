package com.akf.garden.core.inherit;

/**
 * 交叉の決まり（設計書 4.3）。
 *
 * @param rate      染色体1本ごとに、切る所を選ぶ確率（0〜1。既定 0.5）
 * @param cutPoints 1本で切る所の数（1 か 2。既定 1）
 */
public record CrossoverSettings(double rate, int cutPoints) {
	public static final CrossoverSettings DEFAULT = new CrossoverSettings(0.5, 1);

	public CrossoverSettings {
		rate = Double.isNaN(rate) ? DEFAULT.rate : Math.max(0, Math.min(1, rate));
		cutPoints = Math.max(1, Math.min(2, cutPoints));
	}
}
