package com.akf.garden.core.fitness;

import com.akf.garden.core.genome.Locus;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** 設計書 4.2.2・4.5.3・4.5.4：適応の名前、適合度の段の境目、適合度と最後に咲いた時の記録の補正。 */
class FitnessTypesTest {
	@Test
	void adaptationIdsArePinned() {
		assertEquals(List.of("heat", "cold", "dry", "wet", "shade"), Arrays.stream(Adaptation.values()).map(Adaptation::id).toList());
		for (Adaptation a : Adaptation.values()) {
			assertSame(a, Adaptation.byId(a.id()));
			// 適応の名前は、遺伝子の場所の名前と同じ
			assertEquals(a.id(), a.locus().id());
			assertFalse(a.locus().isAppearance());
		}
		assertNull(Adaptation.byId("hardiness"));
		assertNull(Adaptation.byId(null));
	}

	@Test
	void fitnessClassBoundaries() {
		assertEquals(FitnessClass.POOR, FitnessClass.of(-5));
		assertEquals(FitnessClass.POOR, FitnessClass.of(0));
		assertEquals(FitnessClass.POOR, FitnessClass.of(19));
		assertEquals(FitnessClass.LOW, FitnessClass.of(20));
		assertEquals(FitnessClass.LOW, FitnessClass.of(49));
		assertEquals(FitnessClass.FAIR, FitnessClass.of(50));
		assertEquals(FitnessClass.FAIR, FitnessClass.of(79));
		assertEquals(FitnessClass.GOOD, FitnessClass.of(80));
		assertEquals(FitnessClass.GOOD, FitnessClass.of(100));
		for (FitnessClass c : FitnessClass.values()) assertSame(c, FitnessClass.of(c.min()));
		assertEquals(List.of("poor", "low", "fair", "good"), Arrays.stream(FitnessClass.values()).map(FitnessClass::id).toList());
		assertEquals(FitnessClass.FAIR, FitnessClass.of(FitnessEffect.NEUTRAL));
	}

	@Test
	void fitnessIsClampedAndImmutable() {
		assertEquals(100, new Fitness(140, null).value());
		assertEquals(0, new Fitness(-3, List.of()).value());
		assertTrue(new Fitness(50, null).misfits().isEmpty());
		List<Fitness.Misfit> list = new ArrayList<>(List.of(new Fitness.Misfit(Adaptation.COLD, true, 2)));
		Fitness fitness = new Fitness(30, list);
		list.clear();
		assertEquals(1, fitness.misfits().size(), "misfits must be copied");
		assertThrows(UnsupportedOperationException.class, () -> fitness.misfits().add(new Fitness.Misfit(Adaptation.HEAT, false, 1)));
		assertEquals(FitnessClass.LOW, fitness.fitnessClass());
	}

	@Test
	void lastBloomFillsMissingParts() {
		LastBloom bloom = new LastBloom(null, 120, null);
		assertEquals("", bloom.biome());
		assertEquals(100, bloom.fitness());
		assertEquals(new LandStreak("", 1, 1), bloom.streak());
		LastBloom snow = new LastBloom("minecraft:snowy_plains", -1, null);
		assertEquals(0, snow.fitness());
		assertEquals(new LandStreak("minecraft:snowy_plains", 1, 1), snow.streak());
		assertFalse(snow.isLandVariety());
	}

	@Test
	void landVarietyNeedsTheSameBiomeAndEnoughFitness() {
		String snowy = "minecraft:snowy_plains";
		LandStreak streak = new LandStreak(snowy, 3, 5);
		assertTrue(new LastBloom(snowy, 80, streak).isLandVariety());
		assertFalse(new LastBloom(snowy, 79, streak).isLandVariety());
		// 続きが別のバイオームのものなら、数が足りていても「〇〇育ち」ではない
		assertFalse(new LastBloom("minecraft:plains", 90, streak).isLandVariety());
		assertFalse(new LastBloom(snowy, 90, new LandStreak(snowy, 3, 4)).isLandVariety());
		// 条件を緩めれば足りる
		assertTrue(new LastBloom(snowy, 60, new LandStreak(snowy, 1, 1)).isLandVariety(new LandStreak.Needed(1, 1, 60)));
	}

	@Test
	void adaptationLociCoverTheChromosomeExceptHardiness() {
		List<Locus> loci = Arrays.stream(Adaptation.values()).map(Adaptation::locus).toList();
		assertFalse(loci.contains(Locus.HARDINESS));
		assertEquals(5, loci.stream().distinct().count());
	}
}
