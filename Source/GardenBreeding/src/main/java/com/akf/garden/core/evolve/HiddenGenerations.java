package com.akf.garden.core.evolve;

import com.akf.garden.core.genome.Genome;
import com.akf.garden.core.inherit.Breeding;
import com.akf.garden.core.inherit.CrossoverSettings;
import com.akf.garden.core.inherit.MutationRates;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.ToIntFunction;
import java.util.random.RandomGenerator;

/**
 * 裏で進む世代（設計書 4.6.2）：種ができる時に、小さな集団を何世代か回して、最後に残った子を種にする。
 * 遺伝的アルゴリズムの1回分の計算そのもの。
 *
 * <ol>
 *   <li>最初の世代：親から子を集団の数だけ作る。親が3〜4株なら、組を (1,2)・(1,3)・(1,4)・(2,3)・(2,4)・(3,4) の順にくり返す</li>
 *   <li>次の世代：一番点数の高い株をそのまま残し、残りは点数に比べた重みで選んだ2株（できるだけ別の株）から1株ずつ作る</li>
 *   <li>最後：最後の世代を点数の高い順に並べ、上から取る</li>
 * </ol>
 * 変異の印はそのまま受け継ぐ。点数（適合度・目標への近さ）は外から渡す。
 */
public final class HiddenGenerations {
	private HiddenGenerations() {
	}

	/**
	 * 集団の決まり（設計書 8.2）。
	 *
	 * @param population 集団の株の数（既定 8。2 以上）
	 * @param selection  選ばれやすさの強さ（既定 2。{@link FitnessSelection}）
	 */
	public record Settings(int population, double selection) {
		public static final Settings DEFAULT = new Settings(8, 2.0);

		public Settings {
			population = Math.max(2, Math.min(64, population));
			selection = Double.isNaN(selection) ? DEFAULT.selection : Math.max(0, selection);
		}
	}

	/** 最初の世代：親（2〜4株。1株なら自家受粉）から {@code size} 株を作る。 */
	public static List<Genome> firstGeneration(List<Genome> parents, int size, CrossoverSettings crossover, MutationRates rates,
											   RandomGenerator random) {
		if (parents.isEmpty()) throw new IllegalArgumentException("At least one parent is required");
		List<int[]> pairs = pairs(parents.size());
		List<Genome> out = new ArrayList<>(size);
		for (int i = 0; i < size; i++) {
			int[] pair = pairs.get(i % pairs.size());
			out.add(Breeding.child(parents.get(pair[0]), parents.get(pair[1]), crossover, rates, random));
		}
		return out;
	}

	/** 親の組の順：(0,1)・(0,2)・…・(1,2)・…。1株なら (0,0)。 */
	static List<int[]> pairs(int parents) {
		List<int[]> out = new ArrayList<>();
		for (int i = 0; i < parents; i++) {
			for (int j = i + 1; j < parents; j++) out.add(new int[] {i, j});
		}
		if (out.isEmpty()) out.add(new int[] {0, 0});
		return out;
	}

	/** 1世代進める。集団の数は変えない。 */
	public static List<Genome> next(List<Genome> population, ToIntFunction<Genome> score, Settings settings, CrossoverSettings crossover,
									MutationRates rates, RandomGenerator random) {
		int[] scores = scores(population, score);
		int best = 0;
		for (int i = 1; i < scores.length; i++) {
			if (scores[i] > scores[best]) best = i;
		}
		List<Genome> out = new ArrayList<>(population.size());
		out.add(population.get(best));
		while (out.size() < population.size()) {
			int a = FitnessSelection.pickIndex(scores, settings.selection(), random, -1);
			int b = FitnessSelection.pickIndex(scores, settings.selection(), random, a);
			out.add(Breeding.child(population.get(a), population.get(b), crossover, rates, random));
		}
		return out;
	}

	/** 点数の高い順に {@code count} 株（同じ点数なら集団の順）。 */
	public static List<Genome> best(List<Genome> population, ToIntFunction<Genome> score, int count) {
		int[] scores = scores(population, score);
		List<Integer> order = new ArrayList<>(population.size());
		for (int i = 0; i < population.size(); i++) order.add(i);
		order.sort(Comparator.comparingInt((Integer i) -> scores[i]).reversed());
		List<Genome> out = new ArrayList<>(Math.max(0, count));
		for (int i = 0; i < order.size() && out.size() < count; i++) out.add(population.get(order.get(i)));
		return out;
	}

	/**
	 * まとめて回す：最初の世代を作り、{@code generations} 世代進めて、上から {@code count} 株を返す。
	 * {@code generations} が 0 なら、最初の世代の上から返す（選ばずに返すなら {@link #firstGeneration} を使う）。
	 */
	public static List<Genome> run(List<Genome> parents, int generations, int count, ToIntFunction<Genome> score, Settings settings,
								   CrossoverSettings crossover, MutationRates rates, RandomGenerator random) {
		List<Genome> population = firstGeneration(parents, Math.max(settings.population(), count), crossover, rates, random);
		for (int g = 0; g < generations; g++) population = next(population, score, settings, crossover, rates, random);
		return best(population, score, count);
	}

	private static int[] scores(List<Genome> population, ToIntFunction<Genome> score) {
		int[] out = new int[population.size()];
		for (int i = 0; i < out.length; i++) out[i] = score.applyAsInt(population.get(i));
		return out;
	}
}
