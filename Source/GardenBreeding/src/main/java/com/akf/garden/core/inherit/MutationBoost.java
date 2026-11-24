package com.akf.garden.core.inherit;

/**
 * 変異の倍率（設計書 4.4.2）。
 *
 * @param below50    種ができる花（母）の適合度が 50 未満の時の倍率（既定 2）
 * @param below30    同じく 30 未満の時の倍率（既定 3。50 未満の倍率の代わりに使う）
 * @param fertilizer 変わり咲きの肥料をまいた花壇の土で受粉した時の倍率（既定 3）
 * @param cap        全部の倍率を掛け合わせた時の上限（既定 5）
 */
public record MutationBoost(double below50, double below30, double fertilizer, double cap) {
	public static final MutationBoost DEFAULT = new MutationBoost(2, 3, 3, 5);

	public MutationBoost {
		below50 = atLeastOne(below50);
		below30 = atLeastOne(below30);
		fertilizer = atLeastOne(fertilizer);
		cap = atLeastOne(cap);
	}

	private static double atLeastOne(double v) {
		return Double.isNaN(v) ? 1 : Math.max(1, v);
	}

	/**
	 * 倍率を出す。
	 *
	 * @param motherFitness 母の適合度（0〜100）
	 * @param fertilized    変わり咲きの肥料が効いているか
	 */
	public double multiplier(int motherFitness, boolean fertilized) {
		double m = motherFitness < 30 ? below30 : motherFitness < 50 ? below50 : 1;
		if (fertilized) m *= fertilizer;
		return Math.min(cap, m);
	}
}
