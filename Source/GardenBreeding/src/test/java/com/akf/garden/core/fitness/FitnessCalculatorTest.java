package com.akf.garden.core.fitness;

import com.akf.garden.core.genome.Genome;
import com.akf.garden.core.genome.GenomeNotation;
import com.akf.garden.core.kinship.InbreedingEffect;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** 設計書 4.5.2 の適合度の計算。適応の遺伝子は「暑さ 寒さ 乾き 湿り 日陰 丈夫さ」の順。 */
class FitnessCalculatorTest {
	private static final Environment DESERT = new Environment(6, 0, 5, 0, 6);
	private static final Environment SNOW = new Environment(0, 5, 0, 0, 6);

	/** 1組の適応の遺伝子だけを変えた株（両方の組が同じ）。 */
	private static Genome plant(String adapt) {
		return GenomeNotation.parseGenome("RybD-SLlPn-" + adapt);
	}

	private static int fitness(Genome genome, Environment env) {
		return FitnessCalculator.calculate(genome, env, 0).value();
	}

	@Test
	void wildFlowerAtHomeIsGood() {
		assertEquals(88, fitness(plant("000001"), Environment.MILD));
		// 砂漠の花（暑さ 3+3・乾き 3+2）は砂漠でよく合う
		Genome desertFlower = GenomeNotation.parseGenome("RybD-SLlPn-303001/RybD-SLlPn-302001");
		assertEquals(88, fitness(desertFlower, DESERT));
		assertEquals(FitnessClass.GOOD, FitnessCalculator.calculate(desertFlower, DESERT, 0).fitnessClass());
	}

	@Test
	void wrongPlaceIsPoorButNotHopeless() {
		int f = fitness(plant("000001"), DESERT);
		assertEquals(88 - 11 * 6, f);
		assertEquals(FitnessClass.LOW, FitnessClass.of(f));
		assertEquals(FitnessClass.FAIR, FitnessClass.of(fitness(plant("000001"), SNOW)));
	}

	@Test
	void lackingReasonsAreListed() {
		Fitness f = FitnessCalculator.calculate(plant("000001"), SNOW, 0);
		assertEquals(1, f.misfits().size());
		Fitness.Misfit m = f.misfits().getFirst();
		assertEquals(Adaptation.COLD, m.adaptation());
		assertTrue(m.lacking());
		assertEquals(5, m.amount());
		assertTrue(FitnessCalculator.calculate(plant("000001"), Environment.MILD, 0).misfits().isEmpty());
	}

	@Test
	void tooMuchToleranceCostsALittle() {
		// 暑さ 6 の株は、暖かくも寒くもない所で 6 - 0 - 2 = 4 だけ強すぎる
		Fitness f = FitnessCalculator.calculate(plant("300001"), Environment.MILD, 0);
		assertEquals(88 - 4 * 4, f.value());
		assertFalse(f.misfits().getFirst().lacking());
		// ゆとりの中（足し算 2）なら減点しない
		assertEquals(88, fitness(plant("100001"), Environment.MILD));
	}

	@Test
	void strengthenedAdaptationsAreNotPenalised() {
		Fitness f = FitnessCalculator.calculate(plant("300001"), Environment.MILD, 0, FitnessCalculator.Weights.DEFAULT,
				InbreedingEffect.DEFAULT, Set.of(Adaptation.HEAT));
		assertEquals(88, f.value());
	}

	@Test
	void noPlantIsGoodEverywhere() {
		Genome allRound = plant("333301");
		Genome desertFlower = GenomeNotation.parseGenome("RybD-SLlPn-303001/RybD-SLlPn-302001");
		Genome snowFlower = GenomeNotation.parseGenome("RybD-SLlPn-030001/RybD-SLlPn-020001");
		assertTrue(fitness(allRound, DESERT) < fitness(desertFlower, DESERT));
		assertTrue(fitness(allRound, SNOW) < fitness(snowFlower, SNOW));
		assertTrue(fitness(allRound, Environment.MILD) < fitness(plant("000001"), Environment.MILD));
	}

	@Test
	void hardinessRaisesAndInbreedingLowers() {
		assertEquals(82, fitness(plant("000000"), Environment.MILD));
		assertEquals(100, fitness(plant("000003"), Environment.MILD));
		Genome g = plant("000001");
		assertEquals(88, FitnessCalculator.calculate(g, Environment.MILD, 49).value());
		assertEquals(85, FitnessCalculator.calculate(g, Environment.MILD, 50).value());
		assertEquals(82, FitnessCalculator.calculate(g, Environment.MILD, 75).value());
		assertEquals(88, FitnessCalculator.calculate(g, Environment.MILD, 75, FitnessCalculator.Weights.DEFAULT,
				InbreedingEffect.OFF, Set.of()).value());
	}

	@Test
	void darkPlacesNeedShade() {
		Environment room = new Environment(0, 0, 0, 0, 2);
		Fitness f = FitnessCalculator.calculate(plant("000001"), room, 0);
		assertEquals(88 - 4 * 6, f.value());
		assertEquals(Adaptation.SHADE, f.misfits().getFirst().adaptation());
		assertEquals(88, fitness(plant("000021"), room));
	}

	@Test
	void stayInRange() {
		assertEquals(0, fitness(plant("000000"), new Environment(6, 0, 6, 0, 0)));
	}
}
