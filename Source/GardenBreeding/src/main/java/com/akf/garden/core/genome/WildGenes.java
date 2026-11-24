package com.akf.garden.core.genome;

import com.akf.garden.core.fitness.Adaptation;
import com.akf.garden.core.fitness.Environment;

import java.util.random.RandomGenerator;

/**
 * 野生の花の遺伝子（設計書 4.2.3）。
 *
 * <ul>
 *   <li>見た目：1組は見た目どおり（{@code base}）、もう1組はところどころ見た目に出ない弱い遺伝子に替える
 *       （確率 {@code hiddenRecessive}、濃さは替えない）。大きさは足し算なので、もう1組の大きさは半々で決める</li>
 *   <li>適応：咲いている土地に合わせる。適応ごとに、環境の値（日陰は {@code 6 - 明るさ}）を2組に分けて持たせ
 *       （5 なら 3 と 2）、{@link #DRIFT} の確率で片方を ±1 ずらす。丈夫さは両方 {@code hardiness}</li>
 * </ul>
 */
public final class WildGenes {
	/** 適応の遺伝子を ±1 ずらす確率（適応1つごと）。 */
	public static final double DRIFT = 0.25;

	private WildGenes() {
	}

	public static Genome create(Haplotype base, Environment environment, int hardiness, double hiddenRecessive, RandomGenerator random) {
		Haplotype.Builder shown = new Haplotype.Builder(base.withMarks(0));
		Haplotype.Builder other = new Haplotype.Builder(base.withMarks(0));
		for (Locus locus : Locus.values()) {
			if (locus == Locus.SIZE1 || locus == Locus.SIZE2) {
				other.set(locus, random.nextBoolean() ? 1 : 0);
			} else if (locus.kind() == GeneKind.BINARY && locus != Locus.DEPTH && base.get(locus) == 1
					&& random.nextDouble() < hiddenRecessive) {
				other.set(locus, 0);
			}
		}
		for (Adaptation a : Adaptation.values()) {
			int need = environment.need(a);
			int high = (need + 1) / 2;
			int low = need / 2;
			boolean shownHigh = random.nextBoolean();
			int s = shownHigh ? high : low;
			int o = shownHigh ? low : high;
			if (random.nextDouble() < DRIFT) {
				int step = random.nextBoolean() ? 1 : -1;
				if (random.nextBoolean()) s += step;
				else o += step;
			}
			shown.set(a.locus(), s);
			other.set(a.locus(), o);
		}
		shown.set(Locus.HARDINESS, hardiness);
		other.set(Locus.HARDINESS, hardiness);
		Haplotype first = shown.build();
		Haplotype second = other.build();
		return random.nextBoolean() ? new Genome(first, second) : new Genome(second, first);
	}
}
