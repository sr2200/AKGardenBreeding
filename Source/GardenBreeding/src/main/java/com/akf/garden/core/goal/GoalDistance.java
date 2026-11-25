package com.akf.garden.core.goal;

import com.akf.garden.core.appearance.ColorMap;
import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.fitness.Adaptation;
import com.akf.garden.core.genome.Genome;
import com.akf.garden.core.genome.Locus;

/**
 * 目標への近さ（0〜100%、設計書 4.9）。書いた項目ごとに 0〜1 の点を出し、その平均 × 100 を四捨五入する。
 *
 * <table>
 *   <tr><th>項目</th><th>合っている</th><th>少し違う</th><th>違う</th></tr>
 *   <tr><td>色</td><td>1</td><td>色素が1つだけ違う：0.5</td><td>2つ以上：0</td></tr>
 *   <tr><td>濃さ・大きさ</td><td>1</td><td>1段違う：0.5</td><td>2段：0</td></tr>
 *   <tr><td>形・模様</td><td>1</td><td>—</td><td>0</td></tr>
 *   <tr><td>強めたい適応</td><td>足し算 4 以上で 1</td><td>足し算 ÷ 4</td><td>0 で 0</td></tr>
 * </table>
 * 見た目が合っていても、その形質の遺伝子が純系でない時は {@link #NOT_FIXED} にする（固めるほど近くなる）。
 * 濃さの「ふつう」は Dd でしか出ないので純系かは見ない。見るのは遺伝子から決まる見た目だけ（咲いた時の大きさの変化は見ない）。
 */
public final class GoalDistance {
	/** 何も書いていない札の近さ。 */
	public static final int FULL = 100;
	/** 見た目は合っているが、純系でない時の点。 */
	public static final double NOT_FIXED = 0.8;
	/** 少し違う時の点。 */
	public static final double NEAR = 0.5;
	/** 強めたい適応で、満点になる足し算。 */
	public static final int STRONG = 4;

	private static final Locus[] PIGMENTS = {Locus.RED, Locus.YELLOW, Locus.BLUE};

	private GoalDistance() {
	}

	/** 目標への近さ（0〜100）。 */
	public static int closeness(Goal goal, Genome genome, ColorMap colors) {
		if (goal == null || goal.itemCount() == 0) return FULL;
		Phenotype p = Phenotype.of(genome);
		double sum = 0;
		if (goal.color() != null) sum += color(goal.color(), p, genome, colors);
		if (goal.depth() != null) sum += steps(goal.depth().ordinal(), p.depth().ordinal(), true);
		if (goal.size() != null) {
			sum += steps(goal.size().ordinal(), p.size().ordinal(), genome.isPure(Locus.SIZE1) && genome.isPure(Locus.SIZE2));
		}
		if (goal.form() != null) sum += goal.form() == p.form() ? fixed(genome.isPure(Locus.FORM)) : 0;
		if (goal.pattern() != null) sum += goal.pattern() == p.pattern() ? fixed(genome.isPure(Locus.PATTERN)) : 0;
		for (Adaptation a : goal.strengthen()) sum += Math.min(1.0, genome.sum(a.locus()) / (double) STRONG);
		return (int) Math.round(sum / goal.itemCount() * 100);
	}

	private static double color(String target, Phenotype p, Genome genome, ColorMap colors) {
		int want = colors.pigmentsOf(target);
		if (want < 0) return 0;
		int differ = Integer.bitCount((want ^ p.pigments()) & 7);
		if (differ == 0) {
			boolean pure = true;
			for (Locus locus : PIGMENTS) pure &= genome.isPure(locus);
			return fixed(pure);
		}
		return differ == 1 ? NEAR : 0;
	}

	private static double steps(int want, int have, boolean pure) {
		int d = Math.abs(want - have);
		if (d == 0) return fixed(pure);
		return d == 1 ? NEAR : 0;
	}

	private static double fixed(boolean pure) {
		return pure ? 1.0 : NOT_FIXED;
	}
}
