package com.akf.garden.data;

import com.akf.garden.core.appearance.ColorMap;
import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.appearance.Traits.Depth;
import com.akf.garden.core.fitness.FitnessCalculator;
import com.akf.garden.core.inherit.CrossoverSettings;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 設計書 9.4・9.5：データパック（{@code color_map}・{@code strain}）の読み取り。書き間違いは読み込まずにはじき、書いた所だけを上書きする。
 * ゲーム内のテスト（{@code strain-rules-override}・{@code color-map-sync-roundtrip}）は正しいファイルを読む所を見る。ここでは間違ったファイルを見る。
 */
class DataPackCodecTest {
	@AfterEach
	void restore() {
		GardenColors.replace(null);
		StrainRules.replace(Map.of());
	}

	private static <T> DataResult<T> read(Codec<T> codec, String json) {
		return codec.parse(JsonOps.INSTANCE, JsonParser.parseString(json));
	}

	private static <T> T ok(Codec<T> codec, String json) {
		DataResult<T> result = read(codec, json);
		assertTrue(result.result().isPresent(), () -> json + " → " + result.error().map(Object::toString).orElse(""));
		return result.result().get();
	}

	private static void bad(Codec<?> codec, String json) {
		assertTrue(read(codec, json).result().isEmpty(), json + " should be rejected");
	}

	// ---- color_map

	@Test
	void rgbAcceptsHashOrNot() {
		assertEquals(0xFF8800, ok(GardenColors.RGB, "\"#FF8800\""));
		assertEquals(0xFF8800, ok(GardenColors.RGB, "\"ff8800\""));
		bad(GardenColors.RGB, "\"#FFF\"");
		bad(GardenColors.RGB, "\"#GG0000\"");
		bad(GardenColors.RGB, "\"#FF880000\"");
		assertEquals("\"#0A0B0C\"", GardenColors.RGB.encodeStart(JsonOps.INSTANCE, 0x0A0B0C).getOrThrow().toString());
	}

	@Test
	void colorEntryChecksPigmentsAndName() {
		GardenColors.Entry e = ok(GardenColors.Entry.CODEC,
				"{\"pigments\":[\"red\",\"blue\"],\"name\":\"violet\",\"pale\":\"#DCC4F0\",\"normal\":\"#8A5CD6\",\"deep\":\"#4B2A8C\"}");
		assertEquals(Phenotype.RED | Phenotype.BLUE, e.bits());
		assertEquals(0x8A5CD6, e.normal());
		assertEquals(0, ok(GardenColors.Entry.CODEC, "{\"pigments\":[],\"name\":\"white\",\"pale\":\"#FFFFFF\",\"normal\":\"#FFFFFF\",\"deep\":\"#EEEEEE\"}").bits());
		bad(GardenColors.Entry.CODEC, "{\"pigments\":[\"green\"],\"name\":\"green\",\"pale\":\"#00FF00\",\"normal\":\"#00FF00\",\"deep\":\"#00FF00\"}");
		bad(GardenColors.Entry.CODEC, "{\"pigments\":[\"red\"],\"name\":\"Dark Red\",\"pale\":\"#FF0000\",\"normal\":\"#FF0000\",\"deep\":\"#FF0000\"}");
		bad(GardenColors.Entry.CODEC, "{\"pigments\":[\"red\"],\"name\":\"red\",\"pale\":\"#FF0000\",\"normal\":\"#FF0000\"}");
	}

	@Test
	void laterFilesWin() {
		GardenColors.Definition first = ok(GardenColors.Definition.CODEC,
				"{\"colors\":[{\"pigments\":[\"red\"],\"name\":\"crimson\",\"pale\":\"#FFAAAA\",\"normal\":\"#CC0022\",\"deep\":\"#880011\"}]}");
		GardenColors.Definition second = ok(GardenColors.Definition.CODEC,
				"{\"colors\":[{\"pigments\":[\"red\"],\"name\":\"scarlet\",\"pale\":\"#FFBBBB\",\"normal\":\"#FF2400\",\"deep\":\"#AA1100\"}]}");
		ColorMap map = GardenColors.build(List.of(first, second));
		assertEquals("scarlet", map.colorOf(Phenotype.RED));
		assertEquals(0xFF2400, map.rgb("scarlet", Depth.NORMAL));
		// 書いていない組み合わせは既定のまま
		assertEquals(ColorMap.DEFAULT.colorOf(Phenotype.YELLOW), map.colorOf(Phenotype.YELLOW));
		assertEquals(ColorMap.DEFAULT.colorOf(Phenotype.BLUE), GardenColors.build(List.of()).colorOf(Phenotype.BLUE));
	}

	@Test
	void replaceWithNullGoesBackToDefault() {
		ColorMap custom = ColorMap.DEFAULT.toBuilder().color(Phenotype.RED, "crimson", 0xFFAAAA, 0xCC0022, 0x880011).build();
		GardenColors.replace(custom);
		assertSame(custom, GardenColors.get());
		GardenColors.replace(null);
		assertSame(ColorMap.DEFAULT, GardenColors.get());
	}

	// ---- strain

	@Test
	void strainFileOverridesOnlyWhatItWrites() {
		StrainRules.Definition rose = ok(StrainRules.Definition.CODEC, "{\"fitness_weights\":{\"lack\":30}}");
		StrainRules.Definition bell = ok(StrainRules.Definition.CODEC, "{\"crossover_gap_rate\":0.4}");
		StrainRules.replace(Map.of("rose", rose, "bell", bell));
		FitnessCalculator.Weights base = FitnessCalculator.Weights.DEFAULT;
		CrossoverSettings gap = CrossoverSettings.DEFAULT;

		FitnessCalculator.Weights w = StrainRules.weights("rose", base);
		assertEquals(30, w.lack());
		assertEquals(base.base(), w.base());
		assertEquals(base.hardiness(), w.hardiness());
		assertEquals(base.excess(), w.excess());
		assertEquals(base.allowance(), w.allowance());
		assertSame(gap, StrainRules.crossover("rose", gap));

		assertEquals(0.4, StrainRules.crossover("bell", gap).gapRate(), 1e-9);
		assertSame(base, StrainRules.weights("bell", base));

		// 書いていない系統・系統なしは設定の値
		assertSame(base, StrainRules.weights("tulip", base));
		assertSame(gap, StrainRules.crossover(null, gap));
	}

	@Test
	void strainFileRejectsOutOfRange() {
		ok(StrainRules.Definition.CODEC, "{}");
		bad(StrainRules.Definition.CODEC, "{\"crossover_gap_rate\":0.6}");
		bad(StrainRules.Definition.CODEC, "{\"crossover_gap_rate\":-0.1}");
		bad(StrainRules.Definition.CODEC, "{\"fitness_weights\":{\"base\":101}}");
		bad(StrainRules.Definition.CODEC, "{\"fitness_weights\":{\"hardiness\":21}}");
		bad(StrainRules.Definition.CODEC, "{\"fitness_weights\":{\"allowance\":7}}");
	}

	@Test
	void replaceCopiesTheMap() {
		java.util.HashMap<String, StrainRules.Definition> map = new java.util.HashMap<>();
		map.put("rose", ok(StrainRules.Definition.CODEC, "{\"crossover_gap_rate\":0.3}"));
		StrainRules.replace(map);
		map.clear();
		assertEquals(0.3, StrainRules.crossover("rose", CrossoverSettings.DEFAULT).gapRate(), 1e-9);
	}
}
