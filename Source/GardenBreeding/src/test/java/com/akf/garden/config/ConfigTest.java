package com.akf.garden.config;

import com.akf.garden.breeding.GardenRules;
import com.akf.garden.core.show.Ribbon;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** 設計書 8.1・8.2：設定ファイルの既定の値・一部だけのファイル・範囲の補正・遊びの決まりへの反映。 */
class ConfigTest {
	@TempDir
	Path dir;

	@AfterEach
	void restore() {
		GardenRules.apply(GardenConfig.defaults());
	}

	@Test
	void missingFileWritesDefaults() throws IOException {
		Path file = dir.resolve("ak_garden.json");
		GardenConfig config = ConfigManager.read(file);
		assertTrue(Files.exists(file));
		String text = Files.readString(file);
		assertTrue(text.contains("\"crossover_gap_rate\": 0.15"), "every value is written");
		assertTrue(text.contains("\"prize_effort\": 20"), "values of the split groups are written flat");
		assertEquals(9, config.life.growthOneIn);
		assertEquals(80, config.fitness.landFitness);
	}

	@Test
	void partialFileKeepsOtherDefaults() throws IOException {
		Path file = dir.resolve("ak_garden.json");
		Files.writeString(file, "{\"life\": {\"seed_rounds\": 0}, \"fitness\": {\"wither\": false, \"land_total\": 7}}");
		GardenConfig config = ConfigManager.read(file);
		assertEquals(0, config.life.seedRounds);
		assertFalse(config.fitness.wither);
		assertEquals(7, config.fitness.landTotal);
		assertEquals(3, config.fitness.landVisible);
		assertEquals(82, config.fitness.weightBase);
		assertEquals(16, config.natural.oneIn);
	}

	@Test
	void outOfRangeIsCorrected() throws IOException {
		Path file = dir.resolve("ak_garden.json");
		Files.writeString(file, "{\"genetics\": {\"crossover_gap_rate\": 3}, "
				+ "\"show\": {\"gold\": 50, \"silver\": 80, \"bronze\": 90}, \"inbreeding\": {\"mild\": 80, \"strong\": 10}}");
		GardenConfig config = ConfigManager.read(file);
		assertEquals(0.5, config.genetics.crossoverGapRate);
		assertEquals(50, config.show.silver, "silver is not above gold");
		assertEquals(50, config.show.bronze, "bronze is not above silver");
		assertEquals(80, config.inbreeding.strong, "strong is not below mild");
	}

	@Test
	void roundTripAndApply() {
		GardenConfig config = GardenConfig.defaults();
		config.life.growthOneIn = 4;
		config.show.gold = 90;
		config.show.prizeSilver = 999;
		config.natural.enabled = false;
		GardenConfig copy = ConfigManager.copy(config);
		assertEquals(4, copy.life.growthOneIn);
		GardenRules.apply(copy);
		assertEquals(4, GardenRules.GROWTH_ONE_IN);
		assertFalse(GardenRules.NATURAL_CROSSING);
		assertEquals(Ribbon.SILVER, GardenRules.RIBBONS.of(80, 0));
		assertEquals(999, GardenRules.prizeOf(Ribbon.SILVER));
	}

	@Test
	void newSwitchesRoundTrip() {
		GardenConfig config = GardenConfig.defaults();
		assertFalse(config.relaxed);
		assertTrue(config.life.catchUp);
		assertTrue(config.life.sleepGrowth);
		assertTrue(config.show.enabled);
		config.relaxed = true;
		config.life.catchUp = false;
		config.life.sleepGrowth = false;
		config.show.enabled = false;
		GardenConfig copy = ConfigManager.copy(config);
		assertTrue(copy.relaxed);
		assertFalse(copy.life.catchUp);
		assertFalse(copy.life.sleepGrowth);
		assertFalse(copy.show.enabled);
		GardenRules.apply(copy);
		assertFalse(GardenRules.CATCH_UP);
		assertFalse(GardenRules.SLEEP_GROWTH);
		assertFalse(GardenRules.SHOW_ENABLED);
	}

	/** のんびり（設計書 8.2）：入の間だけ上書きし、個々の設定の値は書き換えない。 */
	@Test
	void relaxedOverridesWithoutChangingValues() {
		GardenConfig config = GardenConfig.defaults();
		config.relaxed = true;
		GardenRules.apply(config);
		assertFalse(GardenRules.WITHER);
		assertEquals(0, GardenRules.SEED_ROUNDS);
		assertEquals(0, GardenRules.LIFESPAN_DAYS);
		assertFalse(GardenRules.INBREEDING.enabled());
		// 基準点が 15 下がる（金 60・銀 40・銅 20）
		assertEquals(Ribbon.GOLD, GardenRules.RIBBONS.of(60, 0));
		assertEquals(Ribbon.SILVER, GardenRules.RIBBONS.of(40, 0));
		assertEquals(Ribbon.BRONZE, GardenRules.RIBBONS.of(20, 0));
		assertTrue(config.fitness.wither);
		assertEquals(2, config.life.seedRounds);
		assertEquals(4, config.life.lifespanDays);
		assertTrue(config.inbreeding.enabled);
		assertEquals(75, config.show.gold);

		config.relaxed = false;
		GardenRules.apply(config);
		assertTrue(GardenRules.WITHER);
		assertEquals(2, GardenRules.SEED_ROUNDS);
		assertEquals(4, GardenRules.LIFESPAN_DAYS);
		assertTrue(GardenRules.INBREEDING.enabled());
		assertEquals(Ribbon.SILVER, GardenRules.RIBBONS.of(60, 0));
	}
}
