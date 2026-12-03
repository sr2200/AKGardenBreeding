package com.akf.garden.breeding;

import com.akf.garden.component.GenomeData;
import com.akf.garden.core.fitness.Environment;
import com.akf.garden.core.fitness.LandStreak;
import com.akf.garden.core.fitness.LastBloom;
import com.akf.garden.core.genome.Genome;
import com.akf.garden.core.genome.GenomeNotation;
import com.akf.garden.core.goal.Goal;
import com.akf.garden.core.inherit.MutationRates;
import com.akf.garden.core.kinship.Ancestors;
import com.akf.garden.data.GardenColors;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.SplittableRandom;
import java.util.function.ToIntFunction;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 設計書 4.6.2・4.8.1・5.1.3：育種の苗床の集団。親の選び方・世代の数・遅れて進める計算・できる種の付加情報。
 * 突然変異は切っておく。
 */
class BreedingBedRunTest {
	private static final String PLAINS = "minecraft:plains";
	private static final long START = 1000L;
	private MutationRates mutation;

	@BeforeEach
	void noMutation() {
		mutation = GardenRules.MUTATION;
		GardenRules.MUTATION = MutationRates.NONE;
		GardenColors.replace(null);
	}

	@AfterEach
	void restore() {
		GardenRules.MUTATION = mutation;
	}

	private static GenomeData plant(String genome, long id) {
		return new GenomeData(GenomeData.FORMAT, GenomeNotation.parseGenome(genome), 1, 1, id, Ancestors.NONE);
	}

	private static BreedingBedRun start(List<GenomeData> parents, int mulch, long seed) {
		return BreedingBedRun.start("tulip", parents, mulch, Environment.MILD, PLAINS, START, new SplittableRandom(seed));
	}

	private static List<GenomeData> twoParents() {
		return List.of(plant("RybD-SLlPn-111111", 1L), plant("rYbD-SLlPn-111111", 2L));
	}

	@Test
	void needsTwoParents() {
		assertThrows(IllegalArgumentException.class, () -> start(List.of(plant("RybD-SLlPn-111111", 1L)), 1, 1));
	}

	/** いちばん血の近い組（同じ株の番号どうし）を父と母にする。自家受粉と同じに近交が上がる。 */
	@Test
	void closestPairBecomesFatherAndMother() {
		GenomeData a = plant("RybD-SLlPn-111111", 1L);
		GenomeData b = plant("rYbD-SLlPn-111111", 2L);
		GenomeData aCutting = plant("RybD-SLlPn-111111", 1L);
		BreedingBedRun run = start(List.of(a, b, aCutting), 1, 1);
		assertEquals(1L, run.template().ancestors().father().plantId());
		assertEquals(1L, run.template().ancestors().mother().plantId());
		assertEquals(50, run.template().inbreeding());

		BreedingBedRun outcross = start(twoParents(), 1, 1);
		assertEquals(1L, outcross.template().ancestors().father().plantId());
		assertEquals(2L, outcross.template().ancestors().mother().plantId());
		assertEquals(0, outcross.template().inbreeding());
	}

	@Test
	void templateTakesTheHighestGenerations() {
		GenomeData young = plant("RybD-SLlPn-111111", 1L);
		GenomeData old = new GenomeData(GenomeData.FORMAT, GenomeNotation.parseGenome("rYbD-SLlPn-111111"), 4, 9, 2L, Ancestors.NONE);
		BreedingBedRun run = start(List.of(young, old), 1, 1);
		assertEquals(5, run.template().visibleGeneration());
		assertEquals(10, run.template().totalGeneration());
	}

	/** 世代の数は 基本 ＋ 腐葉土。腐葉土は 1〜{@link GardenRules#BED_MAX_MULCH} に収める。 */
	@Test
	void targetIsBasePlusMulchWithinRange() {
		int base = GardenRules.BED_BASE_GENERATIONS;
		assertEquals(base + 1, start(twoParents(), 0, 1).target());
		assertEquals(base + 1, start(twoParents(), -5, 1).target());
		assertEquals(base + 3, start(twoParents(), 3, 1).target());
		assertEquals(base + GardenRules.BED_MAX_MULCH, start(twoParents(), GardenRules.BED_MAX_MULCH, 1).target());
		assertEquals(base + GardenRules.BED_MAX_MULCH, start(twoParents(), 99, 1).target());
	}

