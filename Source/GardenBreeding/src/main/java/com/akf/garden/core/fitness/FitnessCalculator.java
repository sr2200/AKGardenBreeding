package com.akf.garden.core.fitness;

import com.akf.garden.core.genome.Genome;
import com.akf.garden.core.genome.Locus;
import com.akf.garden.core.kinship.InbreedingEffect;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 適合度の計算（設計書 4.5.2）：株の適応の遺伝子と、植わっている所の環境の値から、0〜100 を出す。
 *
 * <pre>
 *   適合度 = 基本 + 丈夫さ × 丈夫さの重み − 足りない分 × 足りない重み − 強すぎる分 × 強すぎる重み
 * </pre>
 * <ul>
 *   <li>足りない分：適応ごとに「環境の値 − 遺伝子の足し算」（0 未満は 0）</li>
 *   <li>強すぎる分：適応ごとに「遺伝子の足し算 − 環境の値 − ゆとり」（0 未満は 0）。何にでも強い株ができないようにする。
 *       {@code strengthened} に入れた適応（目標の札で「強めたい」と書いたもの。設計書 4.9）は数えない</li>
 *   <li>丈夫さ：遺伝子の足し算から、近交で弱った分を引く（設計書 4.7.2）</li>
 * </ul>
 */
public final class FitnessCalculator {
	private FitnessCalculator() {
	}

	public static Fitness calculate(Genome genome, Environment environment, int inbreeding) {
		return calculate(genome, environment, inbreeding, Weights.DEFAULT, InbreedingEffect.DEFAULT, Set.of());
	}

	public static Fitness calculate(Genome genome, Environment environment, int inbreeding, Weights weights,
									InbreedingEffect inbreedingEffect, Set<Adaptation> strengthened) {
		int hardiness = Math.max(0, genome.sum(Locus.HARDINESS) - inbreedingEffect.hardinessPenalty(inbreeding));
		int score = weights.base + hardiness * weights.hardiness;
		List<Fitness.Misfit> misfits = new ArrayList<>();
		for (Adaptation a : Adaptation.values()) {
			int need = environment.need(a);
			int have = genome.sum(a.locus());
			int lack = Math.max(0, need - have);
			if (lack > 0) {
				score -= lack * weights.lack;
				misfits.add(new Fitness.Misfit(a, true, lack));
			}
			int excess = Math.max(0, have - need - weights.allowance);
			if (excess > 0 && !strengthened.contains(a)) {
				score -= excess * weights.excess;
				misfits.add(new Fitness.Misfit(a, false, excess));
			}
		}
		return new Fitness(Math.max(0, Math.min(100, score)), misfits);
	}

	/**
	 * 式の重み（設計書 4.5.2。データパック {@code strain} で系統ごとに変えられるようにするのは後で）。
	 * 既定では、土地にぴったりの野生の花（丈夫さ 2）が 88、とても合わない所（砂漠に平原の花）で 20 ほどになる。
	 *
	 * @param base      基本の点（既定 82）
	 * @param hardiness 丈夫さ 1 あたりの加点（既定 3）
	 * @param lack      足りない分 1 あたりの減点（既定 6）
	 * @param excess    強すぎる分 1 あたりの減点（既定 4）
	 * @param allowance 強すぎても減点しないゆとり（既定 2）
	 */
	public record Weights(int base, int hardiness, int lack, int excess, int allowance) {
		public static final Weights DEFAULT = new Weights(82, 3, 6, 4, 2);

		public Weights {
			base = Math.max(0, Math.min(100, base));
			hardiness = Math.max(0, hardiness);
			lack = Math.max(0, lack);
			excess = Math.max(0, excess);
			allowance = Math.max(0, allowance);
		}
	}
}
