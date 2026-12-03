package com.akf.garden.core.inherit;

import com.akf.garden.core.evolve.HiddenGenerations;
import com.akf.garden.core.genome.Genome;
import com.akf.garden.core.genome.Haplotype;
import com.akf.garden.core.genome.Locus;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.random.RandomGenerator;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 設計書 4.3・4.4・12.2：でたらめな親で何度も試して、いつも成り立つ性質を見る。
 * 比（3:1・1:2:1・9:3:3:1）は {@link CrossoverTest} で見る。
 */
class InheritancePropertiesTest {
	private static final int TRIES = 2000;

	/** 範囲の中のでたらめな1組（印なし）。 */
	static Haplotype randomHaplotype(RandomGenerator random) {
		int[] values = new int[Locus.COUNT];
		for (Locus locus : Locus.values()) values[locus.index()] = random.nextInt(locus.kind().maxValue() + 1);
		return Haplotype.of(values);
	}

	static Genome randomGenome(RandomGenerator random) {
		return new Genome(randomHaplotype(random), randomHaplotype(random));
	}

	/** 同じ種（シード）の乱数なら、同じ子になる（遅れて計算する時に、結果が読み込みの順で変わらないように）。 */
	@Test
	void sameSeedGivesTheSameChild() {
		SplittableRandom parents = new SplittableRandom(1);
		for (int i = 0; i < 200; i++) {
			Genome father = randomGenome(parents), mother = randomGenome(parents);
			Genome a = Breeding.child(father, mother, CrossoverSettings.DEFAULT, MutationRates.DEFAULT, new SplittableRandom(i));
			Genome b = Breeding.child(father, mother, CrossoverSettings.DEFAULT, MutationRates.DEFAULT, new SplittableRandom(i));
			assertEquals(a, b);
		}
	}

	@Test
	void sameSeedGivesTheSameHiddenGenerations() {
		SplittableRandom parents = new SplittableRandom(2);
		List<Genome> start = List.of(randomGenome(parents), randomGenome(parents), randomGenome(parents));
		List<Genome> a = HiddenGenerations.run(start, 5, 3, g -> g.sum(Locus.HEAT), HiddenGenerations.Settings.DEFAULT, CrossoverSettings.DEFAULT,
				MutationRates.DEFAULT, new SplittableRandom(3));
		List<Genome> b = HiddenGenerations.run(start, 5, 3, g -> g.sum(Locus.HEAT), HiddenGenerations.Settings.DEFAULT, CrossoverSettings.DEFAULT,
				MutationRates.DEFAULT, new SplittableRandom(3));
		assertEquals(a, b);
	}

	/** 突然変異が無ければ、子の遺伝子はどれも、その位置で父か母が持っていた値。印も付かない。 */
	@Test
	void withoutMutationEveryGeneComesFromAParent() {
		SplittableRandom random = new SplittableRandom(4);
		for (int i = 0; i < TRIES; i++) {
			Genome father = randomGenome(random), mother = randomGenome(random);
			Genome child = Breeding.child(father, mother, CrossoverSettings.DEFAULT, MutationRates.NONE, random);
			for (Locus locus : Locus.values()) {
				int fromFather = child.father().get(locus);
				int fromMother = child.mother().get(locus);
				assertTrue(fromFather == father.father().get(locus) || fromFather == father.mother().get(locus), locus + " from father");
				assertTrue(fromMother == mother.father().get(locus) || fromMother == mother.mother().get(locus), locus + " from mother");
			}
			assertFalse(child.hasMarks());
		}
	}

	/** 純系どうし（どの位置も2組が同じ）で突然変異が無ければ、子は親と同じ。 */
	@Test
	void pureSelfingWithoutMutationKeepsThePlant() {
		SplittableRandom random = new SplittableRandom(5);
		for (int i = 0; i < 200; i++) {
			Genome pure = Genome.homozygous(randomHaplotype(random));
			assertEquals(pure, Breeding.child(pure, pure, CrossoverSettings.DEFAULT, MutationRates.NONE, random));
		}
	}

	/** 突然変異があっても、どの遺伝子も範囲の外に出ない。変わった遺伝子には印が付く。 */
	@Test
	void mutationStaysInRangeAndMarksWhatChanged() {
		SplittableRandom random = new SplittableRandom(6);
		MutationRates high = new MutationRates(0.3, 0.3, 0.3);
		for (int i = 0; i < TRIES; i++) {
			Haplotype before = randomHaplotype(random);
			Haplotype after = Mutation.apply(before, high, random);
			for (Locus locus : Locus.values()) {
				int v = after.get(locus);
				assertTrue(locus.kind().isValid(v), locus + " = " + v);
				if (v != before.get(locus)) assertTrue(after.isMarked(locus), locus + " changed without a mark");
			}
		}
	}

	/** 交叉の確率が 0 なら、渡す1組は染色体ごとに親のどちらかの組そのまま。 */
	@Test
	void noGapKeepsEachChromosomeWhole() {
		SplittableRandom random = new SplittableRandom(7);
		CrossoverSettings none = new CrossoverSettings(0);
		for (int i = 0; i < TRIES; i++) {
			Genome parent = randomGenome(random);
			Haplotype gamete = Crossover.gamete(parent, none, random);
			for (var type : com.akf.garden.core.genome.ChromosomeType.values()) {
				boolean likeFather = true, likeMother = true;
				for (Locus locus : type.loci()) {
					likeFather &= gamete.get(locus) == parent.father().get(locus);
					likeMother &= gamete.get(locus) == parent.mother().get(locus);
				}
				assertTrue(likeFather || likeMother, type + " was split");
			}
		}
	}

	/** 裏の世代の集団の数は、世代を進めても変わらない。 */
	@Test
	void populationSizeStaysTheSame() {
		SplittableRandom random = new SplittableRandom(8);
		List<Genome> pop = new ArrayList<>();
		for (int i = 0; i < 12; i++) pop.add(randomGenome(random));
		for (int g = 0; g < 10; g++) {
			pop = HiddenGenerations.next(pop, x -> x.sum(Locus.COLD), HiddenGenerations.Settings.DEFAULT, CrossoverSettings.DEFAULT,
					MutationRates.DEFAULT, random);
			assertEquals(12, pop.size());
		}
	}
}