	@Test
	void populationHasTheConfiguredSize() {
		assertEquals(GardenRules.HIDDEN.population(), start(twoParents(), 1, 1).population().size());
	}

	@Test
	void dueCountsWholeGenerationsAndStopsAtTarget() {
		BreedingBedRun run = start(twoParents(), 2, 1);
		int per = GardenRules.BED_TICKS_PER_GENERATION;
		assertEquals(0, run.due(0), "time before the start");
		assertEquals(0, run.due(START));
		assertEquals(0, run.due(START + per - 1));
		assertEquals(1, run.due(START + per));
		assertEquals(2, run.due(START + 2L * per + 1));
		assertEquals(run.target(), run.due(START + 1000L * per));
		assertEquals(run.target(), run.due(Long.MAX_VALUE));
	}

	@Test
	void progressWithinAGeneration() {
		BreedingBedRun run = start(twoParents(), 2, 1);
		int per = GardenRules.BED_TICKS_PER_GENERATION;
		assertEquals(0, run.progress(START - 500), "time before the start");
		assertEquals(0, run.progress(START));
		assertEquals(50, run.progress(START + per / 2));
		assertEquals(0, run.progress(START + per));
		assertEquals(100, run.advance(run.target(), Goal.ANY, Environment.MILD, new SplittableRandom(2)).progress(START));
	}

	@Test
	void advanceStopsAtTargetAndDoesNotGoBack() {
		BreedingBedRun run = start(twoParents(), 1, 1);
		SplittableRandom random = new SplittableRandom(3);
		assertSame(run, run.advance(0, Goal.ANY, Environment.MILD, random), "nothing to do");
		assertSame(run, run.advance(-1, Goal.ANY, Environment.MILD, random));
		BreedingBedRun two = run.advance(2, Goal.ANY, Environment.MILD, random);
		assertEquals(2, two.done());
		assertFalse(two.finished());
		assertSame(two, two.advance(1, Goal.ANY, Environment.MILD, random), "does not go back");
		BreedingBedRun all = two.advance(999, Goal.ANY, Environment.MILD, random);
		assertEquals(run.target(), all.done());
		assertTrue(all.finished());
		assertEquals(run.population().size(), all.population().size());
		assertEquals(run.started(), all.started());
	}

	@Test
	void seedsAreBestFirstAndCarryTheHiddenGenerations() {
		BreedingBedRun run = start(twoParents(), 1, 1);
		run = run.advance(run.target(), Goal.ANY, Environment.MILD, new SplittableRandom(4));
		ToIntFunction<Genome> score = run.score(Goal.ANY, Environment.MILD);
		for (long seed = 0; seed < 30; seed++) {
			List<GenomeData> seeds = run.seeds(Goal.ANY, Environment.MILD, new SplittableRandom(seed));
			assertTrue(seeds.size() >= 1 && seeds.size() <= 4, "seeds " + seeds.size());
			for (int i = 1; i < seeds.size(); i++) {
				assertTrue(score.applyAsInt(seeds.get(i - 1).genome()) >= score.applyAsInt(seeds.get(i).genome()), "not best first");
			}
			for (GenomeData s : seeds) {
				assertEquals(run.target(), s.hiddenGenerations());
				assertEquals(2, s.visibleGeneration());
				assertEquals(2 + run.target(), s.totalGeneration());
				assertEquals(0L, s.plantId(), "a seed has no plant id yet");
			}
		}
	}

	/** 苗床の場所でよく合う親なら、種は「合う」の数 ＋ 1 より少なくならない。 */
	@Test
	void fitParentsGiveMoreSeeds() {
		BreedingBedRun run = start(twoParents(), 1, 1);
		assertTrue(run.fitness() >= 80, "fitness " + run.fitness());
		for (long seed = 0; seed < 30; seed++) {
			int n = run.seeds(Goal.ANY, Environment.MILD, new SplittableRandom(seed)).size();
			assertTrue(n >= 3 && n <= 4, "seeds " + n);
		}
	}

