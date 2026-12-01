package com.akf.garden.core.inherit;

import com.akf.garden.core.kinship.InbreedingEffect;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 設計書 4.3・4.4・4.7.2・8.2：設定から作る決まりの値の補正と境目。設定ファイルやデータパックに変な値が書かれても、
 * 確率が 0〜1 の外に出たり、境目が逆になったりしないこと。
 */
class SettingsRecordsTest {
	private static final double EPS = 1e-9;

	@Test
	void crossoverGapRateIsClamped() {
		assertEquals(0, new CrossoverSettings(-0.2).gapRate(), EPS);
		assertEquals(CrossoverSettings.MAX_GAP_RATE, new CrossoverSettings(0.9).gapRate(), EPS);
		assertEquals(0.15, new CrossoverSettings(Double.NaN).gapRate(), EPS);
		assertEquals(0.15, CrossoverSettings.DEFAULT.gapRate(), EPS);
	}

	@Test
	void splitChanceGrowsWithDistanceButNeverPassesHalf() {
		CrossoverSettings s = CrossoverSettings.DEFAULT;
		assertEquals(0, s.splitChance(0), EPS);
		// 隙間1つなら、切れる確率そのもの
		assertEquals(0.15, s.splitChance(1), EPS);
		double last = 0;
		for (int gaps = 1; gaps <= 8; gaps++) {
			double p = s.splitChance(gaps);
			assertTrue(p > last, "gaps " + gaps);
			assertTrue(p < 0.5, "gaps " + gaps);
			last = p;
		}
	}

	@Test
	void splitChanceAtTheEnds() {
		CrossoverSettings linked = new CrossoverSettings(0);
		CrossoverSettings free = new CrossoverSettings(CrossoverSettings.MAX_GAP_RATE);
		for (int gaps = 1; gaps <= 5; gaps++) {
			assertEquals(0, linked.splitChance(gaps), EPS);
			// 0.5 ならどの遺伝子も別の染色体と同じ（半々で分かれる）
			assertEquals(0.5, free.splitChance(gaps), EPS);
		}
	}

	@Test
	void mutationRatesAreProbabilities() {
		MutationRates r = new MutationRates(-1, 2, Double.NaN);
		assertEquals(0, r.flip(), EPS);
		assertEquals(1, r.drift(), EPS);
		assertEquals(0, r.rare(), EPS);
		assertEquals(MutationRates.NONE, MutationRates.NONE.scaled(5));
		assertEquals(MutationRates.DEFAULT, MutationRates.DEFAULT.scaled(1));
		MutationRates doubled = MutationRates.DEFAULT.scaled(2);
		assertEquals(MutationRates.DEFAULT.flip() * 2, doubled.flip(), EPS);
		assertEquals(MutationRates.DEFAULT.rare() * 2, doubled.rare(), EPS);
	}

	@Test
	void mutationBoostIsNeverBelowOne() {
		MutationBoost b = new MutationBoost(0.5, Double.NaN, -2, 0);
		assertEquals(1, b.below50(), EPS);
		assertEquals(1, b.below30(), EPS);
		assertEquals(1, b.fertilizer(), EPS);
		assertEquals(1, b.cap(), EPS);
		for (int f = 0; f <= 100; f += 10) assertEquals(1, b.multiplier(f, true), EPS);
	}

	@Test
	void inbreedingThresholds() {
		InbreedingEffect e = InbreedingEffect.DEFAULT;
		assertEquals(0, e.hardinessPenalty(49));
		assertEquals(1, e.hardinessPenalty(50));
		assertEquals(1, e.hardinessPenalty(74));
		assertEquals(2, e.hardinessPenalty(75));
		assertEquals(2, e.hardinessPenalty(100));
		assertEquals(0, e.seedPenalty(74));
		assertEquals(1, e.seedPenalty(75));
	}

	@Test
	void inbreedingOffNeverWeakens() {
		for (int i = 0; i <= 100; i++) {
			assertEquals(0, InbreedingEffect.OFF.hardinessPenalty(i));
			assertEquals(0, InbreedingEffect.OFF.seedPenalty(i));
		}
	}

	@Test
	void inbreedingStrongIsNeverBelowMild() {
		InbreedingEffect e = new InbreedingEffect(true, 60, 40);
		assertEquals(60, e.strong());
		assertEquals(0, e.hardinessPenalty(59));
		assertEquals(2, e.hardinessPenalty(60));
		InbreedingEffect clamped = new InbreedingEffect(true, -10, 300);
		assertEquals(0, clamped.mild());
		assertEquals(100, clamped.strong());
		assertEquals(1, clamped.hardinessPenalty(0));
	}
}
