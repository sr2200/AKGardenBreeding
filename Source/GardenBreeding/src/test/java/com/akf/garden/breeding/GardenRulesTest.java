package com.akf.garden.breeding;

import com.akf.garden.config.GardenConfig;
import com.akf.garden.core.evolve.HiddenGenerations;
import com.akf.garden.core.fitness.Environment;
import com.akf.garden.core.fitness.FitnessCalculator;
import com.akf.garden.core.fitness.LandStreak;
import com.akf.garden.core.inherit.CrossoverSettings;
import com.akf.garden.core.inherit.MutationBoost;
import com.akf.garden.core.inherit.MutationRates;
import com.akf.garden.core.kinship.InbreedingEffect;
import com.akf.garden.core.show.Ribbon;
import com.akf.garden.data.StrainRules;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/** 設計書 8.2・9.4：遊びの決まりの数。設定の既定の値と、データパック {@code strain} の上書きの重ね方。 */
class GardenRulesTest {
	@AfterEach
	void restore() {
		GardenRules.apply(GardenConfig.defaults());
		StrainRules.replace(Map.of());
	}

	/** 設定の既定の値を移すと、コードに書いた既定の値と同じになる（どちらかだけ直すとずれる）。 */
	@Test
	void defaultConfigMatchesTheCodeDefaults() {
		GardenRules.apply(GardenConfig.defaults());
		assertFalse(GardenRules.RELAXED);
		assertEquals(CrossoverSettings.DEFAULT, GardenRules.CROSSOVER);
		assertEquals(MutationRates.DEFAULT, GardenRules.MUTATION);
		assertEquals(MutationBoost.DEFAULT, GardenRules.MUTATION_BOOST);
		assertEquals(Environment.Settings.DEFAULT, GardenRules.ENVIRONMENT);
		assertEquals(FitnessCalculator.Weights.DEFAULT, GardenRules.FITNESS_WEIGHTS);
		assertEquals(LandStreak.Needed.DEFAULT, GardenRules.LAND);
		assertEquals(HiddenGenerations.Settings.DEFAULT, GardenRules.HIDDEN);
		assertEquals(InbreedingEffect.DEFAULT, GardenRules.INBREEDING);
		assertEquals(Ribbon.Thresholds.DEFAULT, GardenRules.RIBBONS);
		assertEquals(1, GardenRules.FITNESS_GROWTH_EFFECT);
		assertEquals(1, GardenRules.FITNESS_SEED_EFFECT);
		assertEquals(4, GardenRules.WATER_RANGE);
		assertEquals(8, GardenRules.GREENHOUSE_RANGE);
		assertTrue(GardenRules.WITHER);
		assertEquals(40, GardenRules.WITHER_ONE_IN);
		assertEquals(1, GardenRules.NATURAL_HIDDEN_GENERATIONS);
		assertEquals(4, GardenRules.BED_BASE_GENERATIONS);
		assertEquals(6, GardenRules.BED_MAX_MULCH);
		assertEquals(8000, GardenRules.BED_TICKS_PER_GENERATION);
		assertEquals(15, GardenRules.MAGNIFIER_MARKS_AT);
		assertEquals(30, GardenRules.MAGNIFIER_GENES_AT);
		assertTrue(GardenRules.SHOW_ENABLED);
		assertEquals(7, GardenRules.SHOW_INTERVAL_DAYS);
		assertEquals(8, GardenRules.SHOW_GARDEN_RADIUS);
		assertEquals(3, GardenRules.SHOW_GARDEN_HEIGHT);
		assertEquals(8, GardenRules.SHOW_STAND_RANGE);
		assertEquals(9, GardenRules.GROWTH_ONE_IN);
		assertEquals(2, GardenRules.SEED_ROUNDS);
		assertEquals(4, GardenRules.LIFESPAN_DAYS);
		assertEquals(1, GardenRules.REGROW_DAYS);
		assertEquals(1.25, GardenRules.MULCH_GROWTH);
		assertTrue(GardenRules.PROTECT_OTHERS);
		assertTrue(GardenRules.CATCH_UP);
		assertTrue(GardenRules.SLEEP_GROWTH);
		assertTrue(GardenRules.TRADER_OFFERS);
		assertTrue(GardenRules.NATURAL_CROSSING);
		assertEquals(16, GardenRules.NATURAL_ONE_IN);
		assertEquals(2, GardenRules.NATURAL_BEE_BOOST);
		assertEquals(8, GardenRules.NATURAL_BEE_RANGE);
		assertEquals(3, GardenRules.NATURAL_RANGE);
		assertEquals(0.5, GardenRules.NATURAL_SELECTION);
	}

	@Test
	void prizesForEveryRibbon() {
		GardenRules.apply(GardenConfig.defaults());
		assertEquals(300, GardenRules.prizeOf(Ribbon.GOLD));
		assertEquals(150, GardenRules.prizeOf(Ribbon.SILVER));
		assertEquals(60, GardenRules.prizeOf(Ribbon.BRONZE));
		assertEquals(20, GardenRules.prizeOf(Ribbon.EFFORT));

		GardenConfig config = GardenConfig.defaults();
		config.show.prizeGold = 1;
		config.show.prizeSilver = 2;
		config.show.prizeBronze = 3;
		config.show.prizeEffort = 4;
		GardenRules.apply(config);
		assertEquals(1, GardenRules.prizeOf(Ribbon.GOLD));
		assertEquals(2, GardenRules.prizeOf(Ribbon.SILVER));
		assertEquals(3, GardenRules.prizeOf(Ribbon.BRONZE));
		assertEquals(4, GardenRules.prizeOf(Ribbon.EFFORT));
	}

	/** データパックの上書きが無い系統・系統の名前が無い時は、設定の値のまま。 */
	@Test
	void unknownStrainUsesTheConfigValues() {
		GardenConfig config = GardenConfig.defaults();
		config.genetics.crossoverGapRate = 0.3;
		config.fitness.weightBase = 70;
		GardenRules.apply(config);
		assertEquals(new CrossoverSettings(0.3), GardenRules.crossover("tulip"));
		assertEquals(new CrossoverSettings(0.3), GardenRules.crossover("no_such_strain"));
		assertEquals(new CrossoverSettings(0.3), GardenRules.crossover(null));
		assertEquals(70, GardenRules.fitnessWeights("no_such_strain").base());
		assertEquals(70, GardenRules.fitnessWeights(null).base());
	}

	/** 上書きは書いた系統の、書いた項目だけ。設定を変えても、上書きした項目はそのまま。 */
	@Test
	void strainOverrideSitsOnTopOfTheConfig() {
		StrainRules.replace(Map.of("rose", new StrainRules.Definition(Optional.of(0.05),
				Optional.of(new StrainRules.WeightsOverride(Optional.empty(), Optional.of(3), Optional.empty(), Optional.empty(), Optional.empty())))));
		GardenConfig config = GardenConfig.defaults();
		config.genetics.crossoverGapRate = 0.3;
		config.fitness.weightBase = 70;
		GardenRules.apply(config);
		assertEquals(new CrossoverSettings(0.05), GardenRules.crossover("rose"));
		assertEquals(new CrossoverSettings(0.3), GardenRules.crossover("tulip"));
		FitnessCalculator.Weights rose = GardenRules.fitnessWeights("rose");
		assertEquals(3, rose.hardiness());
		assertEquals(70, rose.base(), "items the file does not write follow the config");
		assertEquals(FitnessCalculator.Weights.DEFAULT.hardiness(), GardenRules.fitnessWeights("tulip").hardiness());
	}
}
