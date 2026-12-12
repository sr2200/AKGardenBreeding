package com.akf.garden.core.show;

/**
 * AK Trade Expansion の市場で売る時の倍率（設計書 11.3）。市場の売値にこれを掛けた値段で1個ずつ売れる。
 * クライアントのプレビューでも同じ答えにするため、数は設定にせずここに置く。
 */
public final class MarketValue {
	/** 珍しさ1点ごとに足す倍率。 */
	public static final double PER_RARITY = 0.3;
	/** 株・種の見える世代1つごとに足す倍率。 */
	public static final double PER_GENERATION = 0.02;
	/** 世代の分を数える上限（25 世代で 1.5 倍）。 */
	public static final int MAX_GENERATIONS = 25;
	/** 登録品種に掛ける倍率。 */
	public static final double REGISTERED = 1.5;

	private MarketValue() {
	}

	/** 切り花：1 ＋ 珍しさ × 0.3、登録品種ならさらに × 1.5。切り花は世代を持たない。 */
	public static double cutFlower(int rarity, boolean registered) {
		return rarityFactor(rarity) * (registered ? REGISTERED : 1.0);
	}

	/** 株・種：切り花と同じ倍率に、見える世代の分（1 ＋ 世代 × 0.02、25 世代まで）を掛ける。 */
	public static double plant(int rarity, int visibleGeneration, boolean registered) {
		int generations = Math.clamp(visibleGeneration, 0, MAX_GENERATIONS);
		return cutFlower(rarity, registered) * (1.0 + generations * PER_GENERATION);
	}

	/**
	 * 花束・花冠（設計書 11.3）：入れた花1本ずつの切り花の倍率の合計に、（1 ＋ 花束の点 ÷ 200）を掛ける。
	 *
	 * @param flowerFactors 花1本ずつの {@link #cutFlower} の倍率
	 * @param score         花束の点（0〜100、{@link BouquetScoring#score}）
	 */
	public static double bouquet(double[] flowerFactors, int score) {
		double sum = 0;
		for (double f : flowerFactors) sum += f;
		return sum * (1.0 + Math.clamp(score, 0, 100) / 200.0);
	}

	private static double rarityFactor(int rarity) {
		return 1.0 + Math.clamp(rarity, 0, Rarity.MAX) * PER_RARITY;
	}
}
