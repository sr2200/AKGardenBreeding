package com.akf.garden.breeding;

import com.akf.garden.component.GenomeData;
import com.akf.garden.core.appearance.ColorMap;
import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.appearance.VarietyKey;
import com.akf.garden.core.fitness.LandStreak;
import com.akf.garden.core.genome.Genome;
import com.akf.garden.core.genome.GenomeNotation;
import com.akf.garden.core.inherit.MutationRates;
import com.akf.garden.core.kinship.Ancestor;
import com.akf.garden.core.kinship.Ancestors;
import com.akf.garden.core.kinship.Lineage;
import com.akf.garden.data.GardenColors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 設計書 4.3〜4.8・5.5：受粉の筆で種を作る時の付加情報（世代・近交・先祖・土地の続き・登録番号）と種の数。
 * 遺伝子の決まりは core の単体テストで見るので、ここでは種に付く情報を見る。突然変異は切っておく。
 */
class PollinationTest {
	private static final String PLAINS = "minecraft:plains";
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

	private static Genome g(String text) {
		return GenomeNotation.parseGenome(text);
	}

	private static GenomeData plant(String genome, long id, int visible, int total) {
		return new GenomeData(GenomeData.FORMAT, g(genome), visible, total, id, Ancestors.NONE);
	}

	@Test
	void childCarriesGenerationsAndParents() {
		Ancestor grandpa = new Ancestor(100L, "tulip/red/normal/single/medium/plain/none", false);
		Ancestor grandma = new Ancestor(101L, "tulip/yellow/normal/single/medium/plain/none", true);
		GenomeData father = new GenomeData(GenomeData.FORMAT, g("RYbD-SLlPn-111111"), 2, 5, 1L, new Ancestors(grandpa, grandma, null, null, null, null));
		GenomeData mother = plant("rybd-sllpn-000000", 2L, 3, 3);
		List<GenomeData> seeds = Pollination.seeds("tulip", father, mother, 90, PLAINS, new Random(1));
		assertFalse(seeds.isEmpty());
		for (GenomeData seed : seeds) {
			assertEquals(4, seed.visibleGeneration());
			assertEquals(6, seed.totalGeneration());
			assertEquals(0, seed.hiddenGenerations());
			assertEquals(0L, seed.plantId(), "a seed has no plant id yet");
			assertNull(seed.lastBloom());
			assertEquals(0, seed.inbreeding());
			Ancestors a = seed.ancestors();
			assertEquals(1L, a.father().plantId());
			assertEquals(2L, a.mother().plantId());
			assertEquals(VarietyKey.of("tulip", Phenotype.of(father.genome()), ColorMap.DEFAULT).toString(), a.father().variety());
			assertEquals(grandpa, a.fatherFather());
			assertEquals(grandma, a.fatherMother());
			assertNull(a.motherFather());
			// 父の組と母の組から1本ずつ受け取る
			assertEquals(1, seed.genome().count(com.akf.garden.core.genome.Locus.RED, 1));
		}
	}

	@Test
	void selfPollinationRaisesInbreeding() {
		GenomeData self = plant("RYbD-SLlPn-111111", 5L, 1, 1);
		for (GenomeData seed : Pollination.seeds("tulip", self, self, 90, PLAINS, new Random(2))) assertEquals(50, seed.inbreeding());
		GenomeData inbred = new GenomeData(GenomeData.FORMAT, self.genome(), 1, 1, 5L, Ancestors.NONE, 50, Lineage.NONE, null, null, 0, 0);
		for (GenomeData seed : Pollination.seeds("tulip", inbred, inbred, 90, PLAINS, new Random(3))) assertEquals(75, seed.inbreeding());
	}

	@Test
	void landStreakFollowsTheMother() {
		GenomeData father = plant("RYbD-SLlPn-111111", 1L, 1, 1);
		GenomeData mother = new GenomeData(GenomeData.FORMAT, g("RYbD-SLlPn-111111"), 1, 1, 2L, Ancestors.NONE, 0, Lineage.NONE,
				new LandStreak(PLAINS, 2, 4), null, 0, 0);
		for (GenomeData seed : Pollination.seeds("tulip", father, mother, 90, PLAINS, new Random(4))) {
			assertEquals(new LandStreak(PLAINS, 3, 5), seed.landStreak());
		}
		for (GenomeData seed : Pollination.seeds("tulip", father, mother, 90, "minecraft:desert", new Random(5))) {
			assertEquals(new LandStreak("minecraft:desert", 1, 1), seed.landStreak());
		}
	}

	@Test
	void seedCountFollowsFitnessAndInbreeding() {
		GenomeData father = plant("RYbD-SLlPn-111111", 1L, 1, 1);
		GenomeData mother = plant("RYbD-SLlPn-111111", 2L, 1, 1);
		GenomeData weakMother = new GenomeData(GenomeData.FORMAT, mother.genome(), 1, 1, 2L, Ancestors.NONE, 75, Lineage.NONE, null, null, 0, 0);
		Random random = new Random(6);
		for (int i = 0; i < 200; i++) {
			int good = Pollination.seeds("tulip", father, mother, 90, PLAINS, random).size();
			assertTrue(good >= 2 && good <= 3, "good " + good);
			int fair = Pollination.seeds("tulip", father, mother, 60, PLAINS, random).size();
			assertTrue(fair >= 1 && fair <= 2, "fair " + fair);
			assertTrue(Pollination.seeds("tulip", father, mother, 10, PLAINS, random).isEmpty());
			// 近交 75 以上の母は種が1つ減る（設計書 4.7.2）
			int weak = Pollination.seeds("tulip", father, weakMother, 90, PLAINS, random).size();
			assertTrue(weak >= 1 && weak <= 2, "weak " + weak);
			// 作物の取り入れは、合わなくても足した分だけできる（設計書 5.8）
			assertEquals(2, Pollination.seeds("tulip", father, mother, 10, PLAINS, 0, null, false, 2, random).size());
		}
	}

	@Test
	void pureChildInheritsTheMothersRegistrationFirst() {
		GenomeData father = plant("RybD-SLLPn-111111", 1L, 1, 1).withRegistered(9);
		GenomeData mother = plant("RybD-SLLPn-111111", 2L, 1, 1).withRegistered(7);
		for (GenomeData seed : Pollination.seeds("tulip", father, mother, 90, PLAINS, new Random(7))) {
			assertEquals(7, seed.registered());
		}
		GenomeData plainMother = plant("RybD-SLLPn-111111", 2L, 1, 1);
		for (GenomeData seed : Pollination.seeds("tulip", father, plainMother, 90, PLAINS, new Random(8))) {
			assertEquals(9, seed.registered());
		}
	}

	@Test
	void kinshipOfTwoPlants() {
		GenomeData a = plant("RybD-SLLPn-111111", 1L, 1, 1);
		assertEquals(100, Pollination.kinship(a, a));
		assertEquals(0, Pollination.kinship(a, plant("RybD-SLLPn-111111", 2L, 1, 1)));
		// 株の番号の無い株どうしは、遺伝子が同じでも血のつながりは分からない
		GenomeData noId = plant("RybD-SLLPn-111111", 0L, 1, 1);
		assertEquals(0, Pollination.kinship(noId, noId));
	}
}
