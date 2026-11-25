package com.akf.garden.core.evolve;

import com.akf.garden.core.appearance.ColorMap;
import com.akf.garden.core.appearance.Traits.Form;
import com.akf.garden.core.fitness.Environment;
import com.akf.garden.core.fitness.FitnessCalculator;
import com.akf.garden.core.genome.Genome;
import com.akf.garden.core.genome.GenomeNotation;
import com.akf.garden.core.goal.Goal;
import com.akf.garden.core.goal.GoalDistance;
import com.akf.garden.core.inherit.CrossoverSettings;
import com.akf.garden.core.inherit.MutationRates;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.SplittableRandom;
import java.util.function.ToIntFunction;

import static org.junit.jupiter.api.Assertions.*;

/** 設計書 4.6.2・12.2：裏で進む世代。苗床で回すと目標への近さが上がる。 */
class HiddenGenerationsTest {
	private static final HiddenGenerations.Settings SETTINGS = HiddenGenerations.Settings.DEFAULT;

	@Test
	void pairsCycleThroughParents() {
		assertEquals(1, HiddenGenerations.pairs(2).size());
		assertEquals(3, HiddenGenerations.pairs(3).size());
		assertEquals(6, HiddenGenerations.pairs(4).size());
		assertArrayEquals(new int[] {0, 0}, HiddenGenerations.pairs(1).getFirst());
		assertArrayEquals(new int[] {1, 2}, HiddenGenerations.pairs(4).get(3));
	}

	@Test
	void firstGenerationHasPopulationSize() {
		SplittableRandom random = new SplittableRandom(1);
		List<Genome> parents = List.of(GenomeNotation.parseGenome("RybD-SLlPn-000001"), GenomeNotation.parseGenome("rYbD-SLlPn-000001"),
				GenomeNotation.parseGenome("ryBD-SLlPn-000001"));
		List<Genome> first = HiddenGenerations.firstGeneration(parents, 8, CrossoverSettings.DEFAULT, MutationRates.NONE, random);
		assertEquals(8, first.size());
	}

	/** 一番点数の高い株は次の世代に必ず残る。 */
	@Test
	void bestIsKept() {
		SplittableRandom random = new SplittableRandom(2);
		Genome best = GenomeNotation.parseGenome("RYBD-sLLpn-333333");
		List<Genome> population = List.of(GenomeNotation.parseGenome("rybd-SLlPn-000000"), best, GenomeNotation.parseGenome("rybd-SLlPn-000001"));
		ToIntFunction<Genome> score = g -> g.equals(best) ? 100 : 1;
		List<Genome> next = HiddenGenerations.next(population, score, SETTINGS, CrossoverSettings.DEFAULT, MutationRates.NONE, random);
		assertEquals(3, next.size());
		assertSame(best, next.getFirst());
		assertEquals(List.of(best), HiddenGenerations.best(next, score, 1));
	}

	/**
	 * 八重（ss）を隠し持つ一重どうし（Ss × Ss）。1世代だけだと八重の純系は 1/4 ほどだが、目標「八重」で何世代か回すと、
	 * 上の種はほとんど八重になる。
	 */
	@Test
	void goalClosenessRisesInABed() {
		Goal doubleFlowers = Goal.ANY.withForm(Form.DOUBLE);
		Genome parent = GenomeNotation.parseGenome("RybD-SLlPn-000001/RybD-sLlPn-000001");
		ToIntFunction<Genome> score = g -> GoalDistance.closeness(doubleFlowers, g, ColorMap.DEFAULT);
		SplittableRandom random = new SplittableRandom(7);
		int oneGeneration = 0, bed = 0;
		int trials = 200;
		for (int t = 0; t < trials; t++) {
			Genome first = HiddenGenerations.firstGeneration(List.of(parent, parent), 1, CrossoverSettings.DEFAULT, MutationRates.NONE, random)
					.getFirst();
			oneGeneration += score.applyAsInt(first);
			Genome top = HiddenGenerations.run(List.of(parent, parent), 6, 1, score, SETTINGS, CrossoverSettings.DEFAULT, MutationRates.NONE, random)
					.getFirst();
			bed += score.applyAsInt(top);
		}
		assertTrue(oneGeneration / trials < 40, "one generation: " + oneGeneration / trials);
		assertTrue(bed / trials > 95, "bed: " + bed / trials);
	}

	/** 雪原で回すと、寒さに強い子が残る（適合度で選ぶ）。 */
	@Test
	void fitnessRisesWithHiddenGenerations() {
		Environment snow = new Environment(0, 5, 0, 0, 6);
		Genome cold = GenomeNotation.parseGenome("RybD-SLlPn-030001");
		Genome warm = GenomeNotation.parseGenome("RybD-SLlPn-000001");
		ToIntFunction<Genome> score = g -> FitnessCalculator.calculate(g, snow, 0).value();
		SplittableRandom random = new SplittableRandom(11);
		int none = 0, hidden = 0;
		int trials = 100;
		for (int t = 0; t < trials; t++) {
			none += score.applyAsInt(HiddenGenerations.firstGeneration(List.of(cold, warm), 1, CrossoverSettings.DEFAULT, MutationRates.DEFAULT, random)
					.getFirst());
			hidden += score.applyAsInt(HiddenGenerations.run(List.of(cold, warm), 3, 1, score, SETTINGS, CrossoverSettings.DEFAULT,
					MutationRates.DEFAULT, random).getFirst());
		}
		assertTrue(hidden > none, "hidden " + hidden / trials + " <= none " + none / trials);
	}
}
