package com.akf.garden.core.evolve;

import com.akf.garden.core.fitness.Environment;
import com.akf.garden.core.fitness.FitnessCalculator;
import com.akf.garden.core.genome.Genome;
import com.akf.garden.core.genome.GenomeNotation;
import com.akf.garden.core.inherit.Breeding;
import com.akf.garden.core.inherit.CrossoverSettings;
import com.akf.garden.core.inherit.MutationRates;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.*;

/** 設計書 4.5.5・12.2：適合度の高い株ほど親に選ばれやすく、放っておくと庭の花が土地に合っていく。 */
class FitnessSelectionTest {
	@Test
	void higherScoresArePickedMoreOften() {
		SplittableRandom random = new SplittableRandom(1);
		List<Integer> scores = List.of(10, 90);
		int high = 0;
		for (int i = 0; i < 10_000; i++) {
			if (FitnessSelection.pick(scores, s -> s, 1.0, random) == 90) high++;
		}
		assertEquals(9000, high, 300);
	}

	@Test
	void strengthZeroIsEven() {
		SplittableRandom random = new SplittableRandom(2);
		List<Integer> scores = List.of(10, 90);
		int high = 0;
		for (int i = 0; i < 10_000; i++) {
			if (FitnessSelection.pick(scores, s -> s, 0, random) == 90) high++;
		}
		assertEquals(5000, high, 300);
	}

	@Test
	void zeroScoreCanStillBePicked() {
		SplittableRandom random = new SplittableRandom(3);
		boolean seen = false;
		for (int i = 0; i < 2000 && !seen; i++) seen = FitnessSelection.pick(List.of(0, 50), s -> s, 1.0, random) == 0;
		assertTrue(seen);
		assertNull(FitnessSelection.pick(List.<Integer>of(), s -> s, 1.0, random));
	}

	/**
	 * 少し寒さに強い花と砂漠の花を雪原の庭に混ぜて植え、適合度で選んだ父と母で子を作る、をくり返すと、
	 * 数世代で庭の平均の適合度が上がる（寒さに強い株が増える）。
	 */
	@Test
	void gardenAdaptsOverGenerations() {
		SplittableRandom random = new SplittableRandom(42);
		Environment snow = new Environment(0, 5, 0, 0, 6);
		List<Genome> garden = new ArrayList<>();
		for (int i = 0; i < 12; i++) {
			garden.add(GenomeNotation.parseGenome(i % 3 == 0 ? "RybD-SLlPn-020001/RybD-SLlPn-010001" : "RybD-SLlPn-303001/RybD-SLlPn-202001"));
		}
		double before = average(garden, snow);
		for (int generation = 0; generation < 12; generation++) {
			List<Genome> next = new ArrayList<>();
			for (int i = 0; i < garden.size(); i++) {
				Genome father = FitnessSelection.pick(garden, g -> fitness(g, snow), 1.0, random);
				Genome mother = FitnessSelection.pick(garden, g -> fitness(g, snow), 1.0, random);
				next.add(Breeding.child(father, mother, CrossoverSettings.DEFAULT, MutationRates.DEFAULT, random));
			}
			garden = next;
		}
		double after = average(garden, snow);
		assertTrue(after > before + 15, "before " + before + ", after " + after);
	}

	private static int fitness(Genome g, Environment env) {
		return FitnessCalculator.calculate(g, env, 0).value();
	}

	private static double average(List<Genome> garden, Environment env) {
		return garden.stream().mapToInt(g -> fitness(g, env)).average().orElse(0);
	}
}