	/** 登録品種の親と見た目が同じで純系の子は、その親の登録番号を受け継ぐ。入れた順に見る。 */
	@Test
	void pureSeedsInheritTheRegistration() {
		GenomeData first = plant("RybD-SLLPn-111111", 1L).withRegistered(7);
		GenomeData second = plant("RybD-SLLPn-111111", 2L).withRegistered(9);
		BreedingBedRun run = start(List.of(first, second), 1, 1);
		assertEquals(2, run.registered().size());
		run = run.advance(run.target(), Goal.ANY, Environment.MILD, new SplittableRandom(5));
		for (GenomeData s : run.seeds(Goal.ANY, Environment.MILD, new SplittableRandom(6))) assertEquals(7, s.registered());

		BreedingBedRun plain = start(List.of(plant("RybD-SLLPn-111111", 1L), plant("RybD-SLLPn-111111", 2L)), 1, 1);
		assertTrue(plain.registered().isEmpty());
		plain = plain.advance(plain.target(), Goal.ANY, Environment.MILD, new SplittableRandom(5));
		for (GenomeData s : plain.seeds(Goal.ANY, Environment.MILD, new SplittableRandom(6))) assertEquals(0, s.registered());
	}

	/** 土地の続きは、苗床と同じ土地で最後に咲いた親のうち、見える世代の続きが長いものを引き継ぐ。 */
	@Test
	void landStreakComesFromParentsThatBloomedHere() {
		GenomeData here = plant("RybD-SLlPn-111111", 1L).withLastBloom(new LastBloom(PLAINS, 90, new LandStreak(PLAINS, 2, 3)));
		GenomeData longer = plant("rYbD-SLlPn-111111", 2L).withLastBloom(new LastBloom(PLAINS, 90, new LandStreak(PLAINS, 4, 4)));
		GenomeData elsewhere = plant("rYbD-SLlPn-111111", 3L).withLastBloom(
				new LastBloom("minecraft:desert", 90, new LandStreak("minecraft:desert", 9, 9)));

		assertEquals(new LandStreak(PLAINS, 4, 4), start(List.of(here, longer), 1, 1).template().landStreak());
		assertEquals(new LandStreak(PLAINS, 2, 3), start(List.of(here, elsewhere), 1, 1).template().landStreak());
		assertEquals(new LandStreak(PLAINS, 0, 0), start(List.of(elsewhere, plant("RybD-SLlPn-111111", 4L)), 1, 1).template().landStreak(),
				"a streak from another land is not taken");

		BreedingBedRun run = start(List.of(here, elsewhere), 1, 1);
		run = run.advance(run.target(), Goal.ANY, Environment.MILD, new SplittableRandom(7));
		for (GenomeData s : run.seeds(Goal.ANY, Environment.MILD, new SplittableRandom(8))) {
			assertEquals(new LandStreak(PLAINS, 2, 3 + run.target()), s.landStreak(), "hidden generations count toward the total");
		}
	}

	@Test
	void constructorKeepsValuesInRange() {
		List<Genome> pop = List.of(GenomeNotation.parseGenome("RybD-SLlPn-111111"));
		GenomeData template = plant("RybD-SLlPn-111111", 0L);
		BreedingBedRun run = new BreedingBedRun("tulip", pop, -3, 0, 0L, template, 150, null);
		assertEquals(1, run.target());
		assertEquals(0, run.done());
		assertEquals(100, run.fitness());
		assertEquals(List.of(), run.registered());
		assertEquals(1, new BreedingBedRun("tulip", pop, 9, 1, 0L, template, -5, List.of()).done());
		assertEquals(0, new BreedingBedRun("tulip", pop, 0, 1, 0L, template, -5, List.of()).fitness());
		assertThrows(IllegalArgumentException.class, () -> new BreedingBedRun("tulip", List.of(), 0, 1, 0L, template, 50, List.of()));
	}

	@Test
	void codecRoundTrips() {
		GenomeData registered = plant("RybD-SLLPn-111111", 1L).withRegistered(3);
		BreedingBedRun run = start(List.of(registered, plant("rYbD-SLlPn-111111", 2L)), 2, 1);
		run = run.advance(2, Goal.ANY, Environment.MILD, new SplittableRandom(9));
		BreedingBedRun read = BreedingBedRun.CODEC.parse(JsonOps.INSTANCE, BreedingBedRun.CODEC.encodeStart(JsonOps.INSTANCE, run).getOrThrow())
				.getOrThrow();
		assertEquals(run, read);
	}
}
