package com.akf.garden.core.fitness;

import java.util.random.RandomGenerator;

/**
 * 適合度の効き方（設計書 4.5.3）。適合度の計算は段階4。それまでは {@link #NEUTRAL}（「合う」の真ん中）で呼ぶ。
 */
public final class FitnessEffect {
	/** 適合度がまだ分からない時の値（段階3。「合う」50〜79 の中）。 */
	public static final int NEUTRAL = 65;

	private FitnessEffect() {
	}

	/** 受粉1回でできる種の数：80 以上 2〜3個、50 以上 1〜2個、20 以上 0〜1個、20 未満 0個。 */
	public static int seedCount(int fitness, RandomGenerator random) {
		if (fitness >= 80) return 2 + random.nextInt(2);
		if (fitness >= 50) return 1 + random.nextInt(2);
		if (fitness >= 20) return random.nextInt(2);
		return 0;
	}
}
