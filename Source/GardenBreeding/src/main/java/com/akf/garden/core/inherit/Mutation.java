package com.akf.garden.core.inherit;

import com.akf.garden.core.genome.Haplotype;
import com.akf.garden.core.genome.Locus;

import java.util.random.RandomGenerator;

/**
 * 突然変異（設計書 4.4）：子に渡す1組の遺伝子を、遺伝子1つごとに確率で書き換える。書き換えた遺伝子には印を付ける。
 *
 * <ul>
 *   <li>あるか無いかの遺伝子：入れ替わり（R → r、s → S など）</li>
 *   <li>特別：n の時だけ、まれに G か Lu（半々）に変わる。G・Lu は変異では n に戻らない</li>
 *   <li>適応の遺伝子：±1（0〜3 の範囲。端にある時は内側へ）</li>
 * </ul>
 */
public final class Mutation {
	private Mutation() {
	}

	public static Haplotype apply(Haplotype haplotype, MutationRates rates, RandomGenerator random) {
		Haplotype.Builder b = new Haplotype.Builder(haplotype);
		for (Locus locus : Locus.values()) {
			int value = b.get(locus);
			switch (locus.kind()) {
				case BINARY -> {
					if (random.nextDouble() < rates.flip()) {
						b.set(locus, 1 - value).mark(locus);
					}
				}
				case SPECIAL -> {
					if (value == Locus.SPECIAL_NONE && random.nextDouble() < rates.rare()) {
						b.set(locus, random.nextBoolean() ? Locus.SPECIAL_RAINBOW : Locus.SPECIAL_GLOW).mark(locus);
					}
				}
				case LEVEL -> {
					if (random.nextDouble() < rates.drift()) {
						int max = locus.kind().maxValue();
						int step = random.nextBoolean() ? 1 : -1;
						if (value + step < 0 || value + step > max) step = -step;
						b.set(locus, value + step).mark(locus);
					}
				}
			}
		}
		return b.build();
	}
}
