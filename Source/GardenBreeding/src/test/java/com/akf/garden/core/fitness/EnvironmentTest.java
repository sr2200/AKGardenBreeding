package com.akf.garden.core.fitness;

import com.akf.garden.core.fitness.Environment.Factors;
import com.akf.garden.core.fitness.Environment.Soil;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** 設計書 4.5.1 の環境の値。気温・雨の多さはバニラのバイオームの値。 */
class EnvironmentTest {
	private static Environment env(double temperature, double downfall) {
		return env(temperature, downfall, 0, false, Soil.NORMAL, false);
	}

	private static Environment env(double temperature, double downfall, int height, boolean water, Soil soil, boolean greenhouse) {
		return Environment.of(new Factors(temperature, downfall, height, water, soil, 15, 0, true, greenhouse), Environment.Settings.DEFAULT);
	}

	@Test
	void plainsIsMild() {
		assertEquals(Environment.MILD, env(0.8, 0.4));
		assertEquals(Environment.MILD, env(0.7, 0.8)); // 森
	}

	@Test
	void desertIsHotAndDry() {
		Environment desert = env(2.0, 0.0);
		assertEquals(6, desert.heat());
		assertEquals(0, desert.cold());
		assertEquals(5, desert.dry());
		assertEquals(0, desert.wet());
	}

	@Test
	void snowIsCold() {
		Environment snow = env(0.0, 0.5);
		assertEquals(5, snow.cold());
		assertEquals(0, snow.heat());
		assertEquals(6, env(-0.5, 0.4).cold()); // 雪のタイガ
		assertEquals(3, env(0.25, 0.8).cold()); // タイガ
	}

	@Test
	void swampAndJungleAreWet() {
		assertEquals(2, env(0.8, 0.9).wet());
		Environment jungle = env(0.95, 0.9);
		assertEquals(1, jungle.heat());
		assertEquals(2, jungle.wet());
		assertEquals(4, env(0.9, 1.0).wet()); // キノコ島
	}

	@Test
	void highPlacesAreColder() {
		assertEquals(0, env(0.8, 0.4, 48, false, Soil.NORMAL, false).cold());
		assertEquals(2, env(0.8, 0.4, 112, false, Soil.NORMAL, false).cold());
	}

	@Test
	void greenhouseTakesAwayCold() {
		assertEquals(3, env(0.0, 0.5, 0, false, Soil.NORMAL, true).cold());
		assertEquals(0, env(0.5, 0.5, 0, false, Soil.NORMAL, true).cold());
		// 暑くはしない
		assertEquals(0, env(0.8, 0.4, 0, false, Soil.NORMAL, true).heat());
		assertEquals(6, env(2.0, 0.0, 0, false, Soil.NORMAL, true).heat());
	}

	@Test
	void waterAndSoilMoveTheMoisture() {
		assertEquals(1, env(0.8, 0.4, 0, true, Soil.NORMAL, false).wet());
		assertEquals(3, env(0.8, 0.4, 0, true, Soil.MOIST, false).wet());
		assertEquals(2, env(0.8, 0.4, 0, false, Soil.SANDY, false).dry());
		// 砂漠でも湿った土と水で乾きが減る
		assertEquals(2, env(2.0, 0.0, 0, true, Soil.MOIST, false).dry());
		// 片方が増えると、もう片方は 0
		Environment e = env(0.8, 0.9, 0, false, Soil.SANDY, false);
		assertEquals(0, e.wet());
		assertEquals(0, e.dry());
	}

	@Test
	void lightFromSkyAndBlocks() {
		Environment.Settings s = Environment.Settings.DEFAULT;
		assertEquals(6, Environment.of(new Factors(0.8, 0.4, 0, false, Soil.NORMAL, 15, 0, true, false), s).light());
		assertEquals(0, Environment.of(new Factors(0.8, 0.4, 0, false, Soil.NORMAL, 0, 0, true, false), s).light());
		// 松明のそば（ブロックの光 14）は 2 引いて 12 → 5
		assertEquals(5, Environment.of(new Factors(0.8, 0.4, 0, false, Soil.NORMAL, 0, 14, true, false), s).light());
		// ネザー：空の光は見ない
		assertEquals(0, Environment.of(new Factors(2.0, 0.0, 0, false, Soil.NORMAL, 15, 0, false, false), s).light());
		assertEquals(6, Environment.MILD.light());
		assertEquals(0, Environment.MILD.need(Adaptation.SHADE));
		assertEquals(6, new Environment(0, 0, 0, 0, 0).need(Adaptation.SHADE));
	}
}
